package com.avambella.localai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.avambella.localai.agent.PermissionEffect
import com.avambella.localai.app.agent.McpClientManager
import com.avambella.localai.mcp.McpServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val McpAccent = Color(0xFF8B6CFF)
private val McpMuted = Color(0xFF9999A2)
private val McpPanel = Color(0xFF171719)
private val McpLine = Color(0xFF303034)

@Composable
fun McpServerManager(manager: McpClientManager) {
    val scope = rememberCoroutineScope()
    val servers = remember { mutableStateListOf<McpServerConfig>() }
    val connected = remember { mutableStateListOf<String>() }
    val tools = remember { mutableStateMapOf<String, List<String>>() }
    var name by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun refresh() {
        servers.clear()
        servers.addAll(manager.listServers())
        connected.clear()
        connected.addAll(manager.connectedServers())
        connected.forEach { id -> tools[id] = manager.availableToolIds(id) }
    }

    LaunchedEffect(manager) { refresh() }

    Column(
        Modifier.fillMaxWidth().height(620.dp).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Text("Servidores MCP", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Conecta herramientas externas mediante MCP. Solo HTTPS; HTTP se admite únicamente en localhost.",
            color = McpMuted, fontSize = 12.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(top = 5.dp, bottom = 14.dp)
        )
        OutlinedTextField(
            value = name, onValueChange = { name = it }, label = { Text("Nombre del servidor") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = endpoint, onValueChange = { endpoint = it }, label = { Text("URL del endpoint MCP") },
            placeholder = { Text("https://servidor.example/mcp") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Button(
            enabled = !busy && name.isNotBlank() && endpoint.isNotBlank(),
            onClick = {
                val id = name.lowercase()
                    .replace(Regex("[^a-z0-9._-]+"), "-")
                    .trim('-').take(48)
                    .ifBlank { "mcp-server" } + "-" + System.currentTimeMillis().toString().takeLast(6)
                scope.launch {
                    busy = true
                    status = null
                    try {
                        withContext(Dispatchers.IO) {
                            manager.saveServer(McpServerConfig(id = id, name = name.trim(), endpoint = endpoint.trim()))
                        }
                        name = ""
                        endpoint = ""
                        refresh()
                        status = "Servidor guardado. Conéctalo para descubrir sus herramientas."
                    } catch (error: Exception) {
                        status = error.message ?: "No se pudo guardar el servidor."
                    } finally {
                        busy = false
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
        ) { Text("Guardar servidor", fontWeight = FontWeight.Bold) }

        status?.let {
            Text(it, color = if (it.startsWith("Servidor guardado")) Color(0xFF9BE15D) else Color(0xFFFF8B80),
                fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        }

        Spacer(Modifier.height(18.dp))
        Text("CONFIGURADOS", color = McpMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if (servers.isEmpty()) {
            Text("Todavía no has agregado servidores MCP.", color = McpMuted, fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 14.dp))
        }
        servers.forEach { server ->
            val isConnected = server.id in connected
            Surface(
                color = McpPanel, shape = RoundedCornerShape(15.dp),
                border = BorderStroke(1.dp, McpLine),
                modifier = Modifier.fillMaxWidth().padding(top = 9.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(server.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(server.endpoint, color = McpMuted, fontSize = 10.5.sp, maxLines = 2)
                    Text(if (isConnected) "Conectado · herramientas descubiertas" else "Desconectado",
                        color = if (isConnected) Color(0xFF9BE15D) else McpMuted, fontSize = 11.sp,
                        modifier = Modifier.padding(top = 5.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    status = null
                                    try {
                                        if (isConnected) {
                                            manager.disconnect(server.id)
                                            tools.remove(server.id)
                                            status = "Servidor desconectado."
                                        } else {
                                            val connection = manager.connect(server.id)
                                            tools[server.id] = connection.toolIds
                                            status = "Conectado a \${connection.serverName}: \${connection.toolIds.size} herramientas descubiertas."
                                        }
                                        refresh()
                                    } catch (error: Exception) {
                                        status = error.message ?: "No se pudo completar la conexión MCP."
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isConnected) Color(0xFF34343A) else McpAccent)
                        ) { Text(if (isConnected) "Desconectar" else "Conectar", fontSize = 12.sp) }
                        OutlinedButton(
                            enabled = !busy && !isConnected,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        withContext(Dispatchers.IO) { manager.deleteServer(server.id) }
                                        refresh()
                                        status = "Servidor eliminado."
                                    } catch (error: Exception) {
                                        status = error.message ?: "No se pudo eliminar el servidor."
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        ) { Text("Eliminar", fontSize = 12.sp) }
                    }
                    tools[server.id].orEmpty().forEach { toolId ->
                        Column(Modifier.fillMaxWidth().padding(top = 9.dp)) {
                            Text(toolId.substringAfter('/'), color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            val effect = manager.getToolPermission(toolId)
                            Text("Permiso: \${effect.name}", color = McpMuted, fontSize = 10.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                listOf(PermissionEffect.ALLOW, PermissionEffect.ASK, PermissionEffect.DENY).forEach { choice ->
                                    OutlinedButton(
                                        enabled = isConnected,
                                        onClick = {
                                            try {
                                                manager.setToolPermission(toolId, choice)
                                                status = "Permiso actualizado: \${choice.name}"
                                            } catch (error: Exception) {
                                                status = error.message
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            when (choice) {
                                                PermissionEffect.ALLOW -> "Permitir"
                                                PermissionEffect.ASK -> "Preguntar"
                                                PermissionEffect.DENY -> "Denegar"
                                            },
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            "Seguridad: las herramientas nuevas empiezan denegadas. El permiso se comprueba justo antes de ejecutar cada llamada. La conexión y el descubrimiento no ejecutan herramientas.",
            color = McpMuted, fontSize = 11.sp, lineHeight = 16.sp
        )
        Spacer(Modifier.height(24.dp))
    }
}
