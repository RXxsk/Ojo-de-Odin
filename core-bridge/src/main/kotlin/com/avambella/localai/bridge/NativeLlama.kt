package com.avambella.localai.bridge

/**
 * JNI access to the pinned llama.cpp runtime and a single CPU GGUF session.
 *
 * Loading a model is blocking and must be called from a worker/IO dispatcher.
 * The model path must point to a readable GGUF file in app-accessible storage.
 * This bridge does not yet expose token generation or streaming.
 */
object NativeLlama {
    @Volatile
    private var loaded = false

    fun loadIfAvailable(): Boolean {
        if (loaded) return true
        return try {
            System.loadLibrary("odin_llama")
            loaded = true
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun runtimeVersion(): String? {
        if (!loadIfAvailable()) return null
        return try {
            nativeRuntimeVersion()
        } catch (_: UnsatisfiedLinkError) {
            null
        }
    }

    /**
     * Loads one GGUF model and creates its inference context.
     * @param contextSize requested context window; native layer clamps to 512..2048.
     * This call can take significant time and must not run on the main thread.
     */
    fun loadModel(modelPath: String, contextSize: Int = 1024): Boolean {
        require(modelPath.isNotBlank()) { "Model path must not be blank" }
        if (!loadIfAvailable()) return false
        return try {
            nativeLoadModel(modelPath, contextSize)
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    fun unloadModel() {
        if (!loadIfAvailable()) return
        try {
            nativeUnloadModel()
        } catch (_: UnsatisfiedLinkError) {
            // Library may have been unavailable during process initialization.
        }
    }

    fun isModelLoaded(): Boolean {
        if (!loadIfAvailable()) return false
        return try {
            nativeIsModelLoaded()
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    private external fun nativeRuntimeVersion(): String
    private external fun nativeLoadModel(modelPath: String, contextSize: Int): Boolean
    private external fun nativeUnloadModel()
    private external fun nativeIsModelLoaded(): Boolean
}
