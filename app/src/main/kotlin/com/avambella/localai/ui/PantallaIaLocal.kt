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
 *       PantallaIaLocal(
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
 * - Es interfaz con datos y respuestas de ejemplo (respuestaDemo = true).
 *   Pon respuestaDemo = false cuando conectes tu motor y alimenta los
 *   mensajes desde tu ViewModel.
 * - Adjuntar añade un chip de ejemplo; sustitúyelo por el Uri real que
 *   devuelva tu selector de archivos.
 * - Para grabar audio real necesitas el permiso RECORD_AUDIO en el manifiesto
 *   y pedirlo en tiempo de ejecución antes de onIniciarGrabacion.
 * - La tipografía usa SansSerif; si añades Inter a res/font, cambia
 *   FuenteApp por FontFamily(Font(R.font.inter)) con sus pesos.
 */

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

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
    val descargado: Boolean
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

data class Mensaje(
    val id: Long,
    val rol: Rol,
    val texto: String,
    val adjuntos: List<Adjunto> = emptyList(),
    val modeloNombre: String? = null
)

private val modeloPendiente = ModeloLocal(
    id = "motor-local-pendiente",
    nombre = "Motor IA no conectado",
    detalle = "La interfaz está lista; falta integrar el motor de inferencia",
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
fun PantallaIaLocal(
    modifier: Modifier = Modifier,
    modelosIniciales: List<ModeloLocal> = listOf(modeloPendiente),
    mensajesIniciales: List<Mensaje> = emptyList(),
    onEnviarMensaje: (texto: String, adjuntos: List<Adjunto>, modelo: ModeloLocal) -> Unit = { _, _, _ -> },
    onAdjuntar: (TipoAdjunto) -> Unit = {},
    onSeleccionarModelo: (ModeloLocal) -> Unit = {},
    onIniciarGrabacion: () -> Unit = {},
    onDetenerGrabacion: () -> Unit = {},
    onLeerRespuesta: (String) -> Unit = {}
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

        val acento by animateColorAsState(modelo.color, label = "acento")
        val puedeEnviar = texto.isNotBlank() || adjuntos.isNotEmpty()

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

        // Descarga simulada de un modelo
        LaunchedEffect(descargandoId) {
            val id = descargandoId ?: return@LaunchedEffect
            progresoDescarga = 0f
            while (progresoDescarga < 1f) {
                delay(90)
                progresoDescarga = (progresoDescarga + 0.04f).coerceAtMost(1f)
            }
            modelos = modelos.map { if (it.id == id) it.copy(descargado = true) else it }
            descargandoId = null
        }

        // Desplaza la conversación al final cuando llega un mensaje
        LaunchedEffect(mensajes.size, mensajes.lastOrNull()?.texto?.length) {
            if (mensajes.isNotEmpty()) estadoLista.animateScrollToItem(mensajes.lastIndex)
        }

        fun respuestaDeEjemplo(prompt: String): String = when {
            prompt.contains("zip", ignoreCase = true) ->
                "He revisado el ZIP en tu dispositivo. Contiene el código fuente y un README; " +
                    "el módulo principal es el que concentra casi toda la lógica. ¿Quieres que te " +
                    "explique algún archivo en concreto?"
            prompt.contains("foto", ignoreCase = true) || prompt.contains("imagen", ignoreCase = true) ->
                "En la foto se ve una escena bien iluminada con el sujeto en el centro. " +
                    "Si quieres, te la describo con más detalle o te ayudo a ponerle un pie de foto."
            prompt.contains("código", ignoreCase = true) || prompt.contains("codigo", ignoreCase = true) ->
                "Claro, algo así en Kotlin:\n```kotlin\nfun saludar(nombre: String): String =\n    \"Hola, \$nombre\"\n```\n" +
                    "Dime qué quieres que haga y lo adaptamos."
            else ->
                "Entendido. Estoy corriendo en tu teléfono con ${modelo.nombre}, así que esto " +
                    "no ha salido de aquí. Cuando conectes tu motor local, esta respuesta vendrá " +
                    "del modelo de verdad, token a token."
        }

        fun enviar(textoBruto: String) {
            val limpio = textoBruto.trim()
            if (limpio.isEmpty() && adjuntos.isEmpty()) return
            val adjuntosEnviados = adjuntos
            mensajes = mensajes + Mensaje(
                id = System.nanoTime(),
                rol = Rol.Usuario,
                texto = limpio,
                adjuntos = adjuntosEnviados
            )
            texto = ""
            adjuntos = emptyList()
            onEnviarMensaje(limpio, adjuntosEnviados, modelo)

            if (respuestaDemo) {
                generando = true
                trabajoGeneracion = alcance.launch {
                    delay(750) // «pensando»
                    val idRespuesta = System.nanoTime()
                    val completa = respuestaDeEjemplo(limpio)
                    mensajes = mensajes + Mensaje(idRespuesta, Rol.Ia, "", modeloNombre = modelo.nombre)
                    var i = 0
                    while (i < completa.length) {
                        i = (i + 3).coerceAtMost(completa.length)
                        val parcial = completa.substring(0, i)
                        mensajes = mensajes.map { if (it.id == idRespuesta) it.copy(texto = parcial) else it }
                        delay(14)
                    }
                    generando = false
                }
            }
        }

        fun detenerGeneracion() {
            trabajoGeneracion?.cancel()
            trabajoGeneracion = null
            generando = false
        }

        fun nuevoChat() {
            detenerGeneracion()
            mensajes = emptyList()
            adjuntos = emptyList()
            texto = ""
            alcance.launch { estadoCajon.close() }
        }

        ModalNavigationDrawer(
            drawerState = estadoCajon,
            drawerContent = {
                CajonHistorial(
                    modelo = modelo,
                    acento = acento,
                    onNuevoChat = ::nuevoChat,
                    onElegirChat = { alcance.launch { estadoCajon.close() } }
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
                    if (mensajes.isEmpty()) {
                        Bienvenida(
                            acento = acento,
                            onSugerencia = { enviar(it) }
                        )
                    } else {
                        LazyColumn(
                            state = estadoLista,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            items(mensajes, key = { it.id }) { mensaje ->
                                BurbujaMensaje(mensaje = mensaje, acento = acento)
                            }
                            if (generando && mensajes.lastOrNull()?.rol == Rol.Usuario) {
                                item { IndicadorPensando(acento = acento) }
                            }
                        }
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
                            // TODO: sustituye por la transcripción real en el dispositivo.
                            texto = "Hola, esto es una nota de voz transcrita en tu teléfono."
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
                    // TODO: en tu app, añade el adjunto cuando el selector devuelva el Uri.
                    adjuntos = adjuntos + Adjunto(tipo, tipo.ejemploNombre, tipo.ejemploTamano)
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
                    onSeleccionar = { elegido ->
                        modelo = elegido
                        mostrarModelos = false
                        onSeleccionarModelo(elegido)
                    },
                    onDescargar = { descargandoId = it.id }
                )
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BotonCuadrado(Icons.Filled.Menu, "Historial de chats", onHistorial)
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onModelos() }.padding(vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(acento))
                Spacer(Modifier.width(8.dp))
                Text(
                    modelo.nombre,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Cambiar modelo", tint = Gris, modifier = Modifier.size(20.dp))
            }
            Text("En tu dispositivo · sin internet", fontSize = 12.sp, color = Gris)
        }
        BotonCuadrado(Icons.Filled.Edit, "Nuevo chat", onNuevoChat)
    }
}

@Composable
private fun FranjaEstadoLocal(modelo: ModeloLocal, acento: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Etiqueta(texto = "100% local", fondo = acento, textoColor = Negro, borde = acento)
        Etiqueta(texto = "${modelo.cuantizacion} · ${modelo.tamano}")
        Etiqueta(texto = modelo.velocidad)
        Etiqueta(texto = "Contexto ${modelo.contexto}")
        Etiqueta(texto = modelo.ram)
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
    val sugerencias = listOf(
        "Resume este ZIP" to Icons.Filled.Archive,
        "Explica este código" to Icons.Filled.Description,
        "Escribe un correo" to Icons.Filled.Edit,
        "Analiza una foto" to Icons.Filled.Image
    )
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(56.dp))
        Orbe(acento = acento)
        Spacer(Modifier.height(22.dp))
        Text(
            "¿En qué te ayudo?",
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1).sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Todo corre en tu teléfono. Nada sale de aquí.",
            fontSize = 13.sp,
            color = Gris
        )
        Spacer(Modifier.height(28.dp))
        sugerencias.chunked(2).forEach { fila ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                fila.forEach { (textoSugerencia, icono) ->
                    Surface(
                        onClick = { onSugerencia(textoSugerencia) },
                        shape = RoundedCornerShape(18.dp),
                        color = Superficie,
                        border = BorderStroke(1.dp, Borde),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Icon(icono, contentDescription = null, tint = acento, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(textoSugerencia, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** Anillo cónico girando: el guiño al portal del diseño original. */
@Composable
private fun Orbe(acento: Color) {
    val transicion = rememberInfiniteTransition(label = "orbe")
    val giro by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(5000, easing = LinearEasing), RepeatMode.Restart),
        label = "giro"
    )
    Box(contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(120.dp)) {
            // Halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(acento.copy(alpha = 0.45f), Color.Transparent),
                    center = center,
                    radius = size.minDimension / 2
                ),
                radius = size.minDimension / 2
            )
            // Portal
            rotate(degrees = giro, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, acento, Blanco, Color.Transparent, Color.Transparent, acento, Color.Transparent),
                        center = center
                    ),
                    radius = size.minDimension / 2 - 14.dp.toPx(),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            drawCircle(color = acento, radius = 7.dp.toPx(), center = center)
        }
    }
}

// ---------------------------------------------------------------------------
// Mensajes
// ---------------------------------------------------------------------------

@Composable
private fun BurbujaMensaje(mensaje: Mensaje, acento: Color) {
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
                    modifier = Modifier.fillMaxWidth(0.85f)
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
                Box(Modifier.size(7.dp).clip(CircleShape).background(acento))
                Spacer(Modifier.width(7.dp))
                Text(mensaje.modeloNombre ?: "IA local", fontSize = 12.sp, color = Gris, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            mensaje.adjuntos.forEach { adjunto ->
                TarjetaAdjunto(adjunto)
                Spacer(Modifier.height(6.dp))
            }
            TextoConCodigo(mensaje.texto)
            if (mensaje.texto.isNotEmpty()) {
                Row(modifier = Modifier.padding(top = 6.dp)) {
                    IconButton(
                        onClick = { portapapeles.setText(AnnotatedString(mensaje.texto)) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copiar", tint = Gris, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = { /* TODO: regenerar con tu motor */ }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Regenerar", tint = Gris, modifier = Modifier.size(18.dp))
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
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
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
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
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
                                    modelo.nombre.substringBefore(" ·"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    Icons.Filled.KeyboardArrowDown,
                                    contentDescription = null,