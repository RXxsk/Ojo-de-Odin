# Runtime llama.cpp para Android

## Versión y plataforma

La integración utiliza llama.cpp fijado a un commit upstream inmutable:

- Tag upstream de referencia: `b13792`.
- Commit: `4ce0974e706b419540b3b3e94d08210963761654`.
- API: C API pública de `include/llama.h`.
- ABI Android: `arm64-v8a`.
- Backend inicial: CPU; KleidiAI habilitado para kernels compatibles.
- GPU: deshabilitada explícitamente. No se presupone compatibilidad OpenCL/Vulkan de Mali-G52 MC2.
- NDK: `28.2.13676358`; CMake: `3.22.1`.

## Flujo de modelo implementado

1. El usuario selecciona un archivo mediante Android Storage Access Framework.
2. `LocalModelRepository` copia el archivo al almacenamiento privado de la aplicación.
3. Se valida la extensión `.gguf`, la cabecera mágica `GGUF` y el tamaño máximo de importación de 2 GB.
4. El puente JNI carga el modelo y crea un contexto conservador de 1.024 tokens.
5. La interfaz solo marca el modelo como disponible cuando la carga nativa devuelve éxito.
6. Al iniciar la aplicación se busca el modelo guardado más reciente y se intenta cargar de nuevo.

Los archivos importados quedan en `filesDir/models`; no se depende de una ruta temporal del selector ni de permisos de almacenamiento persistentes.

## Capacidades del puente nativo

- Carga de `libodin_llama.so` y consulta de versión real.
- Carga/liberación de un único modelo GGUF.
- Inicialización del backend una vez por proceso.
- Contexto limitado a 512..2.048 tokens; la app solicita 1.024.
- Batch inicial de 128 y configuración conservadora de hilos (máximo 6).
- Tokenización del prompt con el vocabulario del modelo.
- Aplicación del chat template incluido en el GGUF cuando está disponible.
- Procesamiento del prompt por lotes usando `llama_batch_ext` y `llama_process`.
- Generación incremental con sampler greedy, hasta 256 tokens por llamada.
- Callback Kotlin por fragmento de texto generado.
- Conversión UTF-8/UTF-16 segura para caracteres acentuados, emoji y fragmentos que dividen un carácter entre tokens.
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

## Límites actuales

- El chat genera una respuesta a partir del mensaje actual; todavía no serializa el historial completo de conversación como múltiples roles.
- El sampler es greedy; no hay controles de temperatura, top-p, top-k o repetición.
- Los adjuntos, imágenes, audio y documentos aún no se procesan mediante el LLM. La interfaz informa que no están soportados en este flujo.
- Todavía no hay persistencia de chats.
- Solo se mantiene una sesión/modelo cargado a la vez.
- La importación limita el archivo a 2 GB como protección inicial; no sustituye la medición de memoria real del dispositivo.
- No se han validado en un POCO C65 los tiempos, temperatura, memoria pico ni estabilidad prolongada.

Carga y generación son bloqueantes: deben ejecutarse fuera del hilo principal, por ejemplo en `Dispatchers.IO`. La UI recibe los fragmentos en el hilo principal. No se debe descargar/cambiar el modelo durante una generación; la cancelación se solicita antes de cambiarlo.

**No declarar la inferencia validada solo porque la biblioteca compile.** Falta:
1. Compilación CI del último commit y empaquetado de ambas bibliotecas JNI.
2. Prueba con un GGUF real compatible.
3. Prueba de chat template para cada familia de modelo admitida.
4. Medición de memoria, temperatura y velocidad en POCO C65 de 8 GB.
5. Validación de cancelación, recuperación tras error y ciclos repetidos de carga/descarga.

## Configuración de compilación

Gradle utiliza CMake 3.22.1 y el workflow instala NDK 28.2.13676358. Opciones relevantes:

- `GGML_NATIVE=OFF`
- `GGML_OPENMP=OFF`
- `GGML_LLAMAFILE=OFF`
- `LLAMA_OPENSSL=OFF`
- `GGML_CPU_KLEIDIAI=ON`

No se fuerza `-march` global para conservar compatibilidad con la CPU objetivo.

Referencia upstream: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
