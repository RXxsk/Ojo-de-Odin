# Arquitectura actual de Ojo de Odín

## Capas

La aplicación separa la interfaz Compose, servicios Android, el núcleo de agentes Kotlin/Rust y las bibliotecas nativas. La UI no debe acoplarse directamente a almacenamiento, red ni motores de inferencia.

- **Compose / app:** interfaz, ciclo de vida Android, selector de modelos, conversaciones, permisos, archivos y monitor.
- **core-agent:** contratos de proveedor, vault de credenciales, clientes API, registro de proveedores, parser/gestión de Skills y dispatcher de herramientas.
- **core-mcp:** contratos MCP, cliente JSON-RPC, transporte HTTP/SSE, validación de esquemas y registro de herramientas.
- **core-bridge / JNI:** interfaz Kotlin con llama.cpp.
- **Rust:** núcleo portable y FFI; el workspace nativo no sustituye los servicios Android.
- **C/C++:** llama.cpp y JNI de inferencia local.

## Inferencia y proveedores

El motor local carga modelos GGUF desde almacenamiento privado y genera texto mediante llama.cpp. El router remoto adapta OpenAI-compatible, Anthropic y Gemini. Actualmente las respuestas remotas son no-streaming. El tool calling está integrado en el ciclo remoto OpenAI-compatible; no se debe anunciar como disponible para todos los protocolos ni para inferencia local.

## Datos y seguridad

Las conversaciones se almacenan en SQLite privado. Las credenciales API se cifran con AES-GCM y Android Keystore. Las herramientas se ejecutan mediante un registro cerrado y políticas ALLOW/ASK/DENY, con denegación por defecto. MCP valida endpoint, esquema y argumentos antes de invocar una herramienta. Las Skills importadas son instrucciones Markdown, nunca código ejecutable.

El modo Offline no debe transmitir datos. El modo Online permite solicitudes remotas configuradas por el usuario, pero no concede por sí solo permiso para sincronizar archivos o datos privados.

## Límites del dispositivo

El objetivo de referencia es POCO C65 con 8 GB RAM. Se mantiene una configuración CPU conservadora, un modelo local activo y un presupuesto de contexto limitado. El rendimiento, temperatura, estabilidad de sesiones largas y compatibilidad GPU de voz requieren validación en hardware físico.

## Estado y criterios de finalización

La presencia de una clase o pantalla no demuestra que un flujo completo esté terminado. Cada función debe superar:
1. Pruebas unitarias de validación y lógica.
2. Compilación e integración CI.
3. Prueba funcional en Android real.
4. Verificación de errores, cancelación, permisos y estados de recuperación.
5. Revisión visual contra los archivos de diseño y SVG originales.

La versión estable requiere además una build release firmada, pruebas de regresión completas, política de privacidad/licencias y documentación de instalación.
