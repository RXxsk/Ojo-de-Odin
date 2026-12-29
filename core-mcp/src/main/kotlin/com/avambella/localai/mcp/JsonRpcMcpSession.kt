package com.avambella.localai.mcp

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

/**
 * MCP JSON-RPC 2.0 session over an already-connected request/response transport.
 * The transport owns HTTP/SSE framing, TLS, timeouts and network response limits.
 */
class JsonRpcMcpSession(
    private val config: McpServerConfig,
    private val transport: McpTransport,
    private val maxMessageChars: Int = DEFAULT_MAX_MESSAGE_CHARS
) : McpSession {
    private val requestIds = AtomicLong(0)
    private val requestMutex = Mutex()

    @Volatile
    private var currentState = McpConnectionState.DISCONNECTED

    @Volatile
    private var currentServerInfo: McpServerInfo? = null

    override val state: McpConnectionState get() = currentState
    override val serverInfo: McpServerInfo? get() = currentServerInfo

    init {
        require(maxMessageChars in 1_024..1_048_576)
    }

    suspend fun connect() {
        check(currentState == McpConnectionState.DISCONNECTED ||
            currentState == McpConnectionState.FAILED) { "MCP session is already connected" }
        currentState = McpConnectionState.CONNECTING
        try {
            transport.connect(config)
            currentState = McpConnectionState.INITIALIZING
        } catch (error: Exception) {
            currentState = McpConnectionState.FAILED
            runCatching { transport.close() }
            throw error
        }
    }

    override suspend fun initialize(clientInfo: McpClientInfo): McpServerInfo =
        requestMutex.withLock {
            check(currentState == McpConnectionState.INITIALIZING) {
                "MCP session must connect before initialize"
            }
            val params = JSONObject()
                .put("protocolVersion", SUPPORTED_PROTOCOL_VERSION)
                .put("capabilities", JSONObject().put("tools", JSONObject()))
                .put("clientInfo", JSONObject().put("name", clientInfo.name).put("version", clientInfo.version))
            try {
                val result = requestLocked("initialize", params)
                val version = result.optString("protocolVersion")
                if (version != SUPPORTED_PROTOCOL_VERSION) {
                    throw McpProtocolException(-32600, "Unsupported MCP protocol version")
                }
                val info = result.optJSONObject("serverInfo")
                    ?: throw McpProtocolException(-32600, "Missing MCP serverInfo")
                val name = info.optString("name")
                val serverVersion = info.optString("version")
                if (name.isBlank() || serverVersion.isBlank()) {
                    throw McpProtocolException(-32600, "Invalid MCP serverInfo")
                }
                transport.send(JSONObject().put("jsonrpc", JSON_RPC_VERSION)
                    .put("method", "notifications/initialized").toString())
                McpServerInfo(name, serverVersion).also {
                    currentServerInfo = it
                    currentState = McpConnectionState.READY
                }
            } catch (error: Exception) {
                currentState = McpConnectionState.FAILED
                throw error
            }
        }

    override suspend fun listTools(): List<McpToolDefinition> = requestMutex.withLock {
        requireReady()
        val result = requestLocked("tools/list", JSONObject())
        val tools = result.optJSONArray("tools")
            ?: throw McpProtocolException(-32600, "Invalid tools/list response")
        if (tools.length() > MAX_TOOLS) throw McpProtocolException(-32600, "Too many MCP tools")
        buildList {
            for (index in 0 until tools.length()) {
                val item = tools.optJSONObject(index)
                    ?: throw McpProtocolException(-32600, "Invalid MCP tool entry")
                val schema = item.optJSONObject("inputSchema")
                    ?: throw McpProtocolException(-32600, "Missing MCP input schema")
                try {
                    add(McpToolDefinition(
                        name = item.optString("name"),
                        description = item.optString("description"),
                        inputSchemaJson = schema.toString()
                    ))
                } catch (error: IllegalArgumentException) {
                    throw McpProtocolException(-32600, "Invalid MCP tool definition")
                }
            }
        }
    }

    override suspend fun callTool(call: McpToolCall): McpToolCallResult = requestMutex.withLock {
        requireReady()
        val arguments = try {
            JSONObject(call.argumentsJson)
        } catch (_: JSONException) {
            throw McpProtocolException(-32600, "Tool arguments must be a JSON object")
        }
        val result = requestLocked("tools/call",
            JSONObject().put("name", call.name).put("arguments", arguments))
        val content = result.optJSONArray("content") ?: JSONArray()
        if (content.length() > MAX_CONTENT_BLOCKS) {
            throw McpProtocolException(-32600, "Too many MCP content blocks")
        }
        val blocks = buildList {
            for (index in 0 until content.length()) {
                val item = content.optJSONObject(index)
                    ?: throw McpProtocolException(-32600, "Invalid MCP content block")
                val type = item.optString("type")
                if (type.isBlank()) throw McpProtocolException(-32600, "Missing content type")
                add(McpContentBlock(
                    type = type,
                    text = item.optString("text").takeIf { item.has("text") },
                    mimeType = item.optString("mimeType").takeIf { item.has("mimeType") },
                    data = item.optString("data").takeIf { item.has("data") }
                ))
            }
        }
        McpToolCallResult(blocks, result.optBoolean("isError", false))
    }

    override suspend fun close() = requestMutex.withLock {
        if (currentState == McpConnectionState.DISCONNECTED) return@withLock
        // Wait for an in-flight JSON-RPC exchange to finish before closing its transport.
        currentState = McpConnectionState.CLOSING
        try {
            transport.close()
        } finally {
            currentServerInfo = null
            currentState = McpConnectionState.DISCONNECTED
        }
    }

    private suspend fun requestLocked(method: String, params: JSONObject): JSONObject {
        val id = requestIds.incrementAndGet()
        val request = JSONObject()
            .put("jsonrpc", JSON_RPC_VERSION)
            .put("id", id)
            .put("method", method)
            .put("params", params)
        val encoded = request.toString()
        if (encoded.length > maxMessageChars) {
            throw McpProtocolException(-32600, "MCP request exceeds size limit")
        }
        transport.send(encoded)
        val raw = transport.receive()
        if (raw.length > maxMessageChars) {
            throw McpProtocolException(-32600, "MCP response exceeds size limit")
        }
        val response = try {
            JSONObject(raw)
        } catch (_: JSONException) {
            throw McpProtocolException(-32700, "Invalid JSON-RPC response")
        }
        if (response.optString("jsonrpc") != JSON_RPC_VERSION ||
            response.optLong("id", Long.MIN_VALUE) != id) {
            throw McpProtocolException(-32600, "Mismatched JSON-RPC response")
        }
        val error = response.optJSONObject("error")
        if (error != null) {
            throw McpProtocolException(
                error.optInt("code", -32603),
                error.optString("message").take(512).ifBlank { "MCP request failed" }
            )
        }
        return response.optJSONObject("result")
            ?: throw McpProtocolException(-32600, "Missing JSON-RPC result")
    }

    private fun requireReady() {
        check(currentState == McpConnectionState.READY) { "MCP session is not ready" }
    }

    private companion object {
        const val JSON_RPC_VERSION = "2.0"
        const val SUPPORTED_PROTOCOL_VERSION = "2025-03-26"
        const val DEFAULT_MAX_MESSAGE_CHARS = 256 * 1024
        const val MAX_TOOLS = 256
        const val MAX_CONTENT_BLOCKS = 128
    }
}
