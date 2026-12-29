package com.avambella.localai.ui

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.avambella.localai.app.LocalModelRepository
import com.avambella.localai.bridge.NativeLlama
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * App-level coordinator for model import, native inference and screen navigation.
 * Model files are copied into private storage before the native runtime sees their paths.
 */
@Composable
fun OdinRoot() {
    val context = LocalContext.current
    val repository = remember(context) { LocalModelRepository(context) }
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val screen = remember { mutableStateOf("chat") }
    var modelos by remember { mutableStateOf(emptyList<ModeloLocal>()) }
    var importandoModelo by remember { mutableStateOf(false) }

    fun toUiModel(stored: LocalModelRepository.StoredModel) = ModeloLocal(
        id = stored.id,
        nombre = stored.name,
        detalle = "GGUF validado y cargado en el motor local",
        cuantizacion = "GGUF",
        tamano = formatModelSize(stored.sizeBytes),
        ram = "Por medir",
        velocidad = "Por medir",
        contexto = "1024",
        color = Color(0xFF8B6CFF),
        descargado = true,
        archivoPath = stored.path
    )

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importandoModelo = true
                try {
                    val stored = repository.importGguf(uri)
                    val loaded = withContext(Dispatchers.IO) {
                        NativeLlama.loadModel(stored.path, contextSize = 1024)
                    }
                    if (loaded) {
                        modelos = listOf(toUiModel(stored))
                        Toast.makeText(context, "Modelo GGUF cargado correctamente", Toast.LENGTH_LONG).show()
                    } else {
                        modelos = emptyList()
                        repository.deleteModel(stored.path)
                        Toast.makeText(
                            context,
                            "El archivo se importó, pero llama.cpp no pudo cargarlo. Comprueba que sea compatible y que haya memoria disponible.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } catch (error: Exception) {
                    Toast.makeText(
                        context,
                        error.message ?: "No se pudo importar el modelo GGUF",
                        Toast.LENGTH_LONG
                    ).show()
                } finally {
                    importandoModelo = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val storedModels = repository.findStoredModels()
        for (stored in storedModels) {
            val loaded = withContext(Dispatchers.IO) {
                NativeLlama.loadModel(stored.path, contextSize = 1024)
            }
            if (loaded) {
                modelos = listOf(toUiModel(stored))
                break
            }
        }
    }

    BackHandler(enabled = screen.value == "settings") {
        screen.value = "chat"
    }

    when (screen.value) {
        "settings" -> Ajustes(
            onOpenChat = { screen.value = "chat" }
        )
        else -> Odin(
            modelosIniciales = modelos,
            onOpenSettings = { screen.value = "settings" },
            onImportarModelo = {
                if (!importandoModelo) modelPicker.launch(arrayOf("*/*"))
            },
            onEnviarMensaje = { texto, adjuntos, _, onToken, onComplete ->
                if (adjuntos.isNotEmpty()) {
                    Toast.makeText(
                        context,
                        "El motor actual acepta texto; el procesamiento de adjuntos aún no está integrado.",
                        Toast.LENGTH_LONG
                    ).show()
                    onComplete(false)
                } else {
                    scope.launch(Dispatchers.IO) {
                        DeviceMonitor.beginGeneration()
                        val success = try { NativeLlama.generate(
                            prompt = texto,
                            maxTokens = 192
                        ) { fragment ->
                            DeviceMonitor.recordGeneratedToken()
                            mainHandler.post { onToken(fragment) }
                            true
                        } } finally { DeviceMonitor.endGeneration() }
                        mainHandler.post { onComplete(success) }
                    }
                }
            },
            onCancelarGeneracion = {
                NativeLlama.cancelGeneration()
            }
        )
    }
}

private fun formatModelSize(bytes: Long): String {
    val gib = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gib >= 1.0) String.format(java.util.Locale.US, "%.2f GB", gib)
    else String.format(java.util.Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0))
}
