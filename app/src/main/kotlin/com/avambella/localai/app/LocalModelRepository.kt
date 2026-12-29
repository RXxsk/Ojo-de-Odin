package com.avambella.localai.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.net.HttpURLConnection
import java.net.URL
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


    suspend fun downloadGguf(
        url: String,
        fileName: String,
        expectedBytes: Long,
        onProgress: (Float) -> Unit
    ): StoredModel = withContext(Dispatchers.IO) {
        require(fileName.endsWith(".gguf", ignoreCase = true)) { "Nombre GGUF no válido" }
        val sourceUrl = URL(url)
        require(sourceUrl.protocol == "https" && sourceUrl.host == "huggingface.co") {
            "La descarga solo se permite desde el repositorio oficial de Hugging Face"
        }
        modelsDirectory.mkdirs()
        require(modelsDirectory.usableSpace > expectedBytes + 64L * 1024L * 1024L) { "No hay espacio libre suficiente para descargar este modelo" }
        val id = UUID.randomUUID().toString()
        val destination = File(modelsDirectory, "${id}_${fileName}")
        val temporary = File(modelsDirectory, "${id}.download")
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Ojo-de-Odin-Android/1.0")
            setRequestProperty("Accept-Encoding", "identity")
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) { "El servidor rechazó la descarga (HTTP ${connection.responseCode})" }
            val expected = connection.contentLengthLong.takeIf { it > 0L } ?: expectedBytes
            require(expected <= MAX_MODEL_BYTES) { "El modelo supera el límite de 2 GB" }
            var copied = 0L
            connection.inputStream.use { input ->
                FileOutputStream(temporary).use { output ->
                    val header = ByteArray(4)
                    var headerCount = 0
                    while (headerCount < 4) {
                        val count = input.read(header, headerCount, 4 - headerCount)
                        if (count < 0) break
                        headerCount += count
                    }
                    require(headerCount == 4 && String(header, Charsets.US_ASCII) == "GGUF") { "La descarga no contiene un archivo GGUF válido" }
                    output.write(header)
                    copied = 4L
                    val buffer = ByteArray(256 * 1024)
                    var lastReported = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= MAX_MODEL_BYTES) { "El modelo supera el límite de 2 GB" }
                        output.write(buffer, 0, count)
                        if (copied - lastReported >= 1024L * 1024L) {
                            lastReported = copied
                            val progress = if (expected > 0L) (copied.toFloat() / expected).coerceIn(0f, 1f) else 0f
                            withContext(kotlinx.coroutines.Dispatchers.Main) { onProgress(progress) }
                        }
                    }
                    output.fd.sync()
                }
            }
            require(copied > 4L) { "La descarga está vacía o incompleta" }
            check(temporary.renameTo(destination)) { "No se pudo guardar el modelo descargado" }
            withContext(kotlinx.coroutines.Dispatchers.Main) { onProgress(1f) }
            StoredModel(id, fileName, destination.absolutePath, copied)
        } catch (error: Throwable) {
            temporary.delete()
            destination.delete()
            throw error
        } finally {
            connection.disconnect()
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
