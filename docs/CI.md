# Automatización CI de GitHub Actions

El repositorio incluye dos workflows:

- **Android CI** (`.github/workflows/android-ci.yml`): se ejecuta al hacer push a `main`, en pull requests hacia `main` y manualmente. Instala JDK 17, Android SDK Platform 36, NDK 28.2, Rust estable y Gradle 8.13; compila la biblioteca JNI Rust para `arm64-v8a`, ensambla el APK Debug y publica ambos artefactos durante 14 días.
- **Rust CI** (`.github/workflows/rust-ci.yml`): valida formato, compilación, pruebas y Clippy para el workspace nativo. Se activa cuando cambian archivos de `native/**`, el propio workflow o manualmente.

## Ejecución manual

En GitHub abre **Actions**, selecciona el workflow deseado y pulsa **Run workflow**.

## Artefactos

En una ejecución exitosa de Android CI estarán disponibles:

- `ojo-de-odin-debug-apk`: APK de depuración instalable.
- `ojo-de-odin-rust-arm64`: biblioteca JNI `libcore_ffi.so`.

## Seguridad y alcance

Los workflows usan permisos mínimos de solo lectura para el repositorio y no requieren secretos. No publican en Google Play ni firman builds de producción. El APK Debug es un artefacto de CI, no un lanzamiento de producción.

El job Android compila actualmente la ABI `arm64-v8a`. Añadir otras ABI requiere incorporar sus targets Rust y configurar los linkers NDK correspondientes.
