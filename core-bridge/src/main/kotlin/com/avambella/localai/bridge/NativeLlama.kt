package com.avambella.localai.bridge

/**
 * JNI access to the pinned llama.cpp runtime and one CPU GGUF inference session.
 *
 * Model loading and generation are blocking; call them from Dispatchers.IO or
 * another worker thread. The model path must point to a readable GGUF file.
 * Generation currently uses greedy sampling and streams token pieces through
 * [TokenCallback]. The native bridge applies the GGUF chat template when the model provides one.
 */
object NativeLlama {
    data class ChatMessage(val role: String, val content: String)

    fun interface TokenCallback {
        /** Return false to stop generation. Called on the generation worker thread. */
        fun onToken(token: String): Boolean
    }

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
     * Native code clamps context size to 512..2048. This call is blocking.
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

    /**
     * Generates up to [maxTokens] tokens from one user message and streams decoded text pieces to [onToken].
     * Returns true when generation completes normally, false on cancellation or error.
     * Must be called off the main thread.
     */
    fun generate(
        prompt: String,
        maxTokens: Int = 128,
        onToken: TokenCallback
    ): Boolean = generate(listOf(ChatMessage("user", prompt)), maxTokens, onToken)

    /** Applies the GGUF chat template to a genuine role/content sequence. */
    fun generate(
        messages: List<ChatMessage>,
        maxTokens: Int = 128,
        onToken: TokenCallback
    ): Boolean {
        require(messages.isNotEmpty()) { "At least one chat message is required" }
        require(messages.size <= 32) { "Conversation history is too long" }
        require(messages.all { it.role in setOf("system", "user", "assistant") && it.content.isNotBlank() }) {
            "Chat messages contain an invalid role or empty content"
        }
        if (!loadIfAvailable()) return false
        return try {
            nativeGenerateConversation(
                messages.map { it.role }.toTypedArray(),
                messages.map { it.content }.toTypedArray(),
                maxTokens,
                onToken
            )
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    /** Requests cancellation without waiting for the generation lock. */
    fun cancelGeneration() {
        if (!loadIfAvailable()) return
        try {
            nativeCancelGeneration()
        } catch (_: UnsatisfiedLinkError) {
            // Native runtime may not be present in this process.
        }
    }

    fun unloadModel() {
        if (!loadIfAvailable()) return
        try {
            nativeUnloadModel()
        } catch (_: UnsatisfiedLinkError) {
            // Native runtime may be unavailable during process initialization.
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
    private external fun nativeGenerateConversation(
        roles: Array<String>,
        contents: Array<String>,
        maxTokens: Int,
        callback: TokenCallback
    ): Boolean
    private external fun nativeCancelGeneration()
    private external fun nativeUnloadModel()
    private external fun nativeIsModelLoaded(): Boolean
}
