# Voz Dora (Kokoro-82M)

## Integración

- Voz configurada: ef_dora.
- Runtime Android: MediaPipe Tasks Audio 1.1.1.
- Modelo: LiteRT-LM Kokoro-82M, variante GPU.
- Paquete de modelo: aproximadamente 295 MB, descargado bajo demanda en filesDir/modelos.
- Verificación: SHA-256 para la variante GPU fijada a un commit de Hugging Face.
- Audio: PCM mono float32 a 24 kHz, reproducido mediante AudioTrack.

## Uso en la aplicación

La pantalla principal expone el control Descargar Dora / Activar Dora. El usuario inicia expresamente la descarga. Una vez descargado, la app inicializa el motor local; el botón de lectura de cada mensaje de IA llama a VozDoraKokoro.hablar.

La voz no genera respuestas ni sustituye al LLM: solo sintetiza el texto que recibe. El motor LLM aún debe conectarse para que las respuestas puedan leerse automáticamente o a petición.

## Compatibilidad y privacidad

- Android API 28 o superior.
- ABI arm64-v8a.
- La descarga inicial requiere Internet; después el modelo funciona desde el almacenamiento privado local.
- No se transmite texto a un servicio remoto para sintetizar la voz.
- La variante GPU puede no funcionar en todos los dispositivos; se debe validar en hardware real antes de habilitar un fallback CPU.

## Licencias

Conservar los avisos y atribuciones correspondientes a Kokoro-82M, MediaPipe y LiteRT-LM en la distribución de la aplicación.
