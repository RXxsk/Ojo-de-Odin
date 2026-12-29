# Runtime llama.cpp para Android

## Estado de integración

La integración nativa utiliza llama.cpp fijado a un commit inmutable:

- Tag upstream de referencia: `b13792`.
- Commit: `4ce0974e706b419540b3b3e94d08210963761654`.
- API: C API pública de `include/llama.h`.
- ABI Android: `arm64-v8a`.
- Backend inicial: CPU; KleidiAI habilitado para kernels compatibles.
- GPU: deshabilitada explícitamente. No se presupone compatibilidad OpenCL/Vulkan de Mali-G52 MC2.

## Capacidades implementadas en el puente

- Carga de `libodin_llama.so` y consulta de la versión real del runtime.
- Carga y liberación de un único modelo GGUF.
- Inicialización del backend una vez por proceso.
- Contexto limitado a 512..2.048 tokens.
- Batch inicial de 128 y configuración conservadora de hilos (máximo 6).
- Tokenización del prompt con el vocabulario del modelo.
- Procesamiento del prompt por lotes usando `llama_batch_ext` y `llama_process`.
- Generación incremental con sampler greedy.
- Callback Kotlin por pieza de texto generada.
- Cancelación atómica sin esperar al mutex de la generación.
- Limpieza del contexto antes de liberar el modelo; operaciones de inferencia/carga/descarga serializadas.

API Kotlin en `NativeLlama`:

- `loadIfAvailable()`
- `runtimeVersion()`
- `loadModel(modelPath, contextSize)`
- `generate(prompt, maxTokens, onToken)`
- `cancelGeneration()`
- `isModelLoaded()`
- `unloadModel()`

## Límites importantes

La generación usa greedy sampling, no parámetros ajustables de temperatura/top-p ni un sampler configurable. El llamador debe aplicar la plantilla de conversación correcta para la arquitectura/modelo; el puente recibe un prompt de texto ya preparado. Todavía no existe persistencia de conversación, gestión/descarga de modelos, recuperación de errores de memoria ni integración con el ViewModel/Compose.

Las piezas de texto se entregan a Kotlin mediante callback en el mismo hilo de trabajo que llama a `generate`. Tanto carga como generación son bloqueantes: deben ejecutarse fuera del hilo principal, por ejemplo en `Dispatchers.IO`. No se debe descargar/cambiar el modelo durante una generación; la API serializa esas operaciones y la cancelación debe solicitarse primero.

**No declarar la inferencia validada solo porque la biblioteca compile.** Aún falta:
1. Compilación CI del commit que incorpora generación.
2. Prueba nativa/instrumentada con un GGUF compatible.
3. Medición de memoria, temperatura y velocidad en POCO C65 de 8 GB.
4. Validación de texto UTF-8/tokenización en distintos modelos y de cancelación.
5. Conexión con ViewModel y UI sin alterar el diseño de `design/Home.html` ni los SVG originales.

## Configuración de compilación

Gradle utiliza CMake 3.22.1 y el workflow instala NDK 28.2.13676358. Opciones relevantes:

- `GGML_NATIVE=OFF`
- `GGML_OPENMP=OFF`
- `GGML_LLAMAFILE=OFF`
- `LLAMA_OPENSSL=OFF`
- `GGML_CPU_KLEIDIAI=ON`

No se fuerza `-march` global para conservar compatibilidad con la CPU objetivo.

Referencia upstream: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
