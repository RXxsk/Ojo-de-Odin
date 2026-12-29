# Arquitectura extensible de agentes, proveedores y skills

## Objetivo

Ampliar Ojo de Odín con capacidades inspiradas en OpenCode sin convertir Android en un terminal de escritorio ni ejecutar código arbitrario. La hoja inferior abierta desde el selector de modelos evolucionará a un **Centro de inteligencia** con secciones de Modelos, Proveedores API, Skills, Herramientas, Comandos y MCP.

La interfaz seguirá siendo Compose nativo y respetará `design/Home.html` y los SVG originales. Ninguna opción se mostrará como operativa hasta que su flujo esté implementado y probado.

## Principios

1. **Offline-first:** los modelos GGUF y las funciones locales siguen disponibles sin red. Las llamadas remotas requieren modo Online, conectividad y consentimiento para transmitir el prompt.
2. **Credenciales protegidas:** las API keys se cifran con AES-GCM usando una clave no exportable del Android Keystore. Nunca se guardan en texto plano, logs, preferencias sin cifrar ni prompts.
3. **Permisos explícitos:** cada herramienta tiene política `ALLOW`, `ASK` o `DENY`. Acceso a archivos, red, ubicación, cámara, micrófono y acciones que modifiquen datos requieren permisos propios.
4. **Capacidades reales:** los comandos, skills y herramientas son contratos ejecutables y comprobables, no respuestas simuladas.
5. **Modularidad:** UI, proveedor de inferencia, runtime de agentes y herramientas no se llaman entre sí directamente; se comunican mediante interfaces.
6. **Degradación segura:** fallos de red/proveedor no deben dejar la app en estado falso de modelo activo ni enviar datos de forma silenciosa.

## Arquitectura propuesta

```text
Compose UI (Kotlin)
  └── Centro de inteligencia / selector /
      └── AgentFacade (Kotlin; ciclo de vida Android)
          ├── ProviderRegistry
          │   ├── Local: llama.cpp (JNI / C++)
          │   ├── OpenAI-compatible
          │   ├── Anthropic Messages
          │   ├── Google Gemini
          │   └── adaptadores futuros
          ├── CredentialVault (Android Keystore + AES-GCM)
          ├── AgentRuntime (Rust, JNI)
          │   ├── command dispatcher
          │   ├── skill resolver
          │   ├── context / token budget
          │   ├── permission policy
          │   └── tool orchestration
          ├── ToolRegistry
          └── McpClient (remote Streamable HTTP / SSE)
```

### Responsabilidades por lenguaje

| Tecnología | Responsabilidad |
|---|---|
| Kotlin | UI Compose, ciclo de vida Android, permisos, SAF, notificaciones, almacenamiento y conectividad. |
| Rust | Parser y dispatcher de comandos, políticas, orquestación, validación de manifiestos, límites de recursos y lógica portable del agente. |
| C/C++ | Mantener únicamente la integración nativa de llama.cpp y su ABI JNI; no duplicar el runtime de agentes en C++. |
| Python | Herramientas de desarrollo: benchmarks, evaluación de prompts, pruebas de regresión y conversión/validación de modelos. No se incluirá en el APK. |
| TypeScript/JavaScript | Opcional para herramientas externas o servidores MCP remotos; no se propone incrustar Node.js en el teléfono. |
| WebAssembly | Posible sandbox futuro para extensiones de terceros; no habilitar ejecución de scripts descargados en la primera versión. |

Rust no elimina todos los fallos: reduce clases de errores de memoria, pero siguen siendo necesarios límites, manejo de errores, pruebas, validación de entradas y controles de permisos.

## Proveedores y modelos API

La primera versión debe soportar:
- Proveedores OpenAI-compatible mediante `/chat/completions` y streaming SSE.
- Anthropic-compatible mediante `/messages`.
- Google Gemini mediante su API nativa.
- Endpoint personalizado: base URL HTTPS, protocolo, método de autenticación, cabeceras permitidas y catálogo manual de modelos.

Cada proveedor tendrá ID estable, nombre, endpoint, protocolo, modelo(s), capacidades, límite de contexto, estado y referencia a una credencial cifrada. El usuario podrá añadir, editar, probar, habilitar/deshabilitar y eliminar conexiones, así como descubrir modelos cuando el endpoint soporte `/models`.

La API key se redacta en UI y se entrega directamente al vault. Nunca debe volver a mostrarse completa. Las URLs personalizadas requieren HTTPS por defecto; excepciones para loopback/LAN serán explícitas y advertidas. No se aceptan redirecciones que filtren credenciales a otro host.

La selección del modelo debe distinguir entre proveedor remoto y GGUF local. El cambio de proveedor no debe alterar ni borrar los archivos GGUF.

## Skills

Compatibilidad inicial con la estructura Agent Skills:
- `skills/<id>/SKILL.md`
- Frontmatter YAML con `name` y `description`.
- Cuerpo Markdown con instrucciones.
- Recursos de referencia de solo lectura dentro de la carpeta de la skill.

La app descubrirá skills integradas y las importadas por el usuario. El modelo recibirá primero solo ID/nombre/descripción; el cuerpo se carga bajo demanda cuando una skill se invoca. Se validarán tamaño, ID, metadatos y rutas. En la primera versión las skills son **instrucciones y recursos**, no código ejecutable. Scripts incluidos en una skill no se ejecutarán.

## Comandos slash

El campo de entrada tendrá autocompletado al escribir `/`, descripción, argumentos y confirmación cuando corresponda. Comandos iniciales previstos:

| Comando | Acción |
|---|---|
| `/help` | Mostrar comandos disponibles. |
| `/models` | Abrir selector y biblioteca de modelos. |
| `/connect` | Añadir o gestionar proveedores API. |
| `/skills` | Listar, importar y activar skills. |
| `/tools` | Ver herramientas y sus permisos. |
| `/agents` | Seleccionar perfil/agente de trabajo. |
| `/clear` | Limpiar el contexto de la conversación actual con confirmación si hay trabajo activo. |
| `/new` | Crear conversación nueva. |
| `/status` | Mostrar modelo, proveedor, modo, conexión y herramientas disponibles. |
| `/compact` | Resumir contexto antes de continuar, cuando el motor lo soporte. |
| `/offline` y `/online` | Cambiar modo; Online requiere consentimiento de transmisión. |

Los comandos que todavía no tengan implementación no aparecerán en el autocompletado.

## Herramientas y MCP

- Las herramientas nativas se registran con esquema de entrada/salida, descripción, capacidades requeridas y política.
- Cada ejecución tiene timeout, cancelación, límite de salida y registro de auditoría sin secretos.
- Herramientas de lectura pueden tener permiso separado de herramientas que escriben o borran.
- MCP remoto se integrará primero mediante transporte HTTPS compatible (Streamable HTTP y, cuando proceda, SSE).
- No se ejecutarán servidores MCP locales arbitrarios, comandos shell ni paquetes npm en Android.
- Antes de cada acción sensible se mostrará qué herramienta actuará y qué datos enviará o modificará.

## Plan de implementación

### Fase 1 — Fundamentos
- Crear `:core-agent` y contratos de proveedor, agente, skill, comando, herramienta y permisos.
- Implementar vault de credenciales respaldado por Android Keystore.
- Añadir persistencia versionada y migrable de configuración.
- Mantener el motor GGUF existente sin regresiones.

### Fase 2 — Proveedores API
- Implementar OpenAI-compatible con streaming y cancelación.
- Añadir Anthropic y Gemini como adaptadores separados.
- Probar conexión, listar modelos y seleccionar proveedor/modelo.
- Añadir controles de modo Online y consentimiento por conversación.

### Fase 3 — Skills y comandos
- Parser seguro de `SKILL.md` y descubrimiento local/importación SAF.
- Dispatcher de slash commands y autocompletado en Compose.
- Comandos reales, historial de ejecución y manejo de errores.

### Fase 4 — Herramientas y agentes
- Registro tipado de herramientas, políticas allow/ask/deny y perfiles de agente.
- Ejecución por pasos con cancelación, timeouts y límites.
- Contexto, presupuesto de tokens y compactación.

### Fase 5 — MCP y extensiones
- Cliente MCP remoto, negociación de capacidades y permisos por servidor.
- Sandbox WASM solo si el coste, memoria y seguridad son aceptables en el POCO C65.
- Evaluación de rendimiento, consumo y batería antes de activar extensiones.

## Restricciones del POCO C65 (8 GB)

El teléfono es el objetivo de referencia. Se debe mantener un único modelo local activo inicialmente, limitar contexto y concurrencia, ejecutar red y parsing fuera del hilo principal y evitar mantener varios modelos pesados en RAM. Los proveedores remotos pueden descargar la inferencia a la nube, pero el consumo de red y la privacidad deben ser visibles.

## Criterios de aceptación

- API keys cifradas y ausentes de logs/crashes.
- Probar proveedor muestra resultado real, latencia y error útil.
- Streaming remoto se puede cancelar sin bloquear la UI.
- El modo Offline no hace solicitudes remotas.
- Cada slash command visible tiene comportamiento comprobable.
- Skills malformadas, duplicadas o con rutas traversal se rechazan.
- Herramientas sensibles solicitan permiso y respetan DENY.
- La biblioteca de modelos locales y los modelos API coexisten sin confundirse.
- CI compila cada módulo y hay pruebas unitarias de parser, políticas y validación.
- Prueba de uso en POCO C65 antes de habilitar funciones costosas.

## Referencia funcional

La referencia de producto es OpenCode: proveedores/modelos, skills basadas en `SKILL.md`, comandos reutilizables, agentes y MCP. Ojo de Odín adoptará los conceptos y formatos interoperables cuando sea posible, pero no copiará ejecución de shell de escritorio a Android.
