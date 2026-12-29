package com.avambella.localai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.Window
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.avambella.localai.app.agent.McpClientManager

private val SBg = Color(0xFF000000)
private val SSurface = Color(0xFF0F0F0F)
private val SSurface2 = Color(0xFF161616)
private val SBorder = Color(0xFF222222)
private val SBorder2 = Color(0xFF333333)
private val SGray = Color(0xFF8E8E93)
private val SGray2 = Color(0xFF5C5C60)
private val SPink = Color(0xFFFF5C8A)
private val STeal = Color(0xFF00D1B2)
private val SAmber = Color(0xFFFFB020)
private val SBlue = Color(0xFF3EA6FF)
private val SGreen = Color(0xFF9BE15D)
private val SRed = Color(0xFFFF453A)
private val SViolet = Color(0xFF8B6CFF)

private data class AccentChoice(val name: String, val color: Color)
private val accentChoices = listOf(
    AccentChoice("Violeta", SViolet), AccentChoice("Rosa", SPink),
    AccentChoice("Turquesa", STeal), AccentChoice("Ámbar", SAmber),
    AccentChoice("Azul", SBlue)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Ajustes(
    modifier: Modifier = Modifier,
    onOpenChat: () -> Unit = {},
    onOpenModels: () -> Unit = {},
    onOpenVoice: () -> Unit = {},
    initialSheet: String? = null,
    mcpManager: McpClientManager? = null
) {
    var query by remember { mutableStateOf("") }
    var accent by remember { mutableStateOf(SViolet) }
    var accentName by remember { mutableStateOf("Violeta") }
    var darkTheme by remember { mutableStateOf(false) }
    var temp by remember { mutableFloatStateOf(.7f) }
    var voiceSpeed by remember { mutableFloatStateOf(1f) }
    var textScale by remember { mutableFloatStateOf(1f) }
    var context by remember { mutableStateOf("8K") }
    var threads by remember { mutableStateOf("Auto") }
    var gpu by remember { mutableStateOf(true) }
    var streaming by remember { mutableStateOf(true) }
    var autoRead by remember { mutableStateOf(true) }
    var offline by remember { mutableStateOf(true) }
    var history by remember { mutableStateOf(true) }
    var encrypt by remember { mutableStateOf(true) }
    var animations by remember { mutableStateOf(true) }
    var selectedModel by remember { mutableStateOf("Qwen 2.5 · 7B") }
    var sheet by remember(initialSheet) { mutableStateOf(initialSheet) }
    var toast by remember { mutableStateOf<String?>(null) }
    val bg = if (darkTheme) Color(0xFF121214) else SBg
    val surface = if (darkTheme) Color(0xFF1A1A1C) else SSurface
    val border = if (darkTheme) Color(0xFF2C2C2E) else SBorder
    fun normalizeSearch(value: String) = java.text.Normalizer.normalize(value.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
    fun matches(words: String) = query.isBlank() || normalizeSearch(words).contains(normalizeSearch(query.trim()))
    val monitorVisible = matches("monitor dispositivo rendimiento ram memoria temperatura cpu procesador gpu grafica fps fotogramas velocidad tokens segundo bateria termico")
    val modelVisible = matches("modelo predeterminado qwen llama mistral phi gemma elegir cambiar temperatura creatividad precision aleatoriedad contexto maximo tokens memoria conversacion 2k 4k 8k hilos cpu nucleos procesador rendimiento gpu aceleracion grafica vulkan velocidad streaming respuestas palabra por palabra tiempo real")
    val voiceVisible = matches("voz dora kokoro ef_dora elegida femenina paquete descargado 295 mb variante gpu modelo velocidad lectura rapido lento leer respuestas automaticamente idioma espanol lenguaje probar escuchar prueba audio")
    val providerVisible = matches("proveedores api openai anthropic gemini remoto endpoint clave modelos conectar")
    val skillsVisible = matches("skills habilidades skill.md extensiones instrucciones markdown importar agente")
    val permissionsVisible = matches("permisos herramientas seguridad agente autorizacion permitir denegar preguntar acceso")
    val mcpVisible = matches("mcp servidores herramientas externas protocolo contexto conectar servidor")
    val privacyVisible = matches("privacidad modo sin internet offline red datos conexion guardar historial chats conversaciones cifrar seguridad clave dispositivo telemetria estadisticas rastreo seguimiento")
    val storageVisible = matches("almacenamiento espacio uso gb modelos voz chats gestionar descargados borrar modelo cache limpiar temporal exportar copia respaldo historial")
    val appearanceVisible = matches("apariencia tema amoled negro oscuro pantalla color acento violeta rosa turquesa ambar azul personalizar tamano texto letra fuente grande pequeno animaciones movimiento efectos transiciones")
    val aboutVisible = matches("acerca version app informacion licencias kokoro apache codigo abierto legal restablecer ajustes fabrica valores predeterminados reiniciar")

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(modifier.widthIn(max = 430.dp).fillMaxHeight().background(bg).statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ajustes", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-.8).sp, color = Color.White)
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(STeal))
                            Spacer(Modifier.width(7.dp))
                            Text("Modelos locales y proveedores API bajo tu control", fontSize = 12.5.sp, color = SGray)
                        }
                    }
                    SettingsOrb(accent, 44)
                }
                Spacer(Modifier.height(14.dp))
                Surface(color = surface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth().height(44.dp)) {
                    Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Search, null, tint = SGray, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(9.dp))
                        BasicTextField(
                            value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f), singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.5.sp),
                            cursorBrush = SolidColor(accent),
                            decorationBox = { field -> if (query.isEmpty()) Text("Buscar en ajustes…", color = SGray2, fontSize = 14.5.sp); field() }
                        )
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, "Limpiar búsqueda", tint = SGray, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 22.dp)
            ) {
                if (query.isBlank()) {
                    SettingsStatusCard(accent, selectedModel, temp, surface, border, darkTheme)
                    Spacer(Modifier.height(22.dp))
                }
                if (monitorVisible) MonitorDeviceSection(surface, border, accent)
                if (modelVisible) SettingsSection("Modelo", SViolet, surface, border) {
                    if (matches("modelo predeterminado qwen llama mistral phi gemma elegir cambiar")) SettingRow(Icons.Filled.Psychology, SViolet, "Modelo predeterminado", "El que responde al abrir un chat nuevo", selectedModel, border, onClick = { sheet = "models" })
                    if (matches("temperatura creatividad precision aleatoriedad")) SettingSlider(Icons.Filled.Tune, Color(0xFFFF6B4A), "Temperatura", "Qué tan creativas o precisas son las respuestas", temp, 0f, 1f, "Preciso", "Creativo", accent, { temp = it }, { fmt(it, 2) })
                    if (matches("contexto maximo tokens memoria conversacion 2k 4k 8k")) SettingSegment(Icons.Filled.Memory, SBlue, "Contexto máximo", "Cuánto recuerda de la conversación. Más contexto usa más RAM", listOf("2K", "4K", "8K"), context, accent) { context = it; toast = "Contexto máximo: " + it + " tokens" }
                    if (matches("hilos cpu nucleos procesador rendimiento")) SettingSegment(Icons.Filled.Memory, STeal, "Hilos de CPU", "Núcleos dedicados a generar texto", listOf("Auto", "4", "6", "8"), threads, accent) { threads = it; toast = "Hilos de CPU: " + it }
                    if (matches("gpu aceleracion grafica vulkan velocidad")) SettingSwitch(Icons.Filled.Speed, SAmber, "Usar GPU", "Acelera la generación con la gráfica del teléfono", gpu, accent) { gpu = it; toast = if (it) "GPU activada" else "GPU desactivada, solo CPU" }
                    if (matches("streaming respuestas palabra por palabra tiempo real")) SettingSwitch(Icons.Filled.Stream, SPink, "Respuestas en streaming", "El texto aparece palabra por palabra mientras se genera", streaming, accent) { streaming = it; toast = if (it) "Streaming activado" else "Streaming desactivado" }
                }
                if (voiceVisible) SettingsSection("Voz", SPink, surface, border) {
                    if (matches("voz dora kokoro ef_dora elegida femenina")) SettingRow(Icons.Filled.RecordVoiceOver, SPink, "Voz elegida", "Dora · ef_dora · Kokoro-82M, femenina en español", "Activa", border, true, onClick = { toast = "Dora (ef_dora) es tu voz elegida" })
                    if (matches("paquete de voz kokoro descargado 295 mb variante gpu modelo voz")) SettingRow(Icons.Filled.GraphicEq, SViolet, "Paquete de voz", "295 MB · variante GPU · habla sin internet", "Descargado", border, true, onClick = {})
                    if (matches("velocidad de lectura voz hablar rapido lento")) SettingSlider(Icons.Filled.Speed, SBlue, "Velocidad de lectura", "Qué tan rápido lee Dora las respuestas", voiceSpeed, .5f, 1.5f, "0,5×", "1,5×", accent, { voiceSpeed = it }, { fmt(it, 1) + "×" })
                    if (matches("leer respuestas automaticamente voz automatica hablar sola")) SettingSwitch(Icons.Filled.VolumeUp, STeal, "Leer respuestas automáticamente", "Dora lee cada respuesta apenas termina de generarse", autoRead, accent) { autoRead = it; toast = if (it) "Dora leerá las respuestas sola" else "Lectura automática desactivada" }
                    if (matches("idioma espanol lenguaje voz")) SettingRow(Icons.Filled.Language, SAmber, "Idioma", "De la interfaz y de la voz", "Español", border, onClick = { toast = "Idioma: Español" })
                    if (matches("probar voz escuchar dora prueba audio")) Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("Frase de prueba: «Hola, soy Dora. Te leo las respuestas sin usar internet.»", color = SGray, fontSize = 13.sp, lineHeight = 19.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { toast = "La prueba de voz aún no está conectada" }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black), shape = RoundedCornerShape(22.dp)) {
                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(7.dp)); Text("Probar voz", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                if (providerVisible || skillsVisible || permissionsVisible || mcpVisible) SettingsSection("Inteligencia", SViolet, surface, border) {
                    if (providerVisible) SettingRow(Icons.Filled.Cloud, SViolet, "Proveedores API", "OpenAI compatible · Anthropic · Gemini", border = border, chevron = true, onClick = { sheet = "providers" })
                    if (skillsVisible) SettingRow(Icons.Filled.Extension, SViolet, "Skills", "Importar y administrar instrucciones SKILL.md", border = border, chevron = true, onClick = { sheet = "skills" })
                    if (permissionsVisible) SettingRow(Icons.Filled.Security, SViolet, "Permisos de herramientas", "Acceso explícito y denegación predeterminada", border = border, chevron = true, onClick = { sheet = "permissions" })
                    if (mcpVisible) SettingRow(Icons.Filled.Hub, SBlue, "Servidores MCP", "Conectar herramientas y servicios externos", border = border, chevron = true, onClick = { sheet = "mcp" })
                }
                if (privacyVisible) SettingsSection("Privacidad", STeal, surface, border) {
                    if (matches("modo sin internet offline red datos conexion")) SettingSwitch(Icons.Filled.WifiOff, STeal, "Modo sin internet", "La app no hace ninguna conexión de red", offline, accent) { offline = it; toast = if (it) "Modo sin internet activado" else "Ojo: la app podrá conectarse a la red" }
                    if (matches("guardar historial chats conversaciones")) SettingSwitch(Icons.Filled.Save, SBlue, "Guardar historial de chats", "Las conversaciones quedan en este teléfono", history, accent) { history = it; toast = if (it) "Historial activado" else "Los chats nuevos no se guardarán" }
                    if (matches("cifrar chats cifrado seguridad clave dispositivo")) SettingSwitch(Icons.Filled.Lock, SViolet, "Cifrar chats en el dispositivo", "Protegidos con la clave del propio teléfono", encrypt, accent) { encrypt = it; toast = if (it) "Chats cifrados en el dispositivo" else "Cifrado desactivado" }
                    if (matches("telemetria estadisticas rastreo seguimiento datos")) SettingRow(Icons.Filled.Analytics, SGray2, "Telemetría", "No se recopila ningún dato de uso", "Desactivada", border, onClick = {})
                }
                if (storageVisible) SettingsSection("Almacenamiento", SAmber, surface, border) {
                    if (matches("almacenamiento espacio uso gb modelos voz chats")) StorageBreakdown()
                    if (matches("gestionar modelos descargados borrar modelo espacio")) SettingRow(Icons.Filled.Folder, SViolet, "Gestionar modelos descargados", "5 modelos · 9,2 GB en total", border = border, chevron = true, onClick = onOpenModels)
                    if (matches("borrar cache limpiar temporal espacio")) SettingRow(Icons.Filled.DeleteSweep, SAmber, "Borrar caché", "Libera 112 MB de archivos temporales", "112 MB", border, onClick = { toast = "La limpieza de caché aún no está conectada" })
                    if (matches("exportar chats copia respaldo descargar historial")) SettingRow(Icons.Filled.FileDownload, STeal, "Exportar chats", "Guarda una copia de tus conversaciones", border = border, chevron = true, onClick = { toast = "La exportación de chats aún no está conectada" })
                    if (matches("borrar todos los chats eliminar historial peligro")) SettingRow(Icons.Filled.DeleteForever, SRed, "Borrar todos los chats", "Se elimina el historial completo, sin vuelta atrás", border = border, danger = true, onClick = { sheet = "delete" })
                }
                if (appearanceVisible) SettingsSection("Apariencia", SBlue, surface, border) {
                    if (matches("tema amoled negro oscuro apariencia pantalla")) SettingSegment(Icons.Filled.DarkMode, SBlue, "Tema", "AMOLED apaga los píxeles y ahorra batería", listOf("AMOLED negro", "Oscuro"), if (darkTheme) "Oscuro" else "AMOLED negro", accent) { darkTheme = it == "Oscuro"; toast = if (darkTheme) "Tema oscuro" else "Tema AMOLED negro" }
                    if (matches("color de acento violeta rosa turquesa ambar azul personalizar")) Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingIcon(SPink, Icons.Filled.Palette); Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Color de acento", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(accentName + " · tiñe botones, halo e interruptores", color = SGray, fontSize = 12.sp)
                            }
                        }
                        Row(Modifier.padding(start = 48.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            accentChoices.forEach { option ->
                                Box(Modifier.size(40.dp).clip(CircleShape).background(option.color).border(if (option.color == accent) 3.dp else 0.dp, Color.White, CircleShape).clickable { accent = option.color; accentName = option.name; toast = "Color de acento: " + option.name }, contentAlignment = Alignment.Center) {
                                    if (option.color == accent) Icon(Icons.Filled.Check, null, tint = Color.Black, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                    if (matches("tamano de texto letra fuente grande pequeno")) SettingSlider(Icons.Filled.FormatSize, SGreen, "Tamaño de texto", "Así se verá el texto de la app", textScale, .85f, 1.2f, "A", "A", accent, { textScale = it }, { (it * 100).toInt().toString() + "%" })
                    if (matches("animaciones movimiento efectos transiciones")) SettingSwitch(Icons.Filled.Animation, SAmber, "Animaciones", "Halo girando, transiciones y efectos", animations, accent) { animations = it; toast = if (it) "Animaciones activadas" else "Animaciones desactivadas" }
                }
                if (aboutVisible) SettingsSection("Acerca de", SGray, surface, border) {
                    if (matches("version app acerca de informacion")) SettingRow(Icons.Filled.Info, SGray2, "Versión de la app", "IA local para Android", "1.0.0", border, mono = true, onClick = {})
                    if (matches("licencias kokoro apache codigo abierto legal")) SettingRow(Icons.Filled.Description, STeal, "Licencias", "Kokoro-82M y modelos, Apache-2.0", border = border, chevron = true, onClick = { sheet = "licenses" })
                    if (matches("restablecer ajustes fabrica valores predeterminados reiniciar")) SettingRow(Icons.Filled.RestartAlt, SRed, "Restablecer ajustes", "Vuelve a los valores de fábrica. Tus chats no se tocan", border = border, danger = true, onClick = { sheet = "reset" })
                }
                if (query.isNotBlank() && !(monitorVisible || modelVisible || voiceVisible || privacyVisible || storageVisible || appearanceVisible || aboutVisible)) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.SearchOff, null, tint = SGray2, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(14.dp)); Text("Sin resultados", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Ningún ajuste coincide con «" + query + "».", color = SGray, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Tu IA, tu voz y tus chats viven en este teléfono.\nSin cuentas y sin nube.", Modifier.fillMaxWidth().padding(horizontal = 18.dp), color = SGray2, fontSize = 11.5.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
            }
            Row(Modifier.fillMaxWidth().background(bg).navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp)) {
                BottomTab("Chat", Icons.Filled.ChatBubbleOutline, false, accent, onOpenChat)
                BottomTab("Modelos", Icons.Filled.Memory, false, accent, onOpenModels)
                BottomTab("Voz", Icons.Filled.RecordVoiceOver, false, accent, onOpenVoice)
                BottomTab("Ajustes", Icons.Filled.Settings, true, accent) {}
            }
        }
        toast?.let { message ->
            Surface(Modifier.align(Alignment.BottomCenter).padding(bottom = 82.dp).clickable { toast = null }, color = Color.White, shape = RoundedCornerShape(20.dp), shadowElevation = 8.dp) {
                Text(message, color = Color.Black, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
    }

    }

    if (sheet != null) {
        val current = sheet
        ModalBottomSheet(onDismissRequest = { sheet = null }, containerColor = surface, contentColor = Color.White) {
            when (current) {
                "models" -> {
                    Text("Modelo predeterminado", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 20.dp))
                    Text("Guardados en tu teléfono. Cambiar de modelo no necesita internet.", color = SGray, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp))
                    listOf(
                        "Qwen 2.5 · 7B" to "7B parámetros · Q4_K_M · 4,7 GB · RAM 5,2 GB · ~18 tok/s",
                        "Llama 3.2 · 3B" to "3B parámetros · Q4_K_M · 2,0 GB · RAM 2,6 GB · ~32 tok/s",
                        "Mistral · 7B" to "7B parámetros · Q4_K_M · 4,4 GB · RAM 5,0 GB · ~17 tok/s",
                        "Phi-3 Mini · 3,8B" to "3,8B parámetros · Q4_K_M · 2,3 GB · RAM 2,9 GB · ~26 tok/s",
                        "Gemma 2 · 2B" to "2B parámetros · Q4_K_M · 1,6 GB · RAM 2,1 GB · ~40 tok/s"
                    ).forEach { (name, specs) ->
                        Surface(onClick = { selectedModel = name; sheet = null; toast = "Modelo predeterminado: " + name }, color = SSurface2, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, if (name == selectedModel) accent else SBorder), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(11.dp).clip(CircleShape).background(accent)); Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) { Text(name, fontSize = 14.5.sp, fontWeight = FontWeight.Bold); Text(specs, fontSize = 11.5.sp, color = SGray, lineHeight = 16.sp) }
                                if (name == selectedModel) Icon(Icons.Filled.CheckCircle, null, tint = accent)
                            }
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                }
                "providers" -> {
                    Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
                        ProviderManager()
                    }
                }
                "skills" -> {
                    Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
                        SkillManager()
                    }
                }
                "permissions" -> {
                    Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
                        ToolPermissionManager()
                    }
                }
                "mcp" -> {
                    val manager = mcpManager
                    if (manager == null) {
                        Text("El gestor MCP no está disponible.", color = SGray, modifier = Modifier.padding(20.dp))
                    } else {
                        McpServerManager(manager)
                    }
                }
                "licenses" -> {
                    Text("Licencias", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 20.dp))
                    Text("Componentes de código abierto que usa la app.", color = SGray, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp))
                    LicenseItem("Kokoro-82M · voz Dora (ef_dora)", "Licencia Apache-2.0. Modelo de voz local, libre para uso personal y comercial.")
                    LicenseItem("Qwen 2.5 · Llama 3.2 · Mistral · Phi-3 · Gemma 2", "Cada modelo conserva la licencia de su autor. Revisa las condiciones antes de un uso comercial.")
                    LicenseItem("Motor de inferencia local", "Licencia MIT. Ejecuta los modelos .gguf directo en el procesador del teléfono.")
                    Spacer(Modifier.height(24.dp))
                }
                "delete", "reset" -> {
                    Text(if (current == "delete") "¿Borrar todos los chats?" else "¿Restablecer ajustes?", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), textAlign = TextAlign.Center)
                    Text(if (current == "delete") "Se eliminará el historial completo de este teléfono. Esta acción no se puede deshacer." else "Se restaurarán los valores predeterminados. Tus chats no se tocan.", color = SGray, fontSize = 12.5.sp, modifier = Modifier.fillMaxWidth().padding(20.dp), textAlign = TextAlign.Center)
                    Button(onClick = { sheet = null; toast = if (current == "delete") "El borrado de chats aún no está conectado" else "Restablecimiento aún no conectado" }, colors = ButtonDefaults.buttonColors(containerColor = SRed), modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { Text(if (current == "delete") "Sí, borrar todo" else "Restablecer", fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { sheet = null }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { Text("Cancelar") }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsOrb(accent: Color, size: Int) {
    val infinite = rememberInfiniteTransition(label = "settings-orb")
    val rotation by infinite.animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(6500, easing = androidx.compose.animation.core.LinearEasing)), label = "rotation")
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            rotate(rotation) {
                drawCircle(Brush.sweepGradient(listOf(Color.Transparent, accent, Color.White, Color.Transparent, accent, Color.Transparent)), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            }
        }
        Box(Modifier.size((size / 2).dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color.White, accent, Color.Black))))
    }
}

@Composable
private fun SettingsStatusCard(accent: Color, model: String, temp: Float, surface: Color, border: Color, darkTheme: Boolean) {
    Surface(color = surface, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
        Box {
            Box(Modifier.fillMaxWidth().height(160.dp).background(Brush.radialGradient(listOf(accent.copy(alpha = .22f), Color.Transparent))))
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsOrb(accent, 54)
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text("MODELO ACTIVO", color = SGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = .4.sp)
                        Text(model, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Q4_K_M · 4,7 GB · contexto 8K", color = SGray, fontSize = 12.sp)
                    }
                    Surface(color = accent, shape = RoundedCornerShape(20.dp)) { Text("Sin conexión necesaria", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) }
                }
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    StatusStat("~18 tok/s", "Velocidad de respuesta", Modifier.weight(1f), border, darkTheme)
                    StatusStat("5,2 GB", "RAM en uso", Modifier.weight(1f), border, darkTheme)
                    StatusStat(fmt(temp, 1), "Temperatura", Modifier.weight(1f), border, darkTheme)
                }
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Shield, null, tint = STeal, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(8.dp))
                    Text("Nada sale de tu teléfono. Ni tus chats, ni tus archivos, ni tu voz.", color = SGray, fontSize = 11.5.sp, lineHeight = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun StatusStat(value: String, label: String, modifier: Modifier = Modifier, border: Color = SBorder, darkTheme: Boolean = false) {
    val statBackground = if (darkTheme) Color(0x33000000) else Color(0x55000000)
    Column(modifier.background(statBackground, RoundedCornerShape(14.dp)).border(1.dp, border, RoundedCornerShape(14.dp)).padding(11.dp)) {
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, color = SGray, fontSize = 10.5.sp, lineHeight = 13.sp)
    }
}

@Composable
private fun SettingsSection(title: String, color: Color, surface: Color, border: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 22.dp)) {
        Row(Modifier.padding(start = 4.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(color)); Spacer(Modifier.width(8.dp))
            Text(title.uppercase(), color = SGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = .6.sp)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(surface).border(1.dp, border, RoundedCornerShape(18.dp)), content = content)
    }
}

@Composable
private fun SettingIcon(color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.Black, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector, iconColor: Color, title: String, subtitle: String,
    value: String? = null, border: Color = SBorder, status: Boolean = false, chevron: Boolean = false,
    danger: Boolean = false, mono: Boolean = false, onClick: () -> Unit
) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        SettingIcon(iconColor, icon); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = if (danger) SRed else Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
            Text(subtitle, color = SGray, fontSize = 12.sp, lineHeight = 17.sp)
        }
        if (value != null) {
            if (status) Surface(color = STeal.copy(alpha = .13f), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, STeal.copy(alpha = .33f))) {
                Text(value, color = STeal, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
            } else Text(value, color = SGray, fontSize = if (mono) 11.5.sp else 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (chevron) Icon(Icons.Filled.ChevronRight, null, tint = SGray2, modifier = Modifier.padding(start = 8.dp).size(16.dp))
    }
    HorizontalDivider(color = border, modifier = Modifier.padding(start = 62.dp))
}

@Composable
private fun SettingSwitch(icon: androidx.compose.ui.graphics.vector.ImageVector, iconColor: Color, title: String, subtitle: String, checked: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp).clickable { onChange(!checked) }.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        SettingIcon(iconColor, icon); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
            Text(subtitle, color = SGray, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent, uncheckedThumbColor = SGray, uncheckedTrackColor = Color(0xFF2C2C2E), uncheckedBorderColor = Color.Transparent))
    }
    HorizontalDivider(color = SBorder, modifier = Modifier.padding(start = 62.dp))
}

@Composable
private fun SettingSlider(
    icon: androidx.compose.ui.graphics.vector.ImageVector, iconColor: Color, title: String, subtitle: String,
    value: Float, min: Float, max: Float, left: String, right: String, accent: Color,
    onChange: (Float) -> Unit, format: (Float) -> String
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingIcon(iconColor, icon); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text(title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold); Text(subtitle, color = SGray, fontSize = 12.sp, lineHeight = 17.sp) }
        }
        Column(Modifier.padding(start = 48.dp, top = 8.dp, end = 2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(left, color = SGray2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Surface(color = accent, shape = RoundedCornerShape(14.dp)) { Text(format(value), color = Color.Black, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)) }
                Text(right, color = SGray2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Slider(value = value, onValueChange = onChange, valueRange = min..max, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent, inactiveTrackColor = Color(0xFF2C2C2E)))
        }
    }
    HorizontalDivider(color = SBorder, modifier = Modifier.padding(start = 62.dp))
}

@Composable
private fun SettingSegment(
    icon: androidx.compose.ui.graphics.vector.ImageVector, iconColor: Color, title: String, subtitle: String,
    options: List<String>, selected: String, accent: Color, onSelect: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingIcon(iconColor, icon); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text(title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold); Text(subtitle, color = SGray, fontSize = 12.sp, lineHeight = 17.sp) }
        }
        Row(Modifier.padding(start = 48.dp, top = 9.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SBg.copy(alpha = .55f)).border(1.dp, SBorder, RoundedCornerShape(14.dp)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            options.forEach { option ->
                val active = option == selected
                Box(Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(11.dp)).background(if (active) Color.White else Color.Transparent).clickable { onSelect(option) }, contentAlignment = Alignment.Center) {
                    Text(option, color = if (active) Color.Black else SGray, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
    HorizontalDivider(color = SBorder, modifier = Modifier.padding(start = 62.dp))
}

@Composable
private fun StorageBreakdown() {
    Column(Modifier.fillMaxWidth().padding(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("9,6 GB usados", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Text("por esta app", color = SGray, fontSize = 12.sp)
        }
        Row(Modifier.fillMaxWidth().padding(top = 11.dp).height(12.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF242426))) {
            Box(Modifier.weight(9.2f).fillMaxHeight().background(SViolet))
            Spacer(Modifier.width(2.dp)); Box(Modifier.weight(.295f).fillMaxHeight().background(SPink))
            Spacer(Modifier.width(2.dp)); Box(Modifier.weight(.048f).fillMaxHeight().background(SBlue))
            Spacer(Modifier.width(2.dp)); Box(Modifier.weight(.112f).fillMaxHeight().background(SGray2))
        }
        Spacer(Modifier.height(13.dp))
        listOf(SViolet to ("Modelos descargados" to "9,2 GB"), SPink to ("Voz Dora (Kokoro)" to "295 MB"), SBlue to ("Chats e historial" to "48 MB"), SGray2 to ("Caché temporal" to "112 MB")).forEach { (color, item) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color)); Spacer(Modifier.width(9.dp))
                Text(item.first, Modifier.weight(1f), color = Color(0xFFE8E8EC), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Text(item.second, color = SGray, fontSize = 12.sp)
            }
        }
    }
    HorizontalDivider(color = SBorder)
}

@Composable
private fun LicenseItem(title: String, description: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp).clip(RoundedCornerShape(14.dp)).background(SSurface2).border(1.dp, SBorder, RoundedCornerShape(14.dp)).padding(13.dp)) {
        Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        Text(description, color = SGray, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun BottomTab(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth(.25f).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(width = 46.dp, height = 28.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) accent.copy(alpha = .16f) else Color.Transparent), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (selected) accent else SGray, modifier = Modifier.size(22.dp))
        }
        Text(label, color = if (selected) accent else SGray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}


@Composable
private fun MonitorDeviceSection(surface: Color, border: Color, accent: Color) {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf<DeviceSnapshot?>(null) }
    var fps by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    LaunchedEffect(Unit) {
        while (true) {
            snapshot = withContext(Dispatchers.IO) { DeviceMonitor.read(context) }
            delay(1000)
        }
    }
    DisposableEffect(view) {
        val activity = generateSequence(view.context) { current ->
            (current as? android.content.ContextWrapper)?.baseContext
        }.filterIsInstance<Activity>().firstOrNull()
        if (activity != null && android.os.Build.VERSION.SDK_INT >= 24) {
            var frames = 0
            var windowStart = android.os.SystemClock.elapsedRealtime()
            val listener = Window.OnFrameMetricsAvailableListener { _, _, _ ->
                frames++
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - windowStart >= 1000L) {
                    fps = frames
                    frames = 0
                    windowStart = now
                }
            }
            activity.window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
            onDispose { activity.window.removeOnFrameMetricsAvailableListener(listener) }
        } else {
            onDispose { }
        }
    }
    SettingsSection("Monitor del dispositivo", STeal, surface, border) {
        val data = snapshot
        if (data == null) {
            Text("Midiendo recursos del teléfono…", color = SGray, fontSize = 12.5.sp, modifier = Modifier.padding(16.dp))
        } else {
            val usedRam = (data.totalRamMb - data.availableRamMb).coerceAtLeast(0)
            val usedPercent = if (data.totalRamMb > 0) usedRam.toFloat() / data.totalRamMb else 0f
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Memoria RAM", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${usedRam} / ${data.totalRamMb} MB", color = SGray, fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { usedPercent.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)), color = accent, trackColor = SSurface2)
                Text("Disponible: ${data.availableRamMb} MB · Proceso de Ojo de Odín: ${data.appPssMb} MB", color = SGray, fontSize = 11.5.sp, modifier = Modifier.padding(top = 6.dp))
                HorizontalDivider(color = SBorder, modifier = Modifier.padding(vertical = 12.dp))
                MonitorMetricRow("CPU", data.cpuPercent?.let { "$it%" } ?: "Calculando…", data.cpuPercent?.let { (it / 100f).coerceIn(0f, 1f) }, SBlue)
                MonitorMetricRow("Temperatura de batería", data.batteryTempC?.let { String.format(Locale("es", "ES"), "%.1f °C", it) } ?: "No disponible", null, SAmber)
                MonitorMetricRow("Estado térmico Android", data.thermalLabel, null, SRed)
                MonitorMetricRow("GPU", data.gpuLabel, null, SViolet)
                MonitorMetricRow("FPS de interfaz", "$fps FPS · estimación de frames de Compose", null, STeal)
                MonitorMetricRow("Generación IA", String.format(Locale("es", "ES"), "%.2f tokens/s", DeviceMonitor.tokensPerSecond()), null, SPink)
                Text("Actualización cada segundo. La temperatura mostrada es la de batería, no la del chip. Android no ofrece una lectura GPU/FPS universal; GPU queda como no disponible y los FPS son una estimación de los frames observados por Compose.", color = SGray2, fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
private fun MonitorMetricRow(label: String, value: String, progress: Float?, tint: Color) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(tint))
                Spacer(Modifier.width(8.dp))
                Text(label, color = Color(0xFFE8E8EC), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(value, color = Color.White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (progress != null) {
            Spacer(Modifier.height(5.dp))
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(8.dp)), color = tint, trackColor = SSurface2)
        }
    }
}

private fun fmt(value: Float, decimals: Int): String =
    String.format(Locale("es", "ES"), "%." + decimals + "f", value).replace('.', ',')
