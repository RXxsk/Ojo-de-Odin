# Runtime llama.cpp para Android

## Estado

La integración nativa inicial usa llama.cpp en un commit inmutable:

- Tag upstream: `b13792`.
- Commit: `4ce0974e706b419540b3b3e94d08210963761654`.
- API nativa: C API pública de `include/llama.h`.
- ABI empaquetada: `arm64-v8a`.
- Plataforma mínima nativa: Android 28.
- Backend inicial: CPU, con KleidiAI habilitado para kernels compatibles.
- GPU: deshabilitada explícitamente; no se presupone compatibilidad OpenCL/Vulkan de Mali-G52 MC2.

## Qué queda habilitado en esta etapa

- Descarga del código fuente fijado por SHA.
- Compilación CMake/NDK de la biblioteca llama.cpp.
- Biblioteca JNI propia `libodin_llama.so`.
- Consulta JNI de la versión real de llama.cpp.

La carga de la biblioteca **no** significa que un modelo GGUF esté cargado. Aún no se expone inferencia, generación de tokens, streaming, cancelación ni gestión de modelos en la interfaz. No se debe mostrar un modelo como disponible hasta implementar y probar esas operaciones.

## Configuración de compilación

Gradle usa CMake 3.22.1 y NDK 28.2.13676358. Las opciones siguen la guía oficial Android de llama.cpp:

- `GGML_NATIVE=OFF`
- `GGML_OPENMP=OFF`
- `GGML_LLAMAFILE=OFF`
- `LLAMA_OPENSSL=OFF`
- `GGML_CPU_KLEIDIAI=ON`

No se fuerza `-march` global: el binario debe conservar compatibilidad con la CPU del dispositivo.

## Siguientes hitos

1. Verificar que GitHub Actions compile y empaquete `libodin_llama.so`.
2. Añadir carga/liberación de GGUF con límites de contexto y memoria.
3. Añadir generación incremental, callback de tokens y cancelación segura.
4. Crear pruebas nativas con modelo diminuto de test y pruebas instrumentadas en el POCO C65.
5. Conectar ViewModel/Compose sin modificar el diseño HTML ni los SVG originales.

Referencia upstream: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md


## Estado de carga GGUF (siguiente incremento)

El puente JNI ahora implementa una sesión de un solo modelo:

- Carga GGUF desde una ruta legible por la aplicación.
- Inicializa el backend una sola vez por proceso.
- Crea un contexto CPU con ventana solicitada limitada entre 512 y 2.048 tokens.
- Limita el tamaño de batch inicial a 128.
- Ajusta los hilos de forma conservadora a partir del hardware disponible (máximo 6).
- Libera el contexto antes de liberar el modelo y serializa carga/descarga/consulta con mutex.

API Kotlin: `NativeLlama.loadModel(path, contextSize)`, `isModelLoaded()` y `unloadModel()`.

**Importante:** `loadModel` es bloqueante y debe ejecutarse en un dispatcher de trabajo, nunca en el hilo principal. Esta etapa todavía no genera tokens, no ofrece streaming ni cancelación. La interfaz no debe marcar un modelo como listo hasta validar también una generación de prueba.
