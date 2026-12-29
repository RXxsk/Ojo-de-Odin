# Construcción

## Requisitos

- JDK 17
- Android SDK Platform 36 y Android NDK
- Rust stable y `cargo-ndk`
- Gradle 8.13 (o wrapper generado localmente)

## Android

```bash
gradle wrapper --gradle-version 8.13 --distribution-type bin
./gradlew :app:assembleDebug
```

## Rust para Android arm64

```bash
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked
cargo ndk --target arm64-v8a --platform 26 --output-dir app/src/main/jniLibs build --manifest-path native/Cargo.toml --release -p core-ffi
```

La compilación solo se considera verificada tras ejecutar los comandos en un entorno con SDK/NDK y toolchain. No se incluyen APK ni bibliotecas `.so` precompiladas.
