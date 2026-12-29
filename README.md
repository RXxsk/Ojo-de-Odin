# Ojo de Odín — IA Local Móvil

Base Android nativa en Kotlin + Jetpack Compose con núcleo Rust y dos modos explícitos: **Offline** y **Online**.

## Estado

Base de arquitectura de Fase 0; no es todavía un asistente completo ni incluye modelos LLM. La compilación debe verificarse en un entorno con Android SDK/NDK, JDK y Rust.

## Modos

- **Offline:** funciones locales sin servicios de red.
- **Online:** permite servicios remotos con conectividad. Enviar datos locales exige consentimiento explícito independiente.
- Si Online está seleccionado sin Internet, el modo efectivo pasa a Offline.

## Módulos

`app`, `core-design`, `core-mode`, `core-security`, `core-bridge`, `core-mcp` y el workspace Rust `native`.

Consulta [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/MODES.md](docs/MODES.md) y [docs/BUILD.md](docs/BUILD.md).