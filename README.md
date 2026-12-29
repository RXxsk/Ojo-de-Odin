# Ojo de Odin — IA Local Móvil

Base Android nativa para un asistente local-first con Kotlin, Jetpack Compose y Rust.

## Modos de funcionamiento
- **Offline:** procesamiento y modelos locales; los servicios remotos quedan bloqueados.
- **Online:** habilita proveedores y herramientas remotas cuando existe conectividad.
- Estar Online no autoriza a enviar conversaciones, archivos ni memoria local. Cada transmisión requiere consentimiento explícito.

La política común está en `core-mode`. Consulta [docs/MODES.md](docs/MODES.md).
