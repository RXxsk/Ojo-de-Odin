# Ojo de Odín — IA Local Móvil

Aplicación Android nativa en Kotlin + Jetpack Compose, con núcleo Rust/JNI y dos modos explícitos: **Offline** y **Online**.

## Estado del proyecto

La compilación Android de la base anterior está verificada en GitHub Actions. Esta versión incorpora la nueva interfaz conversacional y el subsistema de voz Dora, pero todavía no constituye un asistente LLM completo: el motor de inferencia, la gestión real de modelos de lenguaje, el historial persistente y la entrada de audio siguen pendientes.

La interfaz no presenta respuestas ni descargas simuladas como si fueran funciones reales. Los mensajes se reciben en la capa de UI, pero no se ejecutan hasta conectar un motor de lenguaje.

## Interfaz

- Diseño oscuro AMOLED basado en la pantalla entregada.
- Conversación, selector de modelos, historial visual, adjuntos y controles de audio.
- La pantalla muestra explícitamente que el motor LLM todavía no está conectado.
- Offline/Online conserva el selector de modo. Los servicios Online aún no están conectados y no se transmiten datos.

## Voz Dora

- Voz: ef_dora del modelo Kokoro-82M.
- Motor: MediaPipe Tasks Audio 1.1.1 / LiteRT-LM.
- Síntesis local en streaming, reproducción PCM y control de detención.
- El paquete de voz se descarga solo cuando el usuario pulsa Descargar Dora; el modelo no se incluye dentro del APK.
- La variante GPU está fijada a una revisión y se valida mediante SHA-256.
- Requiere Android API 28 o superior y ABI arm64-v8a.
- La voz es una función local independiente del motor LLM: leerá respuestas cuando el motor esté conectado y entregue texto.

## Compilación

GitHub Actions compila la biblioteca Rust arm64-v8a, integra JNI y genera un APK Debug. Consulta docs/CI.md y docs/BUILD.md.

## Arquitectura

Módulos Android: app, core-design, core-mode, core-security, core-bridge y core-mcp. Núcleo nativo: workspace Rust native.

Consulta docs/ARCHITECTURE.md, docs/MODES.md y docs/BUILD.md.

## Licencias

La distribución de la voz debe conservar las atribuciones y condiciones de Kokoro-82M, LiteRT-LM y MediaPipe incluidas por sus respectivos proyectos.
