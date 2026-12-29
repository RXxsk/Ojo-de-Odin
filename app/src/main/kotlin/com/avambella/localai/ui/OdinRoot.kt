package com.avambella.localai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.avambella.localai.mode.ExecutionMode

@Composable
fun OdinRoot() {
    var mode by remember { mutableStateOf(ExecutionMode.OFFLINE) }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Ojo de Odín", style = MaterialTheme.typography.headlineLarge)
        Text("IA Local Móvil", style = MaterialTheme.typography.titleMedium)
        Text("Modo: " + if (mode == ExecutionMode.OFFLINE) "Offline" else "Online")
        Button(onClick = { mode = if (mode == ExecutionMode.OFFLINE) ExecutionMode.ONLINE else ExecutionMode.OFFLINE }) {
            Text("Cambiar a " + if (mode == ExecutionMode.OFFLINE) "Online" else "Offline")
        }
        Text("La transmisión de datos locales requiere consentimiento explícito.")
    }
}
