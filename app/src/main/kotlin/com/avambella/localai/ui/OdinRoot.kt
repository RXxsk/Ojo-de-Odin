package com.avambella.localai.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Root visual de Ojo de Odín.
 *
 * Los controles globales de modo y descarga de voz se mantienen fuera de
 * esta pantalla hasta integrar el diseño HTML proporcionado en /design.
 * Así la interfaz no muestra una cabecera provisional que no pertenece
 * al diseño final.
 */
@Composable
fun OdinRoot() {
    PantallaIaLocal(
        modifier = Modifier,
        onEnviarMensaje = { _, _, _ ->
            // El motor LLM se conectará cuando se integre el runtime local.
        },
        onLeerRespuesta = { _ ->
            // La acción de voz se conectará desde el diseño definitivo.
        }
    )
}
