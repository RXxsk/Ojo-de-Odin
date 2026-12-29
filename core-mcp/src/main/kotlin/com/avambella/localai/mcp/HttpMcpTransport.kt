package com.avambella.localai.mcp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/** Streamable HTTP transport for MCP JSON-RPC messages. */
class HttpMcpTransport(
    private val maxResponseBytes: Int = DEFAULT_MAX_RESPONSE_BYTES
) : McpTransport {
    private var config: McpServerConfig? = null
    private var sessionId: String? = null
    private var pendingResponse: String? = null
    private var connected = false

    init { require(maxResponseBytes in 1_024..8 * 1024 * 1024) }

    override suspend fun connect(config: McpServerConfig) {
        validateEndpoint(config.endpoint)
        check(!connected) { "MCP HTTP transport is already connected" }
        this.config = config
        connected = true
    }

    override suspend fun send(message: String) {
        val activeConfig = checkNotNull(config) { "MCP HTTP transport is not connected" }
        check(connected) { "MCP HTTP transport is closed" }
        check(pendingResponse == null) { "Previous MCP response has not been consumed" }

        val expectedResponseId = try {
            org.json.JSONObject(message).let { request ->
                if (request.has("id")) request.get("id").toString() else null
            }
        } catch (_: Exception) {
            throw McpProtocolException(-32700, "MCP request is not valid JSON")
        }

        val response = withContext(Dispatchers.IO) {
            val connection = URL(activeConfig.endpoint).openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.requestMethod = "POST"
                connection.connectTimeout = activeConfig.connectTimeoutMs
                connection.readTimeout = activeConfig.requestTimeoutMs
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept", "application/json, text/event-stream")
                connection.setRequestProperty("MCP-Protocol-Version", "2025-03-26")
                sessionId?.let { connection.setRequestProperty("MCP-Session-Id", it) }
                connection.outputStream.use { output ->
                    output.write(message.toByteArray(StandardCharsets.UTF_8))
                    output.flush()
                }
                val status = connection.responseCode
                if (status in listOf(301, 302, 303, 307, 308)) {
                    throw McpProtocolException(-32000, "MCP redirects are not allowed")
                }
                if (status !in 200..299) {
                    val errorBody = connection.errorStream?.let { readBounded(it, 8 * 1024) }.orEmpty()
                    throw McpProtocolException(-32000,
                        "MCP HTTP request failed with status " + status +
                            if (errorBody.isBlank()) "" else ": " + errorBody.take(256))
                }
                connection.getHeaderField("MCP-Session-Id")?.let { received ->
                    if (received.isNotBlank() && received.length <= 256) sessionId = received
                }
                val contentType = connection.contentType.orEmpty().lowercase()
                if (status == HttpURLConnection.HTTP_ACCEPTED ||
                    (connection.contentLengthLong == 0L && status == HttpURLConnection.HTTP_OK)) {
                    ""
                } else if (contentType.startsWith("text/event-stream")) {
                    if (expectedResponseId == null) "" else
                        connection.inputStream.use { readSseResponse(it, expectedResponseId) }
                } else {
                    if (expectedResponseId == null) "" else
                        connection.inputStream.use { readBounded(it, maxResponseBytes) }
                }
            } finally {
                connection.disconnect()
            }
        }
        pendingResponse = response.takeIf { it.isNotBlank() }
    }

    override suspend fun receive(): String {
        check(connected) { "MCP HTTP transport is closed" }
        return pendingResponse?.also { pendingResponse = null }
            ?: throw McpProtocolException(-32000, "No MCP HTTP response is available")
    }

    override suspend fun close() {
        connected = false
        config = null
        sessionId = null
        pendingResponse = null
    }

    private fun validateEndpoint(endpoint: String) {
        val url = try { URL(endpoint) } catch (_: Exception) {
            throw IllegalArgumentException("Invalid MCP endpoint")
        }
        require(url.userInfo == null && url.host.isNotBlank()) {
            "MCP endpoint must not contain credentials"
        }
        require(url.query == null && url.ref == null) {
            "MCP endpoint must not contain query or fragment"
        }
        val host = url.host.removePrefix("[").removeSuffix("]").lowercase()
        val secure = url.protocol.equals("https", ignoreCase = true)
        val loopbackHttp = url.protocol.equals("http", ignoreCase = true) &&
            (host == "localhost" || host == "127.0.0.1" || host == "::1")
        require(secure || loopbackHttp) {
            "MCP endpoints must use HTTPS (HTTP is allowed only on loopback)"
        }
    }

    private fun readBounded(stream: InputStream, limit: Int): String {
        val output = java.io.ByteArrayOutputStream(minOf(limit, 8 * 1024))
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            total += count
            if (total > limit) throw McpProtocolException(-32000, "MCP HTTP response exceeds size limit")
            output.write(buffer, 0, count)
        }
        return output.toString(StandardCharsets.UTF_8.name())
    }

    /**
     * Reads SSE incrementally and returns the JSON-RPC event for this request only.
     * Servers may keep an SSE response open or emit progress/notification events, so
     * waiting for EOF (or returning the last event) can deadlock or lose the response.
     */
    private fun readSseResponse(stream: InputStream, expectedId: String): String {
        var consumedBytes = 0
        val eventData = StringBuilder()
        val reader = BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8))

        fun finishEvent(): String? {
            if (eventData.isEmpty()) return null
            val payload = eventData.toString().removeSuffix("\n")
            eventData.setLength(0)
            if (payload.isBlank()) return null
            val response = try {
                org.json.JSONObject(payload)
            } catch (_: Exception) {
                return null
            }
            if (!response.has("id") || response.get("id").toString() != expectedId) return null
            return payload
        }

        while (true) {
            val line = reader.readLine() ?: break
            consumedBytes += line.toByteArray(StandardCharsets.UTF_8).size + 1
            if (consumedBytes > maxResponseBytes) {
                throw McpProtocolException(-32000, "MCP SSE response exceeds size limit")
            }
            if (line.isEmpty()) {
                finishEvent()?.let { return it }
            } else if (line.startsWith("data:")) {
                eventData.append(line.removePrefix("data:").trimStart()).append('\n')
            }
            // SSE comments, event names, IDs and retry hints are intentionally ignored.
        }
        finishEvent()?.let { return it }
        throw McpProtocolException(-32700, "MCP SSE stream ended without the matching JSON-RPC response")
    }

    private companion object {
        const val DEFAULT_MAX_RESPONSE_BYTES = 1024 * 1024
    }
}
