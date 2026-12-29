package com.avambella.localai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.avambella.localai.mode.ExecutionMode
import com.avambella.localai.voice.DescargadorKokoro
import com.avambella.localai.voice.VarianteKokoro
import com.avambella.localai.voice.VozDoraKokoro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OdinRoot() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(ExecutionMode.OFFLINE) }
    var voice by remember { mutableStateOf<VozDoraKokoro?>(null) }
    var voiceReady by remember { mutableStateOf(DescargadorKokoro.estaDescargado(context, VarianteKokoro.GPU)) }
    var voiceBusy by remember { mutableStateOf(false) }
    var voiceProgress by remember { mutableFloatStateOf(0f) }
    var voiceStatus by remember { mutableStateOf(if (voiceReady) "Modelo Dora instalado; pulsa Activar Dora." else "Voz Dora desactivada.") }
    var appStatus by remember { mutableStateOf("El motor de lenguaje local todavía no está conectado.") }

    DisposableEffect(Unit) {
        onDispose { voice?.close() }
    }

    fun activateDora() {
        if (voiceBusy) return
        scope.launch {
            voiceBusy = true
            try {
                if (!DescargadorKokoro.estaDescargado(context, VarianteKokoro.GPU)) {
                    voiceStatus = "Descargando modelo Kokoro · aproximadamente 295 MB"
                    DescargadorKokoro.descargar(context, VarianteKokoro.GPU) { progress ->
                        scope.launch(Dispatchers.Main) { voiceProgress = progress }
                    }
                    voiceReady = true
                }
                voiceStatus = "Preparando voz Dora…"
                val loaded = withContext(Dispatchers.Default) { VozDoraKokoro.crear(context, VarianteKokoro.GPU) }
                voice?.close()
                voice = loaded
                voiceStatus = "Dora está activa y funciona localmente."
            } catch (error: Exception) {
                voiceStatus = "No se pudo activar Dora: ${error.message ?: "error desconocido"}"
            } finally {
                voiceBusy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Surface(color = Color(0xFF0F0F0F), contentColor = Color.White) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Modo ${if (mode == ExecutionMode.OFFLINE) "Offline" else "Online"}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    Button(onClick = {
                        mode = if (mode == ExecutionMode.OFFLINE) ExecutionMode.ONLINE else ExecutionMode.OFFLINE
                        appStatus = if (mode == ExecutionMode.ONLINE) "Modo Online seleccionado. Los servicios remotos aún no están conectados; no se envían datos." else "Modo Offline seleccionado. El motor local todavía está pendiente."
                    }) { Text(if (mode == ExecutionMode.OFFLINE) "Cambiar a Online" else "Cambiar a Offline") }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dora · ef_dora", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    Button(onClick = {
                        if (voice != null) {
                            voice?.detener()
                            voice?.close()
                            voice = null
                            voiceStatus = "Dora está desactivada."
                        } else activateDora()
                    }, enabled = !voiceBusy) {
                        Text(when { voiceBusy -> "Preparando…"; voice != null -> "Detener Dora"; voiceReady -> "Activar Dora"; else -> "Descargar Dora" })
                    }
                }
                if (voiceBusy) LinearProgressIndicator(progress = { voiceProgress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                Text(voiceStatus, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
                Text(appStatus, style = MaterialTheme.typography.bodySmall)
            }
        }
        PantallaIaLocal(
            modifier = Modifier.weight(1f),
            onEnviarMensaje = { _, _, _ -> appStatus = "Mensaje recibido por la interfaz. El motor LLM aún no está integrado, así que no se ha ejecutado." },
            onLeerRespuesta = { text ->
                val activeVoice = voice
                if (activeVoice == null) {
                    voiceStatus = "Activa o descarga Dora antes de reproducir respuestas."
                } else scope.launch {
                    try { activeVoice.hablar(text) }
                    catch (error: Exception) { voiceStatus = "Error de reproducción: ${error.message ?: "desconocido"}" }
                }
            }
        )
    }
}
