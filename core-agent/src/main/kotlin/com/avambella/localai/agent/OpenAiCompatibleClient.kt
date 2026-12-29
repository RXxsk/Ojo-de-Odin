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

data class ProviderChatMessage(
    val role: String,
    val content: String,
    val toolCalls: List<ProviderToolCall> = emptyList(),
    val toolCallId: String? = null
)

data class ProviderCompletion(
    val text: String,
    val promptTokens: Int?,
    val completionTokens: Int?,
    val toolCalls: List<ProviderToolCall> = emptyList(),
    val finishReason: String? = null
)

/**
 * First remote-provider adapter: OpenAI Chat Completions compatible JSON.
 * This deliberately does not follow redirects, accepts HTTPS only, and never logs secrets.
 */
class OpenAiCompatibleClient(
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
        temperature: Double = 0.7,
        tools: List<ProviderTool> = emptyList()
    ): ProviderCompletion = withContext(Dispatchers.IO) {
        require(provider.enabled) { "Provider is disabled" }
        require(provider.protocol == ProviderProtocol.OPENAI_CHAT_COMPLETIONS) {
            "This provider protocol is not supported by this adapter"
        }
        require(provider.auth == ProviderAuth.BEARER || provider.auth == ProviderAuth.NONE) {
            "This authentication method is not supported by this adapter"
        }
        require(messages.isNotEmpty()) { "At least one message is required" }
        require(messages.all { it.role in ALLOWED_ROLES }) { "Unsupported chat message role" }
        require(maxOutputTokens in 1..8192) { "Invalid output token limit" }
        require(temperature.isFinite() && temperature in 0.0..2.0) { "Invalid temperature" }
        require(tools.size <= 32) { "Too many tools" }
        require(tools.map { it.name }.distinct().size == tools.size) { "Tool names must be unique" }

        val endpoint = resolveEndpoint(provider.baseUrl)
        val credential = if (provider.auth == ProviderAuth.BEARER) {
            provider.credentialRef?.let(vault::get)
        } else null
        if (provider.auth == ProviderAuth.BEARER && credential == null) {
            throw IllegalStateException("Provider credential is missing or cannot be decrypted")
        }

        var connection: HttpURLConnection? = null
        try {
            coroutineContext.ensureActive()
            val body = JSONObject().apply {
                put("model", model.id)
                put("messages", org.json.JSONArray().apply {
                    messages.forEach { message ->
                        put(JSONObject().apply {
                            put("role", message.role)
                            if (message.role == "tool") {
                                put("tool_call_id", message.toolCallId
                                    ?: throw IllegalArgumentException("Tool result is missing its call ID"))
                                put("content", message.content)
                            } else {
                                put("content", message.content)
                                if (message.toolCalls.isNotEmpty()) {
                                    put("tool_calls", JSONArray().apply {
                                        message.toolCalls.forEach { call ->
                                            put(JSONObject().put("id", call.id).put("type", "function")
                                                .put("function", JSONObject().put("name", call.name)
                                                    .put("arguments", call.argumentsJson)))
                                        }
                                    })
                                }
                            }
                        })
                    }
                })
                put("max_tokens", maxOutputTokens)
                put("temperature", temperature)
                put("stream", false)
                if (tools.isNotEmpty()) {
                    put("tools", JSONArray().apply {
                        tools.forEach { tool ->
                            put(JSONObject().put("type", "function")
                                .put("function", JSONObject().put("name", tool.name)
                                    .put("description", tool.description)
                                    .put("parameters", JSONObject(tool.parametersJson))))
                        }
                    })
                    put("tool_choice", "auto")
                }
            }.toString().toByteArray(StandardCharsets.UTF_8)

            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Ojo-de-Odin-Android/1.0")
                if (credential != null) {
                    setRequestProperty("Authorization", "Bearer " + String(credential))
                }
            }

            connection.outputStream.use { output ->
                output.write(body)
                output.flush()
            }
            coroutineContext.ensureActive()

            val status = connection.responseCode
            if (status !in 200..299) {
                // Avoid returning provider response bodies: they may contain sensitive diagnostics.
                throw ProviderRequestException("Provider returned HTTP $status")
            }

            val responseBytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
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
            val json = JSONObject(String(responseBytes, StandardCharsets.UTF_8))
            val choices = json.optJSONArray("choices")
                ?: throw ProviderRequestException("Provider response has no choices")
            if (choices.length() == 0) throw ProviderRequestException("Provider returned no choices")
            val choice = choices.getJSONObject(0)
            val message = choice.optJSONObject("message")
                ?: throw ProviderRequestException("Provider response has no message")
            val callsJson = message.optJSONArray("tool_calls")
            if (callsJson != null && callsJson.length() > 32) {
                throw ProviderRequestException("Provider returned too many tool calls")
            }
            val calls = if (callsJson == null) emptyList() else (0 until callsJson.length()).map { index ->
                val item = callsJson.getJSONObject(index)
                val function = item.getJSONObject("function")
                try {
                    ProviderToolCall(item.optString("id"), function.optString("name"), function.optString("arguments"))
                } catch (_: IllegalArgumentException) {
                    throw ProviderRequestException("Provider returned an invalid tool call")
                }
            }
            val text = if (message.isNull("content")) "" else message.optString("content").takeIf { it.isNotBlank() }.orEmpty()
            if (text.isBlank() && calls.isEmpty()) throw ProviderRequestException("Provider returned neither text nor tool calls")
            val usage = json.optJSONObject("usage")
            ProviderCompletion(
                text = text,
                promptTokens = usage?.takeIf { it.has("prompt_tokens") }?.optInt("prompt_tokens"),
                completionTokens = usage?.takeIf { it.has("completion_tokens") }?.optInt("completion_tokens"),
                toolCalls = calls,
                finishReason = choice.optString("finish_reason").takeIf { it.isNotBlank() }
            )
        } finally {
            credential?.fill('\u0000')
            connection?.disconnect()
        }
    }

    private fun resolveEndpoint(baseUrl: String): String {
        val uri = try {
            URI(baseUrl.trim())
        } catch (_: Exception) {
            throw IllegalArgumentException("Provider URL is invalid")
        }
        require(uri.scheme.equals("https", ignoreCase = true)) { "Remote providers must use HTTPS" }
        require(!uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "Provider URL must contain a valid HTTPS host without credentials, query, or fragment"
        }
        val normalized = baseUrl.trim().trimEnd('/')
        return if (normalized.endsWith("/chat/completions")) normalized
        else "$normalized/chat/completions"
    }

    private companion object {
        val ALLOWED_ROLES = setOf("system", "user", "assistant", "tool")
    }
}

class ProviderRequestException(message: String) : Exception(message)
