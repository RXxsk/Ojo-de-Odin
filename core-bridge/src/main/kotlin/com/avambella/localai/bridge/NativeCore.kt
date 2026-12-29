package com.avambella.localai.bridge

/** Optional JNI boundary to the Rust core. */
object NativeCore {
    @Volatile private var loaded = false
    fun loadIfAvailable(): Boolean {
        if (loaded) return true
        return try { System.loadLibrary("core_ffi"); loaded = true; true } catch (_: UnsatisfiedLinkError) { false }
    }
    external fun nativeVersion(): String
}
