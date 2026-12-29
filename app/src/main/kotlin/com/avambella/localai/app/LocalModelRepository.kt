package com.avambella.localai.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Imports GGUF files through Android's Storage Access Framework into private app storage.
 * A copied file is considered available only after its GGUF magic header is validated.
 */
class LocalModelRepository(context: Context) {
    private val appContext = context.applicationContext
    private val modelsDirectory = File(appContext.filesDir, "models")

    data class StoredModel(
        val id: String,
        val name: String,
        val path: String,
        val sizeBytes: Long
    )

    suspend fun importGguf(uri: Uri): StoredModel = withContext(Dispatchers.IO) {
        val resolver = appContext.contentResolver
        val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }?.takeIf { it.isNotBlank() } ?: "modelo.gguf"

        require(displayName.substringAfterLast('.', "").equals("gguf", ignoreCase = true)) {
            "Selecciona un archivo con extensión .gguf"
        }

        modelsDirectory.mkdirs()
        val safeBase = displayName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "modelo" }
        val safeName = "$safeBase.gguf"
        val id = UUID.randomUUID().toString()
        val destination = File(modelsDirectory, "${id}_${safeName}")
        val temporary = File(modelsDirectory, "${id}.part")
        var copied = 0L

        try {
            val input = resolver.openInputStream(uri)
                ?: throw IllegalStateException("Android no pudo abrir el archivo seleccionado")
            input.use { source ->
                val header = ByteArray(4)
                var headerBytes = 0
                while (headerBytes < header.size) {
                    val count = source.read(header, headerBytes, header.size - headerBytes)
                    if (count < 0) break
                    headerBytes += count
                }
                require(headerBytes == 4 && String(header, Charsets.US_ASCII) == "GGUF") {
                    "El archivo seleccionado no tiene una cabecera GGUF válida"
                }

                FileOutputStream(temporary).use { output ->
                    output.write(header)
                    copied = header.size.toLong()
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= MAX_MODEL_BYTES) {
                            "El modelo supera el límite seguro de 2 GB para este dispositivo"
                        }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            require(copied > 4L) { "El archivo GGUF está vacío o incompleto" }
            check(temporary.renameTo(destination)) { "No se pudo guardar el modelo en el almacenamiento privado" }
            StoredModel(id, displayName, destination.absolutePath, copied)
        } catch (error: Throwable) {
            temporary.delete()
            destination.delete()
            throw error
        }
    }

    suspend fun deleteModel(path: String) = withContext(Dispatchers.IO) {
        val candidate = File(path).canonicalFile
        require(candidate.parentFile == modelsDirectory.canonicalFile) {
            "La ruta del modelo no pertenece al almacenamiento privado de la aplicación"
        }
        candidate.delete()
    }

    suspend fun findStoredModels(): List<StoredModel> = withContext(Dispatchers.IO) {
        if (!modelsDirectory.exists()) return@withContext emptyList()
        modelsDirectory.listFiles()
            ?.filter { it.isFile && it.extension.equals("gguf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val name = file.name.substringAfter('_', file.name)
                StoredModel(file.name.substringBefore('_'), name, file.absolutePath, file.length())
            }
            ?: emptyList()
    }

    companion object {
        private const val MAX_MODEL_BYTES = 2L * 1024L * 1024L * 1024L
    }
}
