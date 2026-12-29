package com.avambella.localai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.text.style.TextOverflow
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
    var voiceVariant by remember { mutableStateOf<VarianteKokoro?>(null) }
    var voiceReady by remember {
        mutableStateOf(
            DescargadorKokoro.estaDescargado(context, VarianteKokoro.GPU) ||
                DescargadorKokoro.estaDescargado(context, VarianteKokoro.CPU)
        )
    }
    var voiceBusy by remember { mutableStateOf(false) }
    var voiceProgress by remember { mutableFloatStateOf(0f) }
    var voiceStatus by remember {
        mutableStateOf(
            if (voiceReady) "Dora instalada · lista para activar"
            else "Dora · descarga bajo demanda"
        )
    }
    var appStatus by remember { mutableStateOf("Motor de lenguaje local pendiente de integración.") }

    DisposableEffect(Unit) {
        onDispose { voice?.close() }
    }

    fun activateDora() {
        if (voiceBusy) return
        scope.launch {
            voiceBusy = true
            voiceProgress = 0f
            try {
                var loaded: VozDoraKokoro? = null
                var selected: VarianteKokoro? = null
                val variants = listOf(VarianteKokoro.GPU, VarianteKokoro.CPU)

                for ((index, variant) in variants.withIndex()) {
                    try {
                        if (!DescargadorKokoro.estaDescargado(context, variant)) {
                            voiceStatus = if (variant == VarianteKokoro.GPU) {
                                "Descargando Dora · variante acelerada"
                            } else {
                                "GPU no compatible · descargando variante CPU"
                            }
                            DescargadorKokoro.descargar(context, variant) { progress ->
                                scope.launch(Dispatchers.Main) { voiceProgress = progress }
                            }
                        }
                        voiceStatus = if (variant == VarianteKokoro.GPU) {
                            "Preparando Dora…"
                        } else {
                            "Preparando Dora en CPU…"
                        }
                        loaded = withContext(Dispatchers.Default) {
                            VozDoraKokoro.crear(context, variant)
                        }
                        selected = variant
                        break
                    } catch (error: Exception) {
                        if (index == variants.lastIndex) throw error
                        voiceStatus = "La aceleración GPU no es compatible con este teléfono. Probando CPU…"
                    }
                }

                val readyVoice = checkNotNull(loaded)
                voice?.close()
                voice = readyVoice
                voiceVariant = selected
                voiceReady = true
                voiceStatus = if (selected == VarianteKokoro.CPU) {
                    "Dora activa · modo CPU"
                } else {
                    "Dora activa · aceleración GPU"
                }
                voiceProgress = 1f
            } catch (error: Exception) {
                voiceStatus = "No se pudo iniciar Dora. Revisa el espacio disponible e inténtalo de nuevo."
                voice?.close()
                voice = null
                voiceVariant = null
            } finally {
                voiceBusy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Surface(
            modifier = Modifier.statusBarsPadding(),
            color = Color(0xFF0F0F0F),
            contentColor = Color.White
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Modo ${if (mode == ExecutionMode.OFFLINE) "Offline" else "Online"}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                    Button(onClick = {
                        mode = if (mode == ExecutionMode.OFFLINE) ExecutionMode.ONLINE else ExecutionMode.OFFLINE
                        appStatus = if (mode == ExecutionMode.ONLINE) {
                            "Modo Online seleccionado. Los servicios remotos aún no están conectados."
                        } else {
                            "Modo Offline seleccionado."
                        }
                    }) {
                        Text(if (mode == ExecutionMode.OFFLINE) "Cambiar a Online" else "Cambiar a Offline")
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Dora · ef_dora",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Button(
                        onClick = {
                            if (voice != null) {
                                voice?.detener()
                                voice?.close()
                                voice = null
                                voiceVariant = null
                                voiceStatus = "Dora desactivada."
                            } else activateDora()
                        },
                        enabled = !voiceBusy
                    ) {
                        Text(
                            when {
                                voiceBusy -> "Preparando…"
                                voice != null -> "Desactivar Dora"
                                voiceReady -> "Activar Dora"
                                else -> "Descargar Dora"
                            }
                        )
                    }
                }
                if (voiceBusy) {
                    LinearProgressIndicator(
                        progress = { voiceProgress },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
                Text(
                    voiceStatus,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        PantallaIaLocal(
            modifier = Modifier.weight(1f),
            onEnviarMensaje = { _, _, _ ->
                appStatus = "El motor LLM todavía no está integrado; el mensaje no se ha procesado."
            },
            onLeerRespuesta = { text ->
                val activeVoice = voice
                if (activeVoice == null) {
                    voiceStatus = "Activa Dora antes de reproducir respuestas."
                } else scope.launch {
                    try {
                        activeVoice.hablar(text)
                    } catch (error: Exception) {
                        voiceStatus = "No se pudo reproducir el audio. Vuelve a activar Dora."
                    }
                }
            }
        )
    }
}
