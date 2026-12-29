package com.avambella.localai.agent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlin.coroutines.coroutineContext

/**
 * HTTP adapters for Anthropic Messages and Google Gemini generateContent.
 * All remote requests are HTTPS-only, reject redirects, cap response size and
 * keep credentials in request headers rather than URLs.
 */
class RemoteProviderClient(
    private val vault: AndroidCredentialVault,
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 90_000,
    private val maxResponseBytes: Int = 4 * 1024 * 1024
) {
    suspend fun complete(
        provider: ApiProvider,
        model: ProviderModel,
        messages: List<ProviderChatMessage>,
        maxOutputTokens: Int = 512,
        temperature: Double = 0.7
    ): ProviderCompletion = withContext(Dispatchers.IO) {
        require(provider.enabled) { "Provider is disabled" }
        require(provider.protocol != ProviderProtocol.OPENAI_CHAT_COMPLETIONS) {
            "Use OpenAiCompatibleClient for this protocol"
        }
        require(provider.auth == ProviderAuth.API_KEY_HEADER || provider.auth == ProviderAuth.NONE) { "This authentication method is not supported by this adapter" }
        require(messages.isNotEmpty()) { "At least one message is required" }
        require(messages.all { it.role in ALLOWED_ROLES }) { "Unsupported chat message role" }
        require(maxOutputTokens in 1..8192) { "Invalid output token limit" }
        require(temperature.isFinite() && temperature in 0.0..2.0) { "Invalid temperature" }

        val endpoint = endpoint(provider, model)
        val credential = if (provider.auth == ProviderAuth.NONE) null
            else provider.credentialRef?.let(vault::get)
        if (provider.auth != ProviderAuth.NONE && credential == null) {
            throw IllegalStateException("Provider credential is missing or cannot be decrypted")
        }

        var connection: HttpURLConnection? = null
        try {
            coroutineContext.ensureActive()
            val request = when (provider.protocol) {
                ProviderProtocol.ANTHROPIC_MESSAGES -> anthropicRequest(model, messages, maxOutputTokens, temperature)
                ProviderProtocol.GOOGLE_GEMINI -> geminiRequest(model, messages, maxOutputTokens, temperature)
                ProviderProtocol.OPENAI_CHAT_COMPLETIONS -> error("Unsupported protocol")
            }
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Ojo-de-Odin-Android/1.0")
                when (provider.protocol) {
                    ProviderProtocol.ANTHROPIC_MESSAGES -> {
                        setRequestProperty("anthropic-version", "2023-06-01")
                        if (credential != null) setRequestProperty("x-api-key", String(credential))
                    }
                    ProviderProtocol.GOOGLE_GEMINI -> {
                        if (credential != null) setRequestProperty("x-goog-api-key", String(credential))
                    }
                    else -> Unit
                }
            }
            connection.outputStream.use { it.write(request.toString().toByteArray(StandardCharsets.UTF_8)) }
            coroutineContext.ensureActive()
            val status = connection.responseCode
            if (status !in 200..299) throw ProviderRequestException("Provider returned HTTP $status")
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    coroutineContext.ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size() + count > maxResponseBytes) {
                        throw ProviderRequestException("Provider response exceeded the size limit")
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            parseResponse(provider.protocol, JSONObject(String(bytes, StandardCharsets.UTF_8)))
        } finally {
            credential?.fill('\u0000')
            connection?.disconnect()
        }
    }

    private fun anthropicRequest(
        model: ProviderModel,
        messages: List<ProviderChatMessage>,
        maxTokens: Int,
        temperature: Double
    ) = JSONObject().apply {
        put("model", model.id)
        put("max_tokens", maxTokens)
        put("temperature", temperature)
        val system = messages.filter { it.role == "system" }.joinToString("\n") { it.content }
        if (system.isNotBlank()) put("system", system)
        put("messages", JSONArray().apply {
            messages.filter { it.role != "system" }.forEach { message ->
                put(JSONObject().put("role", message.role).put("content", message.content))
            }
        })
    }

    private fun geminiRequest(
        model: ProviderModel,
        messages: List<ProviderChatMessage>,
        maxTokens: Int,
        temperature: Double
    ) = JSONObject().apply {
        val system = messages.filter { it.role == "system" }.joinToString("\n") { it.content }
        if (system.isNotBlank()) {
            put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
        }
        put("contents", JSONArray().apply {
            messages.filter { it.role != "system" }.forEach { message ->
                put(
                    JSONObject()
                        .put("role", if (message.role == "assistant") "model" else "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", message.content)))
                )
            }
        })
        put("generationConfig", JSONObject().put("maxOutputTokens", maxTokens).put("temperature", temperature))
    }

    private fun parseResponse(protocol: ProviderProtocol, json: JSONObject): ProviderCompletion =
        when (protocol) {
            ProviderProtocol.ANTHROPIC_MESSAGES -> {
                val content = json.optJSONArray("content")
                    ?: throw ProviderRequestException("Provider response has no content")
                val text = buildString {
                    for (index in 0 until content.length()) {
                        val block = content.optJSONObject(index) ?: continue
                        if (block.optString("type") == "text") append(block.optString("text"))
                    }
                }.takeIf { it.isNotBlank() }
                    ?: throw ProviderRequestException("Provider returned an empty message")
                val usage = json.optJSONObject("usage")
                ProviderCompletion(text, usage?.nullableInt("input_tokens"), usage?.nullableInt("output_tokens"))
            }
            ProviderProtocol.GOOGLE_GEMINI -> {
                val candidates = json.optJSONArray("candidates")
                    ?: throw ProviderRequestException("Provider response has no candidates")
                if (candidates.length() == 0) throw ProviderRequestException("Provider returned no candidates")
                val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
                    ?: throw ProviderRequestException("Provider response has no text parts")
                val text = buildString {
                    for (index in 0 until parts.length()) append(parts.optJSONObject(index)?.optString("text").orEmpty())
                }.takeIf { it.isNotBlank() }
                    ?: throw ProviderRequestException("Provider returned an empty message")
                val usage = json.optJSONObject("usageMetadata")
                ProviderCompletion(
                    text,
                    usage?.nullableInt("promptTokenCount"),
                    usage?.nullableInt("candidatesTokenCount")
                )
            }
            else -> throw ProviderRequestException("Unsupported provider protocol")
        }

    private fun endpoint(provider: ApiProvider, model: ProviderModel): String {
        val uri = try { URI(provider.baseUrl.trim()) } catch (_: Exception) {
            throw IllegalArgumentException("Provider URL is invalid")
        }
        require(uri.scheme.equals("https", true) && !uri.host.isNullOrBlank()) {
            "Remote providers must use a valid HTTPS URL"
        }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "Provider URL cannot contain credentials, query, or fragment"
        }
        val base = provider.baseUrl.trim().trimEnd('/')
        return when (provider.protocol) {
            ProviderProtocol.ANTHROPIC_MESSAGES -> when {
                base.endsWith("/v1/messages") -> base
                base.endsWith("/v1") -> "$base/messages"
                else -> "$base/v1/messages"
            }
            ProviderProtocol.GOOGLE_GEMINI -> {
                require(model.id.matches(Regex("^[A-Za-z0-9._-]{1,160}$"))) { "Invalid Gemini model id" }
                when {
                    base.endsWith(":generateContent") -> base
                    base.endsWith("/v1beta") -> "$base/models/${model.id}:generateContent"
                    else -> "$base/v1beta/models/${model.id}:generateContent"
                }
            }
            ProviderProtocol.OPENAI_CHAT_COMPLETIONS -> error("Unsupported protocol")
        }
    }

    private fun JSONObject.nullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key).takeIf { it > 0 }

    private companion object {
        val ALLOWED_ROLES = setOf("system", "user", "assistant")
    }
}
