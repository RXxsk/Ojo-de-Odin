package com.avambella.localai.ui

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.avambella.localai.agent.SkillDescriptor
import com.avambella.localai.agent.SkillRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val SkillSurface = Color(0xFF101010)
private val SkillBorder = Color(0xFF292929)
private val SkillGray = Color(0xFF96969B)

@Composable
fun SkillManager() {
    val context = LocalContext.current
    val repository = remember(context) { SkillRepository(context) }
    val scope = rememberCoroutineScope()
    var skills by remember { mutableStateOf(repository.listSkills()) }
    var message by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            scope.launch {
                try {
                    val imported = withContext(Dispatchers.IO) {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        } ?: "skill-${System.currentTimeMillis()}.md"
                        val id = name.substringBeforeLast('.', name)
                            .lowercase(Locale.ROOT)
                            .replace(Regex("[^a-z0-9_-]+"), "-")
                            .trim('-')
                            .take(64)
                            .ifBlank { "skill-${System.currentTimeMillis()}" }
                        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                if (output.size() + count > 1024 * 1024) {
                                    throw IllegalArgumentException("El archivo de Skill supera el límite permitido.")
                                }
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        } ?: throw IllegalStateException("No se pudo leer el archivo.")
                        val source = String(bytes, Charsets.UTF_8)
                        // Generic filenames such as SKILL.md must not overwrite a
                        // previously imported skill with the same derived identifier.
                        val existingIds = repository.listSkills().mapTo(mutableSetOf()) { it.id }
                        val uniqueId = if (id in existingIds) {
                            "${id.take(48)}-${System.currentTimeMillis().toString(36)}"
                        } else {
                            id
                        }
                        repository.importSkill(uniqueId, source)
                    }
                    skills = withContext(Dispatchers.IO) { repository.listSkills() }
                    message = "Skill «${imported.name}» importada."
                } catch (error: Exception) {
                    message = error.message ?: "No se pudo importar la Skill."
                } finally {
                    importing = false
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Skills", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text(
            "Importa archivos SKILL.md con instrucciones y recursos en Markdown. Las Skills no ejecutan scripts ni código embebido.",
            color = SkillGray, fontSize = 12.sp, lineHeight = 17.sp
        )
        if (skills.isEmpty()) Text("No hay Skills instaladas.", color = SkillGray, fontSize = 13.sp)
        skills.forEach { skill ->
            Surface(color = SkillSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, SkillBorder), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Extension, null, tint = Color(0xFF8B6CFF))
                    Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                        Text(skill.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(skill.description, color = SkillGray, fontSize = 11.sp, maxLines = 3)
                    }
                    Switch(checked = skill.enabled, onCheckedChange = { enabled ->
                        scope.launch {
                            withContext(Dispatchers.IO) { repository.setEnabled(skill.id, enabled) }
                            skills = withContext(Dispatchers.IO) { repository.listSkills() }
                        }
                    })
                    IconButton(onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { repository.delete(skill.id) }
                            skills = withContext(Dispatchers.IO) { repository.listSkills() }
                        }
                    }) { Icon(Icons.Filled.DeleteOutline, "Eliminar Skill", tint = Color(0xFFFF5C5C)) }
                }
            }
        }
        message?.let { Text(it, color = Color(0xFFFFB020), fontSize = 12.sp) }
        Button(
            enabled = !importing,
            onClick = { picker.launch(arrayOf("text/markdown", "text/plain", "application/octet-stream")) },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.FileOpen, null)
            Text(if (importing) "Importando…" else "Importar SKILL.md", modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
    }
}
