package com.avambella.localai.bridge

/**
 * JNI access to the pinned llama.cpp runtime.
 *
 * A successful load only confirms that the native runtime is packaged and
 * callable. It does not mean a GGUF model is loaded or ready for inference.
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

    private external fun nativeRuntimeVersion(): String
}
