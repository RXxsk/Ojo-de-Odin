package com.avambella.localai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.avambella.localai.agent.AndroidCredentialVault
import com.avambella.localai.agent.ApiProvider
import com.avambella.localai.agent.ProviderAuth
import com.avambella.localai.agent.ProviderModel
import com.avambella.localai.agent.ProviderProtocol
import com.avambella.localai.agent.ProviderRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val ProviderBg = Color(0xFF0F0F0F)
private val ProviderBorder = Color(0xFF292929)
private val ProviderGray = Color(0xFF96969B)

@Composable
fun ProviderManager() {
    val context = LocalContext.current
    val registry = remember(context) { ProviderRegistry(context) }
    val vault = remember(context) { AndroidCredentialVault(context) }
    val scope = rememberCoroutineScope()
    var providers by remember { mutableStateOf(registry.list()) }
    var name by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("https://api.openai.com/v1") }
    var modelId by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf(ProviderProtocol.OPENAI_CHAT_COMPLETIONS) }
    var supportsTools by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun defaultUrl(value: ProviderProtocol) = when (value) {
        ProviderProtocol.OPENAI_CHAT_COMPLETIONS -> "https://api.openai.com/v1"
        ProviderProtocol.ANTHROPIC_MESSAGES -> "https://api.anthropic.com"
        ProviderProtocol.GOOGLE_GEMINI -> "https://generativelanguage.googleapis.com"
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Proveedores API", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text("Conecta modelos remotos por HTTPS. Las claves se cifran con Android Keystore; el registro solo conserva una referencia opaca.", color = ProviderGray, fontSize = 12.sp, lineHeight = 17.sp)
        if (providers.isEmpty()) Text("Todavía no hay proveedores configurados.", color = ProviderGray, fontSize = 13.sp)
        providers.forEach { provider ->
            Surface(color = ProviderBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, ProviderBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Router, null, tint = Color(0xFF8B6CFF))
                        Column(Modifier.weight(1f).padding(start = 9.dp)) {
                            Text(provider.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${provider.models.size} modelo(s) · ${provider.protocol.name}", color = ProviderGray, fontSize = 10.sp)
                        }
                        Switch(checked = provider.enabled, onCheckedChange = { enabled ->
                            scope.launch {
                                withContext(Dispatchers.IO) { registry.save(provider.copy(enabled = enabled)) }
                                providers = withContext(Dispatchers.IO) { registry.list() }
                            }
                        })
                        IconButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    val removed = registry.delete(provider.id)
                                    if (removed) provider.credentialRef?.let(vault::delete)
                                }
                                providers = withContext(Dispatchers.IO) { registry.list() }
                            }
                        }) { Icon(Icons.Filled.DeleteOutline, "Eliminar proveedor", tint = Color(0xFFFF5C5C)) }
                    }
                    Text(provider.baseUrl, color = ProviderGray, fontSize = 11.sp)
                    provider.models.forEach { model -> Text("• ${model.displayName} (${model.id})", color = Color.White, fontSize = 12.sp) }
                }
            }
        }
        Text("Añadir proveedor", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
        OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, label = { Text("Nombre del proveedor") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = providerFieldColors())
        Surface(color = ProviderBg, border = BorderStroke(1.dp, ProviderBorder), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable { menuExpanded = true }) {
            Text(protocolLabel(protocol) + "  ▾", color = Color.White, modifier = Modifier.padding(14.dp))
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            ProviderProtocol.entries.forEach { item ->
                DropdownMenuItem(text = { Text(protocolLabel(item)) }, onClick = {
                    protocol = item
                    baseUrl = defaultUrl(item)
                    menuExpanded = false
                })
            }
        }
        OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it.take(512) }, label = { Text("Endpoint base HTTPS") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth(), colors = providerFieldColors())
        OutlinedTextField(value = modelId, onValueChange = { modelId = it.take(160) }, label = { Text("ID del modelo") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = providerFieldColors())
        OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), leadingIcon = { Icon(Icons.Filled.Key, null, tint = ProviderGray) }, modifier = Modifier.fillMaxWidth(), colors = providerFieldColors())
        if (protocol == ProviderProtocol.OPENAI_CHAT_COMPLETIONS) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Llamada a herramientas MCP", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Permite que este modelo solicite herramientas de servidores MCP conectados. Cada ejecución sigue protegida por los permisos de Odín.",
                        color = ProviderGray, fontSize = 11.sp, lineHeight = 15.sp
                    )
                }
                Switch(checked = supportsTools, onCheckedChange = { supportsTools = it })
            }
        }
        message?.let { Text(it, color = Color(0xFFFFB020), fontSize = 12.sp) }
        Button(
            enabled = !saving && name.isNotBlank() && modelId.isNotBlank() && apiKey.isNotBlank(),
            onClick = {
                saving = true
                message = null
                val secret = apiKey.toCharArray()
                val providerName = name.trim()
                val providerId = providerName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9._-]+"), "-").trim('-').take(64).ifBlank { "provider" }
                val selectedProtocol = protocol
                val selectedUrl = baseUrl.trim()
                val selectedModel = modelId.trim()
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val previousCredential = registry.get(providerId)?.credentialRef
                            val credentialRef = vault.put(secret)
                            try {
                                val auth = if (selectedProtocol == ProviderProtocol.OPENAI_CHAT_COMPLETIONS) ProviderAuth.BEARER else ProviderAuth.API_KEY_HEADER
                                registry.save(ApiProvider(
                                    id = providerId,
                                    displayName = providerName,
                                    baseUrl = selectedUrl,
                                    protocol = selectedProtocol,
                                    auth = auth,
                                    credentialRef = credentialRef,
                                    models = listOf(ProviderModel(selectedModel, selectedModel, supportsStreaming = false, supportsTools = selectedProtocol == ProviderProtocol.OPENAI_CHAT_COMPLETIONS && supportsTools))
                                ))
                                if (previousCredential != null && previousCredential != credentialRef) vault.delete(previousCredential)
                            } catch (error: Exception) {
                                vault.delete(credentialRef)
                                throw error
                            }
                        }
                        providers = withContext(Dispatchers.IO) { registry.list() }
                        name = ""; modelId = ""; apiKey = ""; supportsTools = false
                        message = "Proveedor guardado y clave cifrada."
                    } catch (error: Exception) {
                        message = error.message ?: "No se pudo guardar el proveedor."
                    } finally { saving = false }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()
        ) { Text(if (saving) "Guardando…" else "Guardar proveedor", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun providerFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color.White, unfocusedBorderColor = ProviderBorder,
    focusedLabelColor = Color.White, unfocusedLabelColor = ProviderGray,
    focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White
)

private fun protocolLabel(protocol: ProviderProtocol): String = when (protocol) {
    ProviderProtocol.OPENAI_CHAT_COMPLETIONS -> "OpenAI compatible"
    ProviderProtocol.ANTHROPIC_MESSAGES -> "Anthropic Messages"
    ProviderProtocol.GOOGLE_GEMINI -> "Google Gemini"
}
