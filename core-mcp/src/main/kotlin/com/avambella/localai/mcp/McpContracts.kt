package com.avambella.localai.mcp

/**
 * Platform-neutral contracts for the Model Context Protocol client layer.
 * Network transports and JSON-RPC encoding are deliberately separate from these models.
 */

/** Shared endpoint policy used by persistence and transport configuration. */
object McpEndpointPolicy {
    fun validate(endpoint: String) {
        require(endpoint.isNotBlank() && endpoint.length <= 2048 && endpoint == endpoint.trim()) {
            "MCP endpoint is invalid"
        }
        val uri = try { java.net.URI(endpoint) } catch (_: Exception) {
            throw IllegalArgumentException("MCP endpoint is invalid")
        }
        require(uri.host?.isNotBlank() == true && uri.userInfo == null &&
            uri.query == null && uri.fragment == null &&
            (uri.port == -1 || uri.port in 1..65535)) {
            "MCP endpoint must not contain credentials, query, fragment, or an invalid port"
        }
        val host = uri.host.orEmpty().removePrefix("[").removeSuffix("]").lowercase()
        require(uri.scheme.equals("https", true) ||
            (uri.scheme.equals("http", true) &&
                (host == "localhost" || host == "127.0.0.1" || host == "::1"))) {
            "MCP endpoints must use HTTPS (HTTP is allowed only on loopback)"
        }
    }
}


/** Stable, bounded permission identifier for an MCP tool. */
object McpToolIdentity {
    fun permissionId(serverId: String, toolName: String): String {
        require(serverId.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}$")))
        require(toolName.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,127}$")))
        val raw = "$serverId/$toolName"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .take(12)
            .joinToString("") { "%02x".format(it) }
        val readableServer = serverId.take(24)
        val readableTool = toolName.take(48)
        return "mcp:$readableServer/$readableTool-$digest"
    }
}

data class McpServerConfig(
    val id: String,
    val name: String,
    val endpoint: String,
    val enabled: Boolean = true,
    val connectTimeoutMs: Int = 15_000,
    val requestTimeoutMs: Int = 30_000
) {
    init {
        require(id.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}$"))) {
            "Invalid MCP server identifier"
        }
        require(name.isNotBlank() && name.length <= 120) { "Invalid MCP server name" }
        McpEndpointPolicy.validate(endpoint)
        require(connectTimeoutMs in 1_000..120_000) { "Invalid MCP connect timeout" }
        require(requestTimeoutMs in 1_000..300_000) { "Invalid MCP request timeout" }
    }
}

data class McpClientInfo(
    val name: String = "Ojo de Odin",
    val version: String = "0.2.0"
) {
    init {
        require(name.isNotBlank() && name.length <= 120)
        require(version.isNotBlank() && version.length <= 64)
    }
}

data class McpServerInfo(
    val name: String,
    val version: String
)

data class McpToolDefinition(
    val name: String,
    val description: String,
    /** JSON Schema object encoded as JSON text; parsing/validation is transport-adapter work. */
    val inputSchemaJson: String
) {
    init {
        require(name.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,127}$"))) {
            "Invalid MCP tool name"
        }
        require(description.isNotBlank() && description.length <= 8_192) {
            "Invalid MCP tool description"
        }
        require(inputSchemaJson.isNotBlank() && inputSchemaJson.length <= 64 * 1024) {
            "Invalid MCP input schema"
        }
    }
}

data class McpToolCall(
    val name: String,
    /** JSON object encoded as text. The server-side schema must validate this payload. */
    val argumentsJson: String
) {
    init {
        require(name.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,127}$")))
        require(argumentsJson.length <= 64 * 1024)
    }
}

data class McpContentBlock(
    val type: String,
    val text: String? = null,
    val mimeType: String? = null,
    val data: String? = null
)

data class McpToolCallResult(
    val content: List<McpContentBlock>,
    val isError: Boolean = false
)

enum class McpConnectionState {
    DISCONNECTED,
    CONNECTING,
    INITIALIZING,
    READY,
    CLOSING,
    FAILED
}

/** A transport implementation must enforce its own framing, TLS and response-size limits. */
interface McpTransport {
    suspend fun connect(config: McpServerConfig)
    suspend fun send(message: String)
    suspend fun receive(): String
    suspend fun close()
}

/** Protocol operations exposed by a connected MCP session. */
interface McpSession {
    val state: McpConnectionState
    val serverInfo: McpServerInfo?

    suspend fun initialize(clientInfo: McpClientInfo = McpClientInfo()): McpServerInfo
    suspend fun listTools(): List<McpToolDefinition>
    suspend fun callTool(call: McpToolCall): McpToolCallResult
    suspend fun close()
}

class McpProtocolException(
    val code: Int,
    message: String
) : Exception(message)
