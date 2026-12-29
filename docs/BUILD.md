# Construcción

## Requisitos

- JDK 17
- Android SDK Platform 36 y Android NDK
- Rust stable y cargo-ndk
- Gradle 8.13
- Android API 28 o superior (MediaPipe Tasks Audio 1.1.1)
- ABI arm64-v8a

## Android

    gradle --no-daemon :app:assembleDebug

## Rust para Android arm64

    rustup target add aarch64-linux-android
    cargo install cargo-ndk --locked
    cd native
    cargo ndk --target arm64-v8a --platform 26 --output-dir ../app/src/main/jniLibs build --release -p core-ffi
    cd ..
    gradle --no-daemon :app:assembleDebug

La compilación solo se considera verificada tras ejecutar los comandos en un entorno con SDK/NDK y toolchain. El modelo Kokoro (~295 MB) no se incluye en el APK: se descarga voluntariamente desde la pantalla de la app y se almacena en el espacio privado de la aplicación.
