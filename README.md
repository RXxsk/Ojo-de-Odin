# Ojo de Odín — IA Local Móvil

Aplicación Android nativa construida con Kotlin, Jetpack Compose, Rust/JNI y llama.cpp. Su objetivo es ofrecer inferencia local y conexiones API remotas con controles explícitos de privacidad y permisos.

## Estado actual

La rama `main` contiene una implementación funcional en varias capas, pero **todavía no debe considerarse una versión estable terminada**. La compilación CI verifica la integración técnica; no sustituye las pruebas en un teléfono real ni las pruebas con credenciales y servidores externos.

### Funciones implementadas en el repositorio

- Interfaz Android nativa en Compose y módulos separados.
- Motor local llama.cpp/JNI para modelos GGUF, con importación, descarga del catálogo, carga y generación.
- Perfil de recursos orientado al POCO C65 (8 GB RAM); configuración conservadora de contexto y ejecución CPU.
- Conversaciones locales persistentes en SQLite, con creación, selección, renombrado y eliminación.
- Proveedores API con credenciales protegidas mediante Android Keystore y AES-GCM.
- Adaptadores para protocolos OpenAI-compatible, Anthropic y Gemini. Las respuestas remotas no tienen streaming todavía.
- Skills importables desde `SKILL.md`, con instrucciones Markdown; no ejecutan código.
- Parser y comandos slash implementados para ayuda, modelos, estado, skills y gestión básica de conversación.
- Herramientas MCP remotas con transporte HTTP/SSE, validación de esquemas y permisos ALLOW/ASK/DENY. La integración de tool calling está limitada a proveedores OpenAI-compatible configurados para ello.
- Monitor de recursos del dispositivo.
- Voz Dora local (Kokoro) integrada como síntesis de texto a voz, con descarga bajo demanda.

### Limitaciones conocidas

- El tool calling no está adaptado todavía a Anthropic/Gemini ni al modelo local llama.cpp.
- Streaming remoto de texto no implementado; las respuestas API llegan como respuesta completa.
- Adjuntos de conversación visibles en la UI, pero el procesamiento de archivos/imágenes no está integrado.
- Falta una batería completa de pruebas de integración en dispositivo, rendimiento, consumo, red, recuperación de descargas y compatibilidad de modelos.
- La variante de voz y la inferencia local deben validarse en hardware real; CI no acredita rendimiento térmico ni estabilidad prolongada.
- No hay todavía una publicación firmada de producción ni distribución en Google Play.

## Diseño e identidad visual

La referencia visual se conserva en `design/Home.html` y `design/DESIGN_SYSTEM.md`. Los recursos originales se conservan en `icon/ojo-de-odin-icono.svg` y `icon/ojo-de-odin-logo-animado.svg`. Cualquier ajuste visual debe respetar estos originales y comprobarse en distintos tamaños de pantalla; no se deben sustituir por reinterpretaciones.

## Compilación y verificación

Consulta `docs/BUILD.md` y `docs/CI.md`. Android CI compila la biblioteca Rust/JNI y el APK Debug para `arm64-v8a`, además de ejecutar las pruebas incluidas en el workflow. Un APK Debug de CI no equivale a una versión release firmada.

## Dispositivo de referencia

POCO C65, 8 GB RAM y 256 GB de almacenamiento. El perfil objetivo prioriza CPU, un modelo local activo, contexto moderado y concurrencia limitada. La compatibilidad y el rendimiento finales deben confirmarse con el dispositivo físico.

## Privacidad y seguridad

- El modo Offline no debe enviar prompts a proveedores remotos.
- Las credenciales API se almacenan cifradas y no deben aparecer en logs.
- Las herramientas MCP se ejecutan a través de un dispatcher con permisos y límites.
- Skills son documentos de instrucciones; no se ejecutan scripts importados.
- Las llamadas remotas requieren configuración y conectividad; revisar siempre el consentimiento de transmisión de datos.

## Licencias

Conservar las atribuciones y condiciones de llama.cpp, modelos GGUF, Kokoro, LiteRT-LM, MediaPipe y dependencias de terceros en las distribuciones correspondientes.
