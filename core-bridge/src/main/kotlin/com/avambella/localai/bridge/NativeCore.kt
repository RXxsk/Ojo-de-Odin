package com.avambella.localai.bridge

data class NativeSlashCommand(
    val name: String,
    val arguments: String
)

/** Optional JNI boundary to the Rust core. */
object NativeCore {
    @Volatile private var loaded = false

    @Synchronized
    fun loadIfAvailable(): Boolean {
        if (loaded) return true
        return try {
            System.loadLibrary("core_ffi")
            loaded = true
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    fun parseSlashCommand(input: String): NativeSlashCommand? {
        if (!loadIfAvailable()) return null
        val encoded = runCatching { nativeParseSlashCommand(input) }.getOrNull()
            ?.takeIf { it.isNotEmpty() } ?: return null
        val separator = encoded.indexOf('\\u0000')
        if (separator <= 0) return null
        return NativeSlashCommand(
            name = encoded.substring(0, separator),
            arguments = encoded.substring(separator + 1)
        )
    }

    external fun nativeVersion(): String
    private external fun nativeParseSlashCommand(input: String): String
}
