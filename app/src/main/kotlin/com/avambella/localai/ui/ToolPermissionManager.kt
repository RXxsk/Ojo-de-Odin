package com.avambella.localai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.avambella.localai.agent.PermissionEffect
import com.avambella.localai.agent.ToolPermissionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ToolPermissionSurface = Color(0xFF101010)
private val ToolPermissionBorder = Color(0xFF292929)
private val ToolPermissionGray = Color(0xFF96969B)

@Composable
fun ToolPermissionManager() {
    val context = LocalContext.current
    val store = remember(context) { ToolPermissionStore(context) }
    val scope = rememberCoroutineScope()
    var permissions by remember { mutableStateOf(store.snapshot()) }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Permisos de herramientas", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text(
            "Control de seguridad para futuras herramientas del agente. Las herramientas sin una decisión explícita permanecen bloqueadas. «Preguntar» nunca autoriza una acción por sí solo.",
            color = ToolPermissionGray, fontSize = 12.sp, lineHeight = 17.sp
        )
        Surface(
            color = ToolPermissionSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ToolPermissionBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Security, null, tint = Color(0xFF8B6CFF))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text("Denegar por defecto", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Una herramienta nueva no recibe acceso automáticamente.", color = ToolPermissionGray, fontSize = 11.sp)
                }
            }
        }
        if (permissions.isEmpty()) {
            Text(
                "No hay permisos concedidos ni herramientas registradas para administrar. Cuando se incorporen herramientas ejecutables, sus permisos aparecerán aquí.",
                color = ToolPermissionGray, fontSize = 12.sp, lineHeight = 17.sp
            )
        } else {
            Text("Decisiones guardadas", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            permissions.toSortedMap().forEach { (toolId, effect) ->
                Surface(
                    color = ToolPermissionSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ToolPermissionBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(toolId, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(if (effect == PermissionEffect.ALLOW) "Permitido" else "Requiere aprobación", color = ToolPermissionGray, fontSize = 11.sp)
                        }
                        IconButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { store.remove(toolId) }
                                permissions = withContext(Dispatchers.IO) { store.snapshot() }
                            }
                        }) {
                            Icon(Icons.Filled.DeleteOutline, "Revocar permiso", tint = Color(0xFFFF5C5C))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
