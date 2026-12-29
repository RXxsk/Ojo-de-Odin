# Perfil de dispositivo de referencia: POCO C65 (8 GB / 256 GB)

## Hardware confirmado por el fabricante

- SoC: MediaTek Helio G85.
- CPU: 2 núcleos Cortex-A75 hasta 2,0 GHz + 6 núcleos Cortex-A55 hasta 1,8 GHz.
- GPU: Mali-G52 MC2.
- Variante del dispositivo confirmada por el usuario: **8 GB de RAM física + 256 GB de almacenamiento**.
- Memoria: LPDDR4X.
- Almacenamiento: eMMC 5.1.
- ABI objetivo del proyecto: arm64-v8a.
- Versión de Android: pendiente de confirmar en el dispositivo.

Fuente de especificaciones: ficha oficial de POCO/Xiaomi México: https://www.mi.com/mx/product/poco-c65/specs/

La memoria extendida/virtual no se considera RAM física disponible para inferencia. Los 8 GB instalados tampoco están íntegramente disponibles para la app: Android, servicios y procesos en segundo plano consumen una parte.

## Perfil inicial para la variante de 8 GB

Hasta medir el dispositivo real, el perfil de compatibilidad debe priorizar:

- Inferencia CPU primero; no asumir que Mali-G52 dispone de un backend GPU compatible con llama.cpp.
- Modelos instruct pequeños, inicialmente alrededor de 0.5B–1.5B parámetros, GGUF cuantizado Q4.
- Tratar modelos de alrededor de 2B como experimentales: solo probarlos después de medir memoria disponible, pico de RAM y estabilidad con la app en primer plano.
- No recomendar modelos 3B/7B ni habilitar GPU por el mero hecho de contar con 8 GB.
- Contexto inicial limitado a 1,024–2,048 tokens, configurable solo tras medir memoria.
- Una sola sesión de inferencia y un solo modelo cargado.
- Descarga/importación en almacenamiento privado o URI persistido; nunca cargar todo el archivo en RAM.
- Liberación explícita de contexto y modelo al cerrar o cambiar modelo.
- Capturar errores de memoria y fallos nativos y devolver un error recuperable sin bloquear la UI.

Estos valores son límites de prueba iniciales, no promesas de rendimiento ni garantía de que cualquier modelo de ese tamaño funcione. El tamaño GGUF en disco no equivale al pico total de RAM: deben medirse pesos, KV cache, buffers de cómputo y memoria de la app.

## Matriz de pruebas obligatoria

1. Confirmar versión Android y registrar el espacio de almacenamiento disponible.
2. Medir memoria libre antes de cargar.
3. Cargar modelo cuantizado y registrar tiempo y memoria máxima.
4. Generar una respuesta corta y otra larga; medir tokens/s, temperatura y batería.
5. Probar cancelar durante generación.
6. Salir de la pantalla, descargar el modelo y verificar liberación de memoria.
7. Repetir tras reiniciar el teléfono y sin conectividad para verificar Offline.
8. Repetir pruebas con otras apps habituales en segundo plano para evaluar presión real de memoria.

No habilitar GPU, contextos grandes ni modelos 3B/7B como recomendados hasta que existan resultados medidos en el POCO C65 de 8 GB.

## Runtime elegido para evaluación e integración

llama.cpp / GGUF. La guía oficial de Android documenta el uso de NDK para arm64-v8a y recomienda GGML_NATIVE=OFF, GGML_OPENMP=OFF, GGML_LLAMAFILE=OFF y LLAMA_OPENSSL=OFF para el build portable Android. Se debe fijar un commit/tag y construirlo reproduciblemente en CI.

Referencias:
- https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- https://github.com/ggml-org/llama.cpp/blob/master/docs/build.md

## Pendiente antes de producción

- Confirmar versión Android del teléfono.
- Fijar versión/commit de llama.cpp después de una prueba limpia de CMake/NDK.
- Elegir modelo concreto tras revisar licencia, formato de chat y calidad en español.
- Crear benchmark reproducible en el teléfono físico.
