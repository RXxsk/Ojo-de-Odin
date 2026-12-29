package com.avambella.localai.voice

/*
 * Voz Dora (ef_dora) de Kokoro-82M, 100% local en Android.
 *
 * Motor: MediaPipe Text-to-Speech (Google AI Edge) + modelo .litertlm de
 * litert-community/Kokoro-82M. La voz ef_dora es la femenina en español del
 * modelo; el paquete incluye su propio frontend de pronunciación en español,
 * así que no necesitas espeak-ng ni ningún servidor.
 *
 * Licencia del modelo: Apache-2.0 (hexgrad/Kokoro-82M). Deja el aviso de
 * atribución en los créditos / licencias de tu app.
 *
 * 1) Dependencias (build.gradle.kts del módulo app):
 *
 *      dependencies {
 *          implementation("com.google.mediapipe:tasks-audio:1.1.1")
 *          implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
 *      }
 *
 *    Fija tasks-audio a la versión que pruebes en tu teléfono en vez de
 *    dejar latest.release en producción.
 *
 * 2) Requisitos: minSdk 28 y ABI arm64-v8a.
 *
 *      android {
 *          defaultConfig {
 *              minSdk = 28
 *              ndk { abiFilters += "arm64-v8a" }
 *          }
 *      }
 *
 * 3) El modelo pesa unos 295 MB: NO lo metas en el APK. Descárgalo una vez
 *    (con Wi-Fi) a filesDir y después funciona sin internet. Para esa
 *    descarga necesitas el permiso INTERNET en el manifiesto.
 *
 * 4) Uso:
 *
 *      val voz = VozDoraKokoro.crear(context) // variante GPU por defecto
 *      lifecycleScope.launch {
 *          voz.hablar("Hola, soy Dora y leo las respuestas de tu IA.")
 *      }
 *      // Botón detener:
 *      voz.detener()
 *      // Al cerrar la pantalla / ViewModel:
 *      voz.close()
 *
 *    Descarga previa con progreso (por ejemplo desde tu selector de voces):
 *
 *      lifecycleScope.launch {
 *          DescargadorKokoro.descargar(context, VarianteKokoro.GPU) { progreso ->
 *              // progreso: 0f..1f para tu barra de descarga
 *          }
 *      }
 *
 * 5) Conectarlo a PantallaIaLocal: cuando tu motor local termine una
 *    respuesta, llama a voz.hablar(respuesta). hablar() limpia el Markdown
 *    básico antes de leer y reproduce en streaming por frases, así la voz
 *    empieza sin esperar a sintetizar todo el texto.
 *
 * Nota de hardware: la variante GPU usa la GPU para el vocoder y gasta
 * menos memoria (~0,35-0,5 GB). Si en un teléfono la GPU no es compatible
 * o el audio sale con ruido, usa VarianteKokoro.CPU (otro archivo de
 * 295 MB, más memoria: ~0,7-0,95 GB). Pruébalo en tu POCO C65 y quédate
 * con la variante que suene limpia.
 */

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.google.mediapipe.tasks.audio.texttospeech.SynthesisOptions
import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeech
import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeechOptions
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Variantes del paquete Kokoro-82M para MediaPipe / LiteRT. */
enum class VarianteKokoro(
    val archivo: String,
    val urlDescarga: String,
    val sha256: String?,
    val delegate: Delegate
) {
    /** Recomendada: vocoder en GPU, menos memoria. */
    GPU(
        archivo = "kokoro_int8_gpu_fp16.litertlm",
        urlDescarga = "https://huggingface.co/litert-community/Kokoro-82M/resolve/" +
            "33ad69fec6c4d9eb10a547aaf9a8c63e7c446a56/kokoro_int8_gpu_fp16.litertlm",
        sha256 = "1ef178b127ec48c737daf17eabb4cea5f6b3ffbc510aced270fe5c267bbeac52",
        delegate = Delegate.GPU
    ),

    /** Solo si la GPU no funciona o suena con ruido en ese teléfono. */
    CPU(
        archivo = "kokoro_int8_fp16.litertlm",
        urlDescarga = "https://huggingface.co/litert-community/Kokoro-82M/resolve/main/" +
            "kokoro_int8_fp16.litertlm",
        sha256 = null,
        delegate = Delegate.CPU
    )
}

/** Descarga el modelo una sola vez a filesDir/modelos y verifica su SHA-256. */
object DescargadorKokoro {

    fun archivo(context: Context, variante: VarianteKokoro): File =
        File(File(context.filesDir, "modelos"), variante.archivo)

    fun estaDescargado(context: Context, variante: VarianteKokoro): Boolean {
        val archivo = archivo(context, variante)
        return archivo.isFile && archivo.length() > 200L * 1024 * 1024
    }

    /**
     * Descarga el modelo si falta. [onProgreso] recibe 0f..1f.
     * Es cancelable: si la corrutina se cancela, borra el archivo parcial.
     */
    suspend fun descargar(
        context: Context,
        variante: VarianteKokoro,
        onProgreso: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val destino = archivo(context, variante)
        if (estaDescargado(context, variante)) {
            val esperado = variante.sha256
            if (esperado == null || sha256De(destino) == esperado) {
                onProgreso(1f)
                return@withContext destino
            }
            destino.delete() // archivo corrupto o de otra versión
        }

        destino.parentFile?.mkdirs()
        val parcial = File(destino.parentFile, variante.archivo + ".part")
        parcial.delete()

        val conexion = (URL(variante.urlDescarga).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "OjoDeOdin/0.2 (Kokoro voice model)")
        }
        try {
            val codigo = conexion.responseCode
            require(codigo in 200..299) { "Descarga falló con HTTP $codigo" }
            val total = conexion.contentLengthLong
            val digest = MessageDigest.getInstance("SHA-256")
            var descargado = 0L

            conexion.inputStream.use { entrada ->
                parcial.outputStream().use { salida ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val leidos = entrada.read(buffer)
                        if (leidos < 0) break
                        salida.write(buffer, 0, leidos)
                        digest.update(buffer, 0, leidos)
                        descargado += leidos
                        if (total > 0) onProgreso(descargado.toFloat() / total)
                    }
                }
            }

            val esperado = variante.sha256
            if (esperado != null) {
                val obtenido = digest.digest().joinToString("") { "%02x".format(it) }
                require(obtenido == esperado) {
                    "SHA-256 no coincide: el archivo descargado está corrupto."
                }
            }
            require(parcial.length() > 200L * 1024 * 1024) {
                "El modelo descargado es demasiado pequeño (${parcial.length()} bytes)."
            }
            if (destino.exists()) destino.delete()
            require(parcial.renameTo(destino)) { "No se pudo guardar el modelo en $destino" }
            onProgreso(1f)
            destino
        } catch (e: CancellationException) {
            parcial.delete()
            throw e
        } catch (e: Exception) {
            parcial.delete()
            throw e
        } finally {
            conexion.disconnect()
        }
    }

    private fun sha256De(archivo: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        archivo.inputStream().use { entrada ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val leidos = entrada.read(buffer)
                if (leidos < 0) break
                digest.update(buffer, 0, leidos)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/**
 * Voz Dora lista para leer las respuestas de tu IA.
 *
 * Crea una sola instancia y reutilízala: cargar el modelo es lo caro.
 * hablar() es seguro de llamar desde cualquier corrutina y se puede
 * cancelar con detener() o cancelando la corrutina que lo llama.
 */
class VozDoraKokoro private constructor(
    private val tts: TextToSpeech
) : AutoCloseable {

    private val mutex = Mutex()
    private val reproductor = ReproductorPcm()

    /** Lee [texto] en español con la voz ef_dora, en streaming por frases. */
    suspend fun hablar(texto: String) {
        val limpio = limpiarTextoParaVoz(texto)
        if (limpio.isBlank()) return
        mutex.withLock {
            reproductor.iniciar(FRECUENCIA_MUESTREO)
            try {
                tts.synthesizeStream(
                    limpio,
                    SynthesisOptions(voiceId = VOZ_ID)
                ).collect { trozo ->
                    reproductor.escribir(trozo.samples)
                }
                reproductor.esperarFin()
            } catch (e: CancellationException) {
                tts.cancel()
                reproductor.detener()
                throw e
            } finally {
                reproductor.cerrar()
            }
        }
    }

    /** Sintetiza sin reproducir, por si quieres guardar el audio o enviarlo. */
    suspend fun sintetizar(texto: String): FloatArray {
        val resultado = tts.synthesizeAsync(
            limpiarTextoParaVoz(texto),
            SynthesisOptions(voiceId = VOZ_ID)
        )
        return resultado.samples // PCM mono float32 a 24 kHz, en [-1, 1]
    }

    /** Corta la síntesis y la reproducción al instante (botón detener). */
    fun detener() {
        tts.cancel()
        reproductor.detener()
    }

    override fun close() {
        detener()
        tts.close()
    }

    companion object {
        const val VOZ_ID = "ef_dora"
        const val FRECUENCIA_MUESTREO = 24_000

        /**
         * Carga el modelo ya descargado. Lanza IllegalStateException con un
         * mensaje claro si falta el archivo: en ese caso muestra tu pantalla
         * de descarga y llama antes a DescargadorKokoro.descargar().
         */
        fun crear(
            context: Context,
            variante: VarianteKokoro = VarianteKokoro.GPU,
            velocidad: Float = 1.0f
        ): VozDoraKokoro {
            val modelo = DescargadorKokoro.archivo(context, variante)
            check(modelo.isFile) {
                "Falta el modelo Kokoro en ${modelo.absolutePath}. " +
                    "Descárgalo primero con DescargadorKokoro.descargar()."
            }
            val opciones = TextToSpeechOptions(
                baseOptions = BaseOptions.builder()
                    .setModelAssetPath(modelo.absolutePath)
                    .setDelegate(variante.delegate)
                    .build(),
                defaultVoiceId = VOZ_ID,
                defaultLocale = "es",
                speakingRate = velocidad,
                cacheDir = context.cacheDir.absolutePath
            )
            val tts = TextToSpeech.create(opciones)
            val voces = tts.listVoices().map { it.voiceId }
            check(VOZ_ID in voces) {
                "El modelo cargado no trae la voz $VOZ_ID. Voces disponibles: $voces"
            }
            return VozDoraKokoro(tts)
        }
    }
}

/** Quita el Markdown básico para que Dora no lea asteriscos ni almohadillas. */
fun limpiarTextoParaVoz(texto: String): String {
    var limpio = texto
    // Bloques de código: no se leen, se avisa.
    limpio = limpio.replace(Regex("```[\\s\\S]*?```"), " Aquí va un bloque de código. ")
    limpio = limpio.replace(Regex("`([^`]*)`"), "$1")
    limpio = limpio.replace(Regex("\\*\\*([^*]*)\\*\\*"), "$1")
    limpio = limpio.replace(Regex("\\*([^*]*)\\*"), "$1")
    limpio = limpio.replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
    limpio = limpio.replace(Regex("^\\s*[-•]\\s+", RegexOption.MULTILINE), "")
    limpio = limpio.replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)"), "$1")
    return limpio.replace(Regex("\\s+"), " ").trim()
}

/** Reproductor PCM float32 mono en streaming con AudioTrack. */
private class ReproductorPcm {
    private var pista: AudioTrack? = null
    private var marcosEscritos: Long = 0

    @Volatile
    private var detenido: Boolean = false

    fun iniciar(frecuenciaMuestreo: Int) {
        cerrar()
        detenido = false
        marcosEscritos = 0
        val minimo = AudioTrack.getMinBufferSize(
            frecuenciaMuestreo,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT
        )
        val buffer = maxOf(minimo, frecuenciaMuestreo) // ~1 segundo de float32
        pista = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(frecuenciaMuestreo)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(buffer)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .also { it.play() }
    }

    fun escribir(muestras: FloatArray) {
        val actual = pista ?: return
        if (detenido || muestras.isEmpty()) return
        val escritos = actual.write(muestras, 0, muestras.size, AudioTrack.WRITE_BLOCKING)
        if (escritos > 0) marcosEscritos += escritos
    }

    /** Espera a que termine de sonar lo ya escrito, sin cortar la cola. */
    suspend fun esperarFin() {
        val actual = pista ?: return
        while (!detenido && actual.playbackHeadPosition.toLong() < marcosEscritos) {
            delay(40)
        }
    }

    fun detener() {
        detenido = true
        pista?.let { actual ->
            runCatching {
                actual.pause()
                actual.flush()
                actual.stop()
            }
        }
    }

    fun cerrar() {
        pista?.let { actual ->
            runCatching { actual.stop() }
            actual.release()
        }
        pista = null
    }
}