package com.avambella.localai.ui

/*
 * Pantalla completa de IA local en Jetpack Compose (Material 3).
 *
 * Diseño: Inter, negro AMOLED #000, superficies #0F0F0F, bordes #222/#333,
 * gris #8E8E93, botones píldora y acento de color según el modelo en uso.
 *
 * Dependencias (build.gradle.kts del módulo app):
 *
 *   val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
 *   implementation(composeBom)
 *   implementation("androidx.compose.ui:ui")
 *   implementation("androidx.compose.ui:ui-tooling-preview")
 *   implementation("androidx.compose.material3:material3")
 *   implementation("androidx.compose.material:material-icons-extended")
 *   debugImplementation("androidx.compose.ui:ui-tooling")
 *
 * Uso:
 *
 *   setContent {
 *       Odin(
 *           onEnviarMensaje = { texto, adjuntos, modelo ->
 *               // TODO: manda el prompt a tu motor local (llama.cpp, MediaPipe, ONNX…)
 *           },
 *           onAdjuntar = { tipo ->
 *               // TODO: abre el selector real (GetContent / TakePicture) según el tipo.
 *           },
 *           onIniciarGrabacion = { /* TODO: AudioRecord / SpeechRecognizer */ },
 *           onDetenerGrabacion = { /* TODO: detén y transcribe en el dispositivo */ }
 *       )
 *   }
 *
 * Notas de integración:
 * - No genera respuestas ficticias ni simula descargas de modelos.
 * - El motor LLM debe alimentar los mensajes desde su ViewModel.
 * - Los selectores de archivos y la captura de micrófono se conectarán
 *   mediante los callbacks de esta pantalla.
 * - Para grabar audio real necesitas el permiso RECORD_AUDIO en el manifiesto
 *   y pedirlo en tiempo de ejecución antes de onIniciarGrabacion.
 * - La tipografía usa SansSerif; si añades Inter a res/font, cambia
 *   FuenteApp por FontFamily(Font(R.font.inter)) con sus pesos.
 */

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import com.caverock.androidsvg.SVG
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import com.avambella.localai.app.ConversationStore

// ---------------------------------------------------------------------------
// Tokens de diseño (los mismos del HTML de referencia)
// ---------------------------------------------------------------------------

private val Negro = Color(0xFF000000)
private val Superficie = Color(0xFF0F0F0F)
private val Borde = Color(0xFF222222)
private val BordeFuerte = Color(0xFF333333)
private val Gris = Color(0xFF8E8E93)
private val Blanco = Color(0xFFFFFFFF)

/** Sustituye por Inter si la añades a res/font. */
private val FuenteApp: FontFamily = FontFamily.SansSerif

// ---------------------------------------------------------------------------
// Modelos de datos
// ---------------------------------------------------------------------------

data class ModeloLocal(
    val id: String,
    val nombre: String,
    val detalle: String,
    val cuantizacion: String,
    val tamano: String,
    val ram: String,
    val velocidad: String,
    val contexto: String,
    val color: Color,
    val descargado: Boolean,
    val archivoPath: String? = null,
    val remoteProviderId: String? = null,
    val remoteModelId: String? = null
)

data class ModeloCatalogo(
    val id: String, val nombre: String, val detalle: String, val cuantizacion: String,
    val tamano: String, val ram: String, val contexto: String, val color: Color,
    val archivo: String, val url: String, val bytesEsperados: Long, val recomendado: Boolean = false
)

val CATALOGO_MODELOS = listOf(
    ModeloCatalogo("qwen25-15b-q4km", "Qwen2.5 1.5B Instruct", "Equilibrio para la primera prueba del POCO C65", "Q4_K_M", "≈ 1.12 GB", "Por medir", "1024", Color(0xFF8B6CFF), "qwen2.5-1.5b-instruct-q4_k_m.gguf", "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf", 1_200_000_000L, true),
    ModeloCatalogo("qwen25-05b-q4km", "Qwen2.5 0.5B Instruct", "Alternativa ligera para validar el motor", "Q4_K_M", "≈ 491 MB", "Por medir", "1024", Color(0xFF00D1B2), "qwen2.5-0.5b-instruct-q4_k_m.gguf", "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf", 515_000_000L)
)
enum class TipoAdjunto(
    val etiqueta: String,
    val icono: ImageVector,
    val color: Color,
    val ejemploNombre: String,
    val ejemploTamano: String
) {
    Fotos("Fotos", Icons.Filled.Image, Color(0xFF3EA6FF), "foto.jpg", "2,1 MB"),
    Camara("Cámara", Icons.Filled.PhotoCamera, Color(0xFF00D1B2), "IMG_2041.jpg", "3,4 MB"),
    Archivos("Archivos", Icons.Filled.FolderOpen, Color(0xFFFFB020), "notas.txt", "18 KB"),
    Zip("ZIP", Icons.Filled.Archive, Color(0xFF8B6CFF), "proyecto.zip", "12,4 MB"),
    Audio("Audio", Icons.Filled.AudioFile, Color(0xFFFF5C8A), "nota-de-voz.m4a", "1,2 MB"),
    Documento("Documento", Icons.Filled.Description, Color(0xFF9BE15D), "informe.pdf", "860 KB")
}

data class Adjunto(
    val tipo: TipoAdjunto,
    val nombre: String,
    val tamano: String
    // TODO: añade aquí el Uri real cuando conectes el selector de archivos.
)

enum class Rol { Usuario, Ia }

/** Acción visual que el cuervo representa en cada respuesta de la IA. */
enum class AccionIa(val archivo: String, val descripcion: String) {
    Analizando("cuervo-analizando.svg", "Analizando"),
    Buscando("cuervo-buscando.svg", "Buscando información"),
    Calculando("cuervo-calculando.svg", "Calculando"),
    Creando("cuervo-creando.svg", "Creando"),
    Dudas("cuervo-dudas.svg", "Revisando una duda"),
    Error("cuervo-error.svg", "Error"),
    Escuchando("cuervo-escuchando.svg", "Escuchando"),
    Guardando("cuervo-guardando.svg", "Guardando"),
    Hablando("cuervo-hablando.svg", "Hablando"),
    Iniciando("cuervo-iniciando.svg", "Iniciando"),
    Leyendo("cuervo-leyendo.svg", "Leyendo"),
    Listo("cuervo-listo.svg", "Listo"),
    Pensando("cuervo-pensando.svg", "Pensando"),
    Programando("cuervo-programando.svg", "Programando"),
    Reposo("cuervo-reposo.svg", "En reposo"),
    Respondiendo("cuervo-respondiendo.svg", "Respondiendo"),
    Saludando("cuervo-saludando.svg", "Saludando"),
    SinConexion("cuervo-sin-conexion.svg", "Sin conexión"),
    Subiendo("cuervo-subiendo.svg", "Subiendo archivo"),
    Trabajando("cuervo-trabajando.svg", "Trabajando"),
    Traduciendo("cuervo-traduciendo.svg", "Traduciendo"),
    Viendo("cuervo-viendo.svg", "Analizando imagen")
}

data class Mensaje(
    val id: Long,
    val rol: Rol,
    val texto: String,
    val adjuntos: List<Adjunto> = emptyList(),
    val modeloNombre: String? = null,
    val accionIa: AccionIa = AccionIa.Respondiendo
)

private val modeloPendiente = ModeloLocal(
    id = "motor-local-pendiente",
    nombre = "Sin modelo cargado",
    detalle = "Importa un archivo GGUF compatible para iniciar el motor local",
    cuantizacion = "—",
    tamano = "—",
    ram = "—",
    velocidad = "—",
    contexto = "—",
    color = Color(0xFF8B6CFF),
    descargado = false
)
// ---------------------------------------------------------------------------
// Pantalla
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun Odin(
    modifier: Modifier = Modifier,
    modelosIniciales: List<ModeloLocal> = listOf(modeloPendiente),
    mensajesIniciales: List<Mensaje> = emptyList(),
    conversaciones: List<ConversationStore.Conversation> = emptyList(),
    conversacionActivaId: String? = null,
    onCreateConversation: ((String) -> Unit) -> Unit = { created -> created("") },
    onSelectConversation: (String) -> Unit = {},
    onRenameConversation: (String, String) -> Unit = { _, _ -> },
    onDeleteConversation: (String) -> Unit = {},
    onRunSlashCommand: (String, ModeloLocal, List<ModeloLocal>) -> String = { _, _, _ -> "El comando no está disponible." },
    onMessagesChanged: (List<Mensaje>) -> Unit = {},
    onEnviarMensaje: (texto: String, adjuntos: List<Adjunto>, modelo: ModeloLocal, historial: List<Pair<String, String>>, onToken: (String) -> Unit, onComplete: (Boolean) -> Unit) -> Unit = { _, _, _, _, _, onComplete -> onComplete(false) },
    onCancelarGeneracion: () -> Unit = {},
    onAdjuntar: (TipoAdjunto) -> Unit = {},
    onSeleccionarModelo: (ModeloLocal, (Boolean) -> Unit) -> Unit = { _, complete -> complete(true) },
    onImportarModelo: () -> Unit = {},
    onDescargarModelo: (ModeloCatalogo, (Float) -> Unit, (Boolean) -> Unit) -> Unit = { _, _, done -> done(false) },
    onIniciarGrabacion: () -> Unit = {},
    onDetenerGrabacion: () -> Unit = {},
    onLeerRespuesta: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onManageProviders: () -> Unit = {}
) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blanco,
            onPrimary = Negro,
            background = Negro,
            onBackground = Blanco,
            surface = Superficie,
            onSurface = Blanco,
            outline = BordeFuerte
        ),
        typography = Typography(
            bodyLarge = TextStyle(fontFamily = FuenteApp, fontSize = 15.sp, lineHeight = 22.sp),
            bodyMedium = TextStyle(fontFamily = FuenteApp, fontSize = 14.sp, lineHeight = 20.sp),
            titleLarge = TextStyle(fontFamily = FuenteApp, fontSize = 21.sp, fontWeight = FontWeight.Bold),
            labelSmall = TextStyle(fontFamily = FuenteApp, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        )
    ) {
        val alcance = rememberCoroutineScope()
        val estadoCajon = rememberDrawerState(DrawerValue.Closed)
        val estadoLista = rememberLazyListState()

        var modelos by remember { mutableStateOf(modelosIniciales) }
        var modelo by remember { mutableStateOf(modelosIniciales.firstOrNull { it.descargado } ?: modelosIniciales.firstOrNull() ?: modeloPendiente) }
        var mensajes by remember { mutableStateOf(mensajesIniciales) }
        LaunchedEffect(mensajesIniciales) { mensajes = mensajesIniciales }
        var primeraCarga by remember { mutableStateOf(true) }
        var texto by remember { mutableStateOf("") }
        var adjuntos by remember { mutableStateOf<List<Adjunto>>(emptyList()) }
        var mostrarAdjuntar by remember { mutableStateOf(false) }
        var mostrarModelos by remember { mutableStateOf(false) }
        var grabando by remember { mutableStateOf(false) }
        var segundosGrabacion by remember { mutableIntStateOf(0) }
        var generando by remember { mutableStateOf(false) }
        var trabajoGeneracion by remember { mutableStateOf<Job?>(null) }
        var descargandoId by remember { mutableStateOf<String?>(null) }
        var progresoDescarga by remember { mutableFloatStateOf(0f) }

        LaunchedEffect(modelosIniciales) {
            modelos = modelosIniciales
            modelo = modelosIniciales.firstOrNull { it.descargado } ?: modeloPendiente
        }

        // Persist the transcript when it changes; the coordinator debounces disk writes.
        LaunchedEffect(mensajes) {
            onMessagesChanged(mensajes)
        }

        val acento by animateColorAsState(modelo.color, label = "acento")
        val puedeEnviar = modelo.descargado && (texto.isNotBlank() || adjuntos.isNotEmpty())

        // Temporizador de grabación
        LaunchedEffect(grabando) {
            if (grabando) {
                segundosGrabacion = 0
                while (true) {
                    delay(1000)
                    segundosGrabacion++
                }
            }
        }

        // Desplaza la conversación al final cuando llega un mensaje
        LaunchedEffect(mensajes.size, mensajes.lastOrNull()?.texto?.length) {
            if (primeraCarga) primeraCarga = false
            else if (mensajes.isNotEmpty()) estadoLista.animateScrollToItem(estadoLista.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
        }

        fun enviar(textoBruto: String) {
            val limpio = textoBruto.trim()
            if (limpio.isEmpty() && adjuntos.isEmpty()) return
            if (limpio.startsWith("/") && adjuntos.isEmpty()) {
                onCancelarGeneracion()
                trabajoGeneracion?.cancel()
                trabajoGeneracion = null
                generando = false
                when (val result = onRunSlashCommand(limpio, modelo, modelos)) {
                    "__ODIN_NEW_CHAT__" -> {
                        adjuntos = emptyList()
                        texto = ""
                        onCreateConversation { mensajes = emptyList() }
                        alcance.launch { estadoCajon.close() }
                        return
                    }
                    "__ODIN_CLEAR_CHAT__" -> {
                        mensajes = emptyList()
                        texto = ""
                        adjuntos = emptyList()
                        return
                    }
                    else -> {
                        val userId = System.nanoTime()
                        mensajes = mensajes + Mensaje(
                            id = userId, rol = Rol.Usuario, texto = limpio
                        ) + Mensaje(
                            id = userId + 1, rol = Rol.Ia,
                            texto = result, modeloNombre = "Comandos de Odín",
                            accionIa = AccionIa.Listo
                        )
                        texto = ""
                        return
                    }
                }
            }
            if (!modelo.descargado) return
            val adjuntosEnviados = adjuntos
            val respuestaId = System.nanoTime() + 1L
            mensajes = mensajes + Mensaje(
                id = System.nanoTime(),
                rol = Rol.Usuario,
                texto = limpio,
                adjuntos = adjuntosEnviados
            ) + Mensaje(
                id = respuestaId,
                rol = Rol.Ia,
                texto = "",
                modeloNombre = modelo.nombre,
                accionIa = AccionIa.Pensando
            )
            texto = ""
            adjuntos = emptyList()
            generando = true
            val historial = mensajes
                .filter { it.texto.isNotBlank() }
                .map { mensaje ->
                    (if (mensaje.rol == Rol.Usuario) "Usuario" else "Odín") to mensaje.texto
                }
            onEnviarMensaje(
                limpio,
                adjuntosEnviados,
                modelo,
                historial,
                { fragmento ->
                    mensajes = mensajes.map { mensaje ->
                        if (mensaje.id == respuestaId) mensaje.copy(
                            texto = mensaje.texto + fragmento,
                            accionIa = AccionIa.Respondiendo
                        ) else mensaje
                    }
                },
                { correcto ->
                    generando = false
                    trabajoGeneracion = null
                    mensajes = mensajes.map { mensaje ->
                        if (mensaje.id == respuestaId && !correcto) mensaje.copy(
                            texto = if (mensaje.texto.isBlank()) "No se pudo completar la generación. Revisa el modelo GGUF e inténtalo de nuevo." else mensaje.texto,
                            accionIa = AccionIa.Error
                        ) else if (mensaje.id == respuestaId) mensaje.copy(accionIa = AccionIa.Listo) else mensaje
                    }
                }
            )
        }

        fun detenerGeneracion() {
            onCancelarGeneracion()
            trabajoGeneracion?.cancel()
            trabajoGeneracion = null
            generando = false
        }

        fun nuevoChat() {
            detenerGeneracion()
            adjuntos = emptyList()
            texto = ""
            onCreateConversation { mensajes = emptyList() }
            alcance.launch { estadoCajon.close() }
        }

        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val bordeDispositivo = if (maxWidth >= 520.dp) Modifier.border(1.dp, Color(0xFF1A1A1A)) else Modifier
        ModalNavigationDrawer(
            modifier = Modifier.widthIn(max = 430.dp).fillMaxHeight().then(bordeDispositivo),
            drawerState = estadoCajon,
            drawerContent = {
                CajonHistorial(
                    modelo = modelo,
                    acento = acento,
                    conversaciones = conversaciones,
                    conversacionActivaId = conversacionActivaId,
                    onNuevoChat = ::nuevoChat,
                    onElegirChat = { id ->
                        detenerGeneracion()
                        adjuntos = emptyList()
                        texto = ""
                        onSelectConversation(id)
                        alcance.launch { estadoCajon.close() }
                    },
                    onRenombrarChat = onRenameConversation,
                    onEliminarChat = onDeleteConversation,
                    onOpenSettings = { alcance.launch { estadoCajon.close() }; onOpenSettings() }
                )
            }
        ) {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(Negro)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Cabecera(
                    modelo = modelo,
                    acento = acento,
                    onHistorial = { alcance.launch { estadoCajon.open() } },
                    onModelos = { mostrarModelos = true },
                    onNuevoChat = ::nuevoChat
                )
                FranjaEstadoLocal(modelo = modelo, acento = acento)

                Box(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        state = estadoLista,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, top = 6.dp, end = 14.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        item(key = "welcome") { Bienvenida(acento = acento, onSugerencia = { enviar(it) }) }
                        if (mensajes.isNotEmpty()) item(key = "conversation-separator") { SeparadorConversacion() }
                        items(mensajes, key = { it.id }) { mensaje ->
                            Box(Modifier.padding(bottom = 18.dp)) {
                                BurbujaMensaje(mensaje = mensaje, acento = acento, onLeerRespuesta = onLeerRespuesta)
                            }
                        }
                        if (generando && mensajes.lastOrNull()?.rol == Rol.Usuario) item { IndicadorPensando(acento = acento) }
                    }
                }

                if (generando) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            onClick = ::detenerGeneracion,
                            shape = RoundedCornerShape(20.dp),
                            color = Superficie,
                            border = BorderStroke(1.dp, BordeFuerte)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = null, tint = Blanco, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Detener", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                BandejaEscritura(
                    texto = texto,
                    onTexto = { texto = it },
                    adjuntos = adjuntos,
                    onQuitarAdjunto = { adjunto -> adjuntos = adjuntos - adjunto },
                    modelo = modelo,
                    acento = acento,
                    puedeEnviar = puedeEnviar,
                    grabando = grabando,
                    segundosGrabacion = segundosGrabacion,
                    onAdjuntar = { mostrarAdjuntar = true },
                    onModelos = { mostrarModelos = true },
                    onMicrofono = {
                        grabando = true
                        onIniciarGrabacion()
                    },
                    onCancelarGrabacion = {
                        grabando = false
                        onDetenerGrabacion()
                    },
                    onDetenerGrabacion = {
                        val duracion = segundosGrabacion
                        grabando = false
                        onDetenerGrabacion()
                        if (duracion >= 8) {
                            enviar("Nota de voz · ${formatoTiempo(duracion)}")
                        } else {
                            texto = "La grabación se detuvo. La transcripción local aún no está integrada."
                        }
                    },
                    onEnviar = { enviar(texto) }
                )
            }
        }

        if (mostrarAdjuntar) {
            ModalBottomSheet(
                onDismissRequest = { mostrarAdjuntar = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Superficie,
                contentColor = Blanco
            ) {
                HojaAdjuntar { tipo ->
                    mostrarAdjuntar = false
                    onAdjuntar(tipo)
                }
            }
        }

        if (mostrarModelos) {
            ModalBottomSheet(
                onDismissRequest = { mostrarModelos = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Superficie,
                contentColor = Blanco
            ) {
                HojaModelos(
                    modelos = modelos,
                    modeloEnUso = modelo,
                    descargandoId = descargandoId,
                    progresoDescarga = progresoDescarga,
                    onEstadoDescarga = { descargandoId = it },
                    onProgresoDescarga = { progresoDescarga = it },
                    catalogo = CATALOGO_MODELOS,
                    onDescargar = onDescargarModelo,
                    onManageProviders = onManageProviders,
                    onSeleccionar = { elegido ->
                        if (elegido.id == modelo.id) {
                            mostrarModelos = false
                        } else {
                            detenerGeneracion()
                            onSeleccionarModelo(elegido) { cargado ->
                                if (cargado) {
                                    modelo = elegido
                                    mostrarModelos = false
                                } else {
                                    modelo = modeloPendiente
                                }
                            }
                        }
                    },
                    onImportar = onImportarModelo
                )
            }
        }
        }
    }
}

// ---------------------------------------------------------------------------
// Cabecera y estado local
// ---------------------------------------------------------------------------

@Composable
private fun BotonCuadrado(icono: ImageVector, descripcion: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Negro,
        border = BorderStroke(1.dp, Borde),
        modifier = Modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icono, contentDescription = descripcion, tint = Blanco, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun Cabecera(
    modelo: ModeloLocal,
    acento: Color,
    onHistorial: () -> Unit,
    onModelos: () -> Unit,
    onNuevoChat: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 0.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BotonCuadrado(Icons.Filled.Menu, "Abrir historial de chats", onHistorial)
        Surface(
            onClick = onModelos,
            modifier = Modifier.weight(1f).height(44.dp),
            shape = RoundedCornerShape(14.dp),
            color = Superficie,
            border = BorderStroke(1.dp, Borde)
        ) {
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(acento))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(modelo.nombre, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Seleccionar modelo", tint = Gris, modifier = Modifier.size(16.dp))
            }
        }
        BotonCuadrado(Icons.Filled.Edit, "Nuevo chat", onNuevoChat)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FranjaEstadoLocal(modelo: ModeloLocal, acento: Color) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(modelo.cuantizacion, color = Color(0xFFD8D8DC), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        Text("· ${modelo.tamano}", color = Gris, fontSize = 11.5.sp)
        Text("·", color = Color(0xFF5C5C60), fontSize = 11.5.sp)
        Text(modelo.velocidad, color = Color(0xFFD8D8DC), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        Text("·", color = Color(0xFF5C5C60), fontSize = 11.5.sp)
        Text("Contexto", color = Gris, fontSize = 11.5.sp)
        Text(modelo.contexto, color = Color(0xFFD8D8DC), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}
@Composable
private fun Etiqueta(
    texto: String,
    fondo: Color = Negro,
    textoColor: Color = Blanco,
    borde: Color = BordeFuerte
) {
    Surface(shape = RoundedCornerShape(20.dp), color = fondo, border = BorderStroke(1.dp, borde)) {
        Text(
            texto,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = textoColor
        )
    }
}

// ---------------------------------------------------------------------------
// Bienvenida
// ---------------------------------------------------------------------------

@Composable
private fun Bienvenida(acento: Color, onSugerencia: (String) -> Unit) {
    data class Sugerencia(val titulo: String, val detalle: String, val icono: ImageVector, val color: Color)
    val sugerencias = listOf(
        Sugerencia("Resume este ZIP", "Qué contiene y qué hace cada archivo", Icons.Filled.Archive, Color(0xFFFFB020)),
        Sugerencia("Explica este código", "Paso a paso, en lenguaje simple", Icons.Filled.Description, Color(0xFF00D1B2)),
        Sugerencia("Escribe un correo", "Formal, breve y listo para enviar", Icons.Filled.Edit, Color(0xFFFF5C8A)),
        Sugerencia("Analiza una foto", "Describe lo que se ve en la imagen", Icons.Filled.Image, Color(0xFF3EA6FF))
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(22.dp))
        SvgAssetImage(
            assetPath = "icon/ojo-de-odin-icono-animado.svg",
            contentDescription = "Logo animado de Ojo de Odín",
            modifier = Modifier.size(104.dp),
            animated = true,
            rotate = true
        )
        Spacer(Modifier.height(16.dp))
        Text("¿En qué te ayudo?", fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp, lineHeight = 33.sp)
        Spacer(Modifier.height(20.dp))
        sugerencias.chunked(2).forEach { fila ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                fila.forEach { item ->
                    Surface(
                        onClick = { onSugerencia(item.titulo) },
                        shape = RoundedCornerShape(18.dp), color = Superficie,
                        border = BorderStroke(1.dp, Borde), modifier = Modifier.weight(1f).heightIn(min = 92.dp)
                    ) {
                        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(item.color), contentAlignment = Alignment.Center) {
                                Icon(item.icono, null, tint = Negro, modifier = Modifier.size(17.dp))
                            }
                            Text(item.titulo, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.2).sp, lineHeight = 17.sp)
                            Text(item.detalle, fontSize = 11.5.sp, color = Gris, lineHeight = 15.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** Orbe de 104 dp: anillo cónico, segundo aro punteado y núcleo luminoso. */
@Composable
private fun Orbe(acento: Color) {
    val transicion = rememberInfiniteTransition(label = "orbe")
    val giro by transicion.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "giro"
    )
    val pulso by transicion.animateFloat(
        initialValue = 1f, targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulso"
    )
    Box(
        modifier = Modifier.size(104.dp).background(
            Brush.radialGradient(listOf(acento.copy(alpha = .22f), Color.Transparent))
        ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            rotate(giro, pivot = center) {
                drawCircle(
                    Brush.sweepGradient(listOf(Color.Transparent, acento, Blanco, Color.Transparent, Color.Transparent, acento, Color.Transparent)),
                    radius = size.minDimension / 2 - 1.dp.toPx(),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            drawCircle(
                color = Color.White.copy(alpha = .25f),
                radius = size.minDimension / 2 - 13.dp.toPx(),
                style = Stroke(width = 1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
            )
        }
        Box(
            Modifier.size(52.dp).graphicsLayer { scaleX = pulso; scaleY = pulso }
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color.White, acento, Negro)))
        )
    }
}

@Composable
private fun SeparadorConversacion() {
    Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = Borde)
        Text("CONVERSACIÓN DE EJEMPLO", modifier = Modifier.padding(horizontal = 12.dp), color = Color(0xFF5C5C60), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
        HorizontalDivider(Modifier.weight(1f), color = Borde)
    }
}

// ---------------------------------------------------------------------------
// Mensajes
// ---------------------------------------------------------------------------

@Composable
private fun BurbujaMensaje(mensaje: Mensaje, acento: Color, onLeerRespuesta: (String) -> Unit) {
    val portapapeles = LocalClipboardManager.current
    if (mensaje.rol == Rol.Usuario) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End
        ) {
            mensaje.adjuntos.forEach { adjunto ->
                TarjetaAdjunto(adjunto)
                Spacer(Modifier.height(6.dp))
            }
            if (mensaje.texto.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
                    color = Blanco,
                    modifier = Modifier.fillMaxWidth(0.86f)
                ) {
                    Text(
                        mensaje.texto,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        color = Negro,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SvgAssetImage(
                    assetPath = "character-crow/${mensaje.accionIa.archivo}",
                    contentDescription = "Cuervo de Odín: ${mensaje.accionIa.descripcion}",
                    modifier = Modifier.size(64.dp),
                    animated = true
                )
                Spacer(Modifier.width(8.dp))
                Text(mensaje.modeloNombre ?: "IA local", fontSize = 12.5.sp, color = Blanco, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            mensaje.adjuntos.forEach { adjunto ->
                TarjetaAdjunto(adjunto)
                Spacer(Modifier.height(6.dp))
            }
            Surface(
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                color = Superficie,
                border = BorderStroke(1.dp, Borde),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                    TextoConCodigo(mensaje.texto)
                }
            }
            if (mensaje.texto.isNotEmpty()) {
                Row(
                    modifier = Modifier.padding(top = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                            portapapeles.setText(AnnotatedString(mensaje.texto))
                        }.padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = Gris, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copiar", color = Gris, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                            /* Regenerar requiere conectar el motor LLM. */
                        }.padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = Gris, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Regenerar", color = Gris, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = { onLeerRespuesta(mensaje.texto) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "Leer respuesta con Dora", tint = Gris, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

/** Render sencillo: texto normal y bloques ```código``` en tarjeta oscura. */
@Composable
private fun TextoConCodigo(texto: String) {
    val partes = texto.split("```")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        partes.forEachIndexed { indice, parte ->
            val limpio = parte.trim('\n')
            if (limpio.isBlank()) return@forEachIndexed
            if (indice % 2 == 1) {
                // Primera línea = lenguaje (kotlin, python…), se omite.
                val codigo = limpio.substringAfter('\n', limpio)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Superficie,
                    border = BorderStroke(1.dp, Borde),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        codigo,
                        modifier = Modifier.padding(14.dp).horizontalScroll(rememberScrollState()),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Blanco
                    )
                }
            } else {
                Text(limpio, fontSize = 15.sp, lineHeight = 22.sp, color = Blanco)
            }
        }
    }
}

@Composable
private fun TarjetaAdjunto(adjunto: Adjunto) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Superficie,
        border = BorderStroke(1.dp, Borde)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(adjunto.tipo.color),
                contentAlignment = Alignment.Center
            ) {
                Icon(adjunto.tipo.icono, contentDescription = null, tint = Negro, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(adjunto.nombre, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${adjunto.tipo.etiqueta} · ${adjunto.tamano}", fontSize = 11.sp, color = Gris)
            }
        }
    }
}

@Composable
private fun IndicadorPensando(acento: Color) {
    val transicion = rememberInfiniteTransition(label = "pensando")
    val fase by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "fase"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SvgAssetImage(
            assetPath = "character-crow/${AccionIa.Pensando.archivo}",
            contentDescription = "Cuervo: pensando",
            modifier = Modifier.size(48.dp),
            animated = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { i ->
                val activo = fase.toInt() % 3 == i
                Box(
                    Modifier
                        .size(if (activo) 9.dp else 7.dp)
                        .clip(CircleShape)
                        .background(if (activo) acento else BordeFuerte)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text("Pensando en tu dispositivo…", fontSize = 12.sp, color = Gris)
        }
    }
}

// ---------------------------------------------------------------------------
// Bandeja de escritura
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BandejaEscritura(
    texto: String,
    onTexto: (String) -> Unit,
    adjuntos: List<Adjunto>,
    onQuitarAdjunto: (Adjunto) -> Unit,
    modelo: ModeloLocal,
    acento: Color,
    puedeEnviar: Boolean,
    grabando: Boolean,
    segundosGrabacion: Int,
    onAdjuntar: () -> Unit,
    onModelos: () -> Unit,
    onMicrofono: () -> Unit,
    onCancelarGrabacion: () -> Unit,
    onDetenerGrabacion: () -> Unit,
    onEnviar: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Superficie,
            border = BorderStroke(1.dp, BordeFuerte),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (grabando) {
                FilaGrabacion(
                    acento = acento,
                    segundos = segundosGrabacion,
                    onCancelar = onCancelarGrabacion,
                    onDetener = onDetenerGrabacion
                )
            } else {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    if (adjuntos.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            adjuntos.forEach { adjunto ->
                                ChipAdjunto(adjunto = adjunto, onQuitar = { onQuitarAdjunto(adjunto) })
                            }
                        }
                    }

                    BasicTextField(
                        value = texto,
                        onValueChange = onTexto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 24.dp, max = 120.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        textStyle = TextStyle(
                            fontFamily = FuenteApp,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = Blanco
                        ),
                        cursorBrush = SolidColor(acento),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (puedeEnviar) onEnviar() }),
                        decorationBox = { campo ->
                            if (texto.isEmpty()) {
                                Text("Escribe un mensaje…", fontSize = 15.sp, color = Gris)
                            }
                            campo()
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BotonCirculo(
                            icono = Icons.Filled.Add,
                            descripcion = "Adjuntar",
                            fondo = Negro,
                            borde = Borde,
                            tinte = Blanco,
                            onClick = onAdjuntar
                        )
                        Spacer(Modifier.width(8.dp))
                        // Píldora de modelo
                        Surface(
                            onClick = onModelos,
                            shape = RoundedCornerShape(20.dp),
                            color = Negro,
                            border = BorderStroke(1.dp, Borde)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(acento))
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    modelo.nombre,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    Icons.Filled.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = Gris,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        BotonCirculo(
                            icono = Icons.Filled.Mic,
                            descripcion = "Grabar audio",
                            fondo = Negro,
                            borde = Borde,
                            tinte = Blanco,
                            onClick = onMicrofono
                        )
                        Spacer(Modifier.width(8.dp))
                        BotonCirculo(
                            icono = Icons.Filled.ArrowUpward,
                            descripcion = "Enviar",
                            fondo = if (puedeEnviar) Blanco else Borde,
                            borde = if (puedeEnviar) Blanco else Borde,
                            tinte = if (puedeEnviar) Negro else Gris,
                            onClick = { if (puedeEnviar) onEnviar() }
                        )
                    }
                }
            }
        }
        Text(
            "Ojo de Odín puede cometer errores. Verifica la información importante.",
            modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
            fontSize = 11.sp,
            color = Gris,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun BotonCirculo(
    icono: ImageVector,
    descripcion: String,
    fondo: Color,
    borde: Color,
    tinte: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = fondo,
        border = BorderStroke(1.dp, borde),
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icono, contentDescription = descripcion, tint = tinte, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ChipAdjunto(adjunto: Adjunto, onQuitar: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Negro,
        border = BorderStroke(1.dp, BordeFuerte)
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(adjunto.tipo.color),
                contentAlignment = Alignment.Center
            ) {
                Icon(adjunto.tipo.icono, contentDescription = null, tint = Negro, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(adjunto.nombre, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(adjunto.tamano, fontSize = 10.sp, color = Gris)
            }
            IconButton(onClick = onQuitar, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Quitar adjunto", tint = Gris, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun FilaGrabacion(
    acento: Color,
    segundos: Int,
    onCancelar: () -> Unit,
    onDetener: () -> Unit
) {
    val transicion = rememberInfiniteTransition(label = "onda")
    val fase by transicion.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart),
        label = "faseOnda"
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BotonCirculo(Icons.Filled.Close, "Cancelar grabación", Negro, Borde, Blanco, onCancelar)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF5C8A)))
        Spacer(Modifier.width(8.dp))
        Text(formatoTiempo(segundos), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(12.dp))
        // Forma de onda animada
        Row(
            modifier = Modifier.weight(1f).height(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            repeat(24) { i ->
                val altura = 6 + (sin(fase + i * 0.55f) * 0.5f + 0.5f) * 20
                Box(
                    Modifier
                        .width(3.dp)
                        .height(altura.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(acento)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        BotonCirculo(Icons.Filled.Stop, "Detener grabación", Blanco, Blanco, Negro, onDetener)
    }
}

private fun formatoTiempo(segundos: Int): String =
    "%d:%02d".format(segundos / 60, segundos % 60)

// ---------------------------------------------------------------------------
// Hoja de adjuntar
// ---------------------------------------------------------------------------

@Composable
private fun HojaAdjuntar(onElegir: (TipoAdjunto) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Text("Adjuntar", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp)
        Text("El archivo se procesa en tu teléfono", fontSize = 12.sp, color = Gris)
        Spacer(Modifier.height(18.dp))
        TipoAdjunto.entries.chunked(2).forEach { fila ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                fila.forEach { tipo ->
                    Surface(
                        onClick = { onElegir(tipo) },
                        shape = RoundedCornerShape(18.dp),
                        color = Negro,
                        border = BorderStroke(1.dp, Borde),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(tipo.color),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(tipo.icono, contentDescription = null, tint = Negro, modifier = Modifier.size(19.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(tipo.etiqueta, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.1).sp)
                                Text(tipo.ejemploNombre, fontSize = 11.sp, color = Gris, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(14.dp))
    }
}

// ---------------------------------------------------------------------------
// Hoja de modelos
// ---------------------------------------------------------------------------

@Composable
private fun HojaModelos(
    modelos: List<ModeloLocal>,
    modeloEnUso: ModeloLocal,
    descargandoId: String?,
    progresoDescarga: Float,
    onEstadoDescarga: (String?) -> Unit,
    onProgresoDescarga: (Float) -> Unit,
    catalogo: List<ModeloCatalogo>,
    onDescargar: (ModeloCatalogo, (Float) -> Unit, (Boolean) -> Unit) -> Unit,
    onSeleccionar: (ModeloLocal) -> Unit,
    onImportar: () -> Unit,
    onManageProviders: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Text("Modelos locales", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp)
        Text("Guardados en tu teléfono · funcionan sin internet", fontSize = 12.sp, color = Gris)
        Spacer(Modifier.height(16.dp))

        Text("Descargar modelos", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text("Descarga directa al almacenamiento privado del teléfono. Se requiere conexión a internet.", fontSize = 11.5.sp, color = Gris)
        Spacer(Modifier.height(8.dp))
        Surface(
            onClick = onManageProviders,
            color = Color(0xFF171717),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Borde),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Cloud, contentDescription = null, tint = Blanco, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("Gestionar proveedores API", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("OpenAI compatible · Anthropic · Gemini", fontSize = 10.5.sp, color = Gris)
                }
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Gris)
            }
        }
        Spacer(Modifier.height(10.dp))
        catalogo.forEach { item ->
            val instalado = modelos.any { it.id == item.id && it.descargado }
            val descargando = item.id == descargandoId
            Surface(shape = RoundedCornerShape(18.dp), color = Negro, border = BorderStroke(1.dp, if (item.recomendado) item.color.copy(alpha = .75f) else Borde), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.nombre, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                if (item.recomendado) { Spacer(Modifier.width(7.dp)); Etiqueta("PRUEBA", fondo = item.color, textoColor = Negro, borde = item.color) }
                            }
                            Text(item.detalle, fontSize = 11.5.sp, color = Gris)
                        }
                        if (instalado) {
                            Etiqueta("Descargado", fondo = Color(0xFF173326), textoColor = Color(0xFF83E6A7), borde = Color(0xFF24543B))
                        } else if (descargando) {
                            Text("${(progresoDescarga * 100).toInt()}%", color = Blanco, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Button(onClick = { if (descargandoId == null) { onEstadoDescarga(item.id); onProgresoDescarga(0f); onDescargar(item, onProgresoDescarga, { onEstadoDescarga(null) }) } }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Blanco, contentColor = Negro), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Descargar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("${item.cuantizacion} · ${item.tamano} · RAM: ${item.ram} · contexto ${item.contexto}", fontSize = 10.5.sp, color = Gris)
                    if (descargando) {
                        Spacer(Modifier.height(9.dp))
                        LinearProgressIndicator(progress = { progresoDescarga.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)), color = Blanco, trackColor = Borde)
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }
        Text("Modelos instalados", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        modelos.forEach { modelo ->
            val enUso = modelo.id == modeloEnUso.id
            val descargando = modelo.id == descargandoId
            Surface(
                onClick = { if (modelo.descargado) onSeleccionar(modelo) },
                shape = RoundedCornerShape(18.dp),
                color = Negro,
                border = BorderStroke(1.dp, if (enUso) modelo.color else Borde),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(modelo.color))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(modelo.nombre, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(modelo.detalle, fontSize = 12.sp, color = Gris)
                        }
                        when {
                            enUso -> Etiqueta("En uso", fondo = Blanco, textoColor = Negro, borde = Blanco)
                            modelo.descargado -> Icon(
                                Icons.Filled.Check,
                                contentDescription = "Descargado",
                                tint = Gris,
                                modifier = Modifier.size(20.dp)
                            )
                            descargando -> Text(
                                "${(progresoDescarga * 100).toInt()}%",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = modelo.color
                            )
                            else -> Text("Pendiente", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Gris)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "${modelo.cuantizacion} · ${modelo.tamano} · ${modelo.ram} · ${modelo.velocidad} · contexto ${modelo.contexto}",
                        fontSize = 11.sp,
                        color = Gris
                    )
                    if (descargando) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progresoDescarga },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                            color = modelo.color,
                            trackColor = Borde
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Negro,
            border = BorderStroke(1.dp, BordeFuerte),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Gestor de modelos", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Importa un modelo GGUF desde el almacenamiento de tu teléfono. Se validará y cargará en el motor local antes de habilitar el chat.", fontSize = 12.sp, color = Gris)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onImportar,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Blanco, contentColor = Negro)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Importar modelo GGUF", fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ---------------------------------------------------------------------------
// Cajón de historial
// ---------------------------------------------------------------------------

@Composable
private fun CajonHistorial(
    modelo: ModeloLocal,
    acento: Color,
    conversaciones: List<ConversationStore.Conversation>,
    conversacionActivaId: String?,
    onNuevoChat: () -> Unit,
    onElegirChat: (String) -> Unit,
    onRenombrarChat: (String, String) -> Unit = { _, _ -> },
    onEliminarChat: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    var busqueda by remember { mutableStateOf("") }
    var renombrando by remember { mutableStateOf<ConversationStore.Conversation?>(null) }
    var nuevoTitulo by remember { mutableStateOf("") }
    var eliminando by remember { mutableStateOf<ConversationStore.Conversation?>(null) }
    val filtradas = remember(conversaciones, busqueda) {
        conversaciones.filter { it.title.contains(busqueda.trim(), ignoreCase = true) }
    }

    ModalDrawerSheet(
        drawerContainerColor = Superficie,
        drawerContentColor = Blanco,
        modifier = Modifier.fillMaxWidth(0.84f).widthIn(max = 320.dp).fillMaxHeight()
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Text("Chats", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = busqueda,
                onValueChange = { busqueda = it },
                placeholder = { Text("Buscar chats", color = Gris, fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Gris, modifier = Modifier.size(19.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BordeFuerte,
                    unfocusedBorderColor = Borde,
                    focusedContainerColor = Negro,
                    unfocusedContainerColor = Negro,
                    cursorColor = acento,
                    focusedTextColor = Blanco,
                    unfocusedTextColor = Blanco
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onNuevoChat,
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Blanco, contentColor = Negro),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Nuevo chat", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(20.dp))
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (filtradas.isEmpty()) {
                    Text(
                        if (busqueda.isBlank()) "Todavía no hay conversaciones guardadas." else "No hay conversaciones que coincidan.",
                        fontSize = 13.sp,
                        color = Gris,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Text("CONVERSACIONES", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Gris)
                    Spacer(Modifier.height(8.dp))
                    filtradas.forEach { item ->
                        val selected = item.id == conversacionActivaId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) Color(0xFF202020) else Color.Transparent,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onElegirChat(item.id) }.padding(start = 11.dp, end = 3.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                    Text(
                                        item.title,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${item.messageCount} mensajes",
                                        fontSize = 10.5.sp,
                                        color = Gris,
                                        modifier = Modifier.padding(top = 3.dp)
                                    )
                                }
                                IconButton(onClick = { nuevoTitulo = item.title; renombrando = item }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Renombrar chat", tint = Gris, modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = { eliminando = item }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar chat", tint = Color(0xFFFF5C5C), modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = Borde)
            Spacer(Modifier.height(12.dp))
            renombrando?.let { item ->
                AlertDialog(
                    onDismissRequest = { renombrando = null },
                    title = { Text("Renombrar conversación") },
                    text = {
                        OutlinedTextField(
                            value = nuevoTitulo,
                            onValueChange = { nuevoTitulo = it.take(72) },
                            singleLine = true,
                            label = { Text("Nombre") }
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = nuevoTitulo.isNotBlank(),
                            onClick = {
                                onRenombrarChat(item.id, nuevoTitulo.trim())
                                renombrando = null
                            }
                        ) { Text("Guardar") }
                    },
                    dismissButton = {
                        TextButton(onClick = { renombrando = null }) { Text("Cancelar") }
                    }
                )
            }
            eliminando?.let { item ->
                AlertDialog(
                    onDismissRequest = { eliminando = null },
                    title = { Text("Eliminar conversación") },
                    text = { Text("Se eliminarán «${item.title}» y todos sus mensajes. Esta acción no se puede deshacer.") },
                    confirmButton = {
                        TextButton(onClick = {
                            onEliminarChat(item.id)
                            eliminando = null
                        }) { Text("Eliminar", color = Color(0xFFFF5C5C)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { eliminando = null }) { Text("Cancelar") }
                    }
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(acento))
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(modelo.nombre, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Motor local", fontSize = 11.sp, color = Gris)
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Filled.Settings, contentDescription = "Ajustes", tint = Gris, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun GrupoChats(titulo: String, chats: List<String>, onElegirChat: () -> Unit) {
    if (chats.isEmpty()) return
    Text(titulo, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Gris)
    Spacer(Modifier.height(8.dp))
    chats.forEach { chat ->
        Surface(
            onClick = onElegirChat,
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                chat,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    Spacer(Modifier.height(16.dp))
}

// ---------------------------------------------------------------------------
// Vista previa
// ---------------------------------------------------------------------------

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 390, heightDp = 844)
@Composable
private fun VistaPreviaOdin() {
    Odin()
}

/**
 * Renderiza los SVG del proyecto como recursos locales. Compose aplica el
 * movimiento de interfaz porque Android no ejecuta SMIL dentro de un SVG.
 */
@Composable
fun SvgAssetImage(
    assetPath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    animated: Boolean = false,
    rotate: Boolean = false,
    startupAnimation: Boolean = false
) {
    val context = LocalContext.current
    val startupRotation = remember(assetPath, startupAnimation) {
        Animatable(if (startupAnimation) -180f else 0f)
    }
    val startupAlpha = remember(assetPath, startupAnimation) {
        Animatable(if (startupAnimation) 0f else 1f)
    }
    LaunchedEffect(assetPath, startupAnimation) {
        if (startupAnimation) {
            coroutineScope {
                launch { startupRotation.animateTo(0f, tween(1400, easing = LinearEasing)) }
                startupAlpha.animateTo(1f, tween(900, easing = LinearEasing))
            }
        }
    }
    val bitmap = remember(assetPath) {
        runCatching {
            val svg = SVG.getFromAsset(context.assets, assetPath)
            val image = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
            svg.renderToCanvas(AndroidCanvas(image))
            image.asImageBitmap()
        }.getOrNull()
    }
    val motion = rememberInfiniteTransition(label = "svg-motion-$assetPath")
    val pulse by motion.animateFloat(
        initialValue = 1f,
        targetValue = if (animated) 1.035f else 1f,
        animationSpec = infiniteRepeatable(tween(1450), RepeatMode.Reverse),
        label = "svg-pulse"
    )
    val floatY by motion.animateFloat(
        initialValue = 0f,
        targetValue = if (animated) -2.5f else 0f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "svg-float"
    )
    val rotation by motion.animateFloat(
        initialValue = 0f,
        targetValue = if (rotate) 180f else 0f,
        animationSpec = if (rotate) {
            infiniteRepeatable(
                keyframes {
                    durationMillis = 3000
                    180f at 1650
                    180f at 3000
                },
                RepeatMode.Restart
            )
        } else infiniteRepeatable(tween(1), RepeatMode.Restart),
        label = "svg-rotation"
    )
    val blink by motion.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 3000
                1f at 2040
                0.06f at 2280
                1f at 2520
                1f at 3000
            },
            RepeatMode.Restart
        ),
        label = "svg-blink"
    )
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = modifier.graphicsLayer {
                scaleX = if (startupAnimation) 1f else if (rotate) 1f else pulse
                scaleY = if (startupAnimation) 1f else if (rotate) blink else pulse
                translationY = if (startupAnimation || rotate) 0f else floatY.dp.toPx()
                rotationZ = if (startupAnimation) startupRotation.value else rotation
                alpha = if (startupAnimation) startupAlpha.value else 1f
            }
        )
    }
}