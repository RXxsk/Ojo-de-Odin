package com.avambella.localai.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * Navegación nativa entre las dos pantallas del diseño.
 * Toda la interfaz se dibuja con Jetpack Compose; no se usa WebView.
 */
@Composable
fun OdinRoot() {
    val screen = remember { mutableStateOf("chat") }

    BackHandler(enabled = screen.value == "settings") {
        screen.value = "chat"
    }

    when (screen.value) {
        "settings" -> AjustesIaLocal(
            onOpenChat = { screen.value = "chat" }
        )
        else -> PantallaIaLocal(
            onOpenSettings = { screen.value = "settings" }
        )
    }
}
