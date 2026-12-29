package com.avambella.localai.app.agent

import android.content.Context
import com.avambella.localai.agent.ProviderTool
import com.avambella.localai.agent.ToolDispatcher
import com.avambella.localai.agent.ToolExecutionResult
import com.avambella.localai.agent.ToolPermissionStore
import com.avambella.localai.agent.ToolPermissionPolicy
import com.avambella.localai.agent.ToolPermission
import com.avambella.localai.agent.PermissionEffect
import com.avambella.localai.mcp.HttpMcpTransport
import com.avambella.localai.mcp.McpClientInfo
import com.avambella.localai.mcp.McpConnectionState
import com.avambella.localai.mcp.McpServerConfig
import com.avambella.localai.mcp.McpServerRepository
import com.avambella.localai.mcp.McpToolDefinition
import com.avambella.localai.mcp.JsonRpcMcpSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

data class McpConnectedServer(
    val config: McpServerConfig,
    val serverName: String,
    val serverVersion: String,
    val toolIds: List<String>
)

/**
 * Owns MCP connection lifetimes and routes every discovered tool through the
 * permission-gated dispatcher. The policy is read immediately before each call.
 */
class McpClientManager(context: Context) {
    private val repository = McpServerRepository(context.applicationContext)
    private val permissionStore = ToolPermissionStore(context.applicationContext)
    private val connectMutex = Mutex()
    private val sessions = ConcurrentHashMap<String, JsonRpcMcpSession>()
    private val dispatchers = ConcurrentHashMap<String, ToolDispatcher>()
    private val connectedToolIds = ConcurrentHashMap<String, List<String>>()
    private val connectedTools = ConcurrentHashMap<String, List<McpToolDefinition>>()

    fun listServers(): List<McpServerConfig> = repository.list()

    fun saveServer(config: McpServerConfig) = repository.save(config)

    fun deleteServer(id: String): Boolean {
        check(!sessions.containsKey(id)) { "Disconnect the MCP server before deleting it" }
        return repository.delete(id)
    }

    suspend fun connect(serverId: String): McpConnectedServer = connectMutex.withLock {
        check(!sessions.containsKey(serverId)) { "MCP server is already connected" }
        val config = repository.get(serverId) ?: throw IllegalArgumentException("MCP server not found")
        check(config.enabled) { "MCP server is disabled" }

        val session = JsonRpcMcpSession(config, HttpMcpTransport())
        try {
            session.connect()
            val info = session.initialize(McpClientInfo())
            val tools = session.listTools()
            val registry = McpToolRegistryFactory.create(config, session, tools)
            val dispatcher = ToolDispatcher(registry)
            sessions[serverId] = session
            dispatchers[serverId] = dispatcher
            val toolIds = registry.descriptors().map { it.id }
            connectedToolIds[serverId] = toolIds
            connectedTools[serverId] = tools
            McpConnectedServer(
                config = config,
                serverName = info.name,
                serverVersion = info.version,
                toolIds = toolIds
            )
        } catch (error: Exception) {
            runCatching { session.close() }
            throw error
        }
    }

    suspend fun disconnect(serverId: String) = connectMutex.withLock {
        dispatchers.remove(serverId)
        connectedToolIds.remove(serverId)
        connectedTools.remove(serverId)
        sessions.remove(serverId)?.close()
        Unit
    }

    fun connectedServers(): Set<String> =
        sessions.filterValues { it.state == McpConnectionState.READY }.keys.toSet()

    fun availableToolIds(serverId: String): List<String> =
        connectedToolIds[serverId].orEmpty()

    /** Returns provider-compatible schemas for currently connected MCP tools. */
    fun providerTools(): List<ProviderTool> = connectedTools.entries
        .filter { sessions[it.key]?.state == McpConnectionState.READY }
        .flatMap { (serverId, tools) ->
            tools.map { tool ->
                ProviderTool(
                    name = providerToolName(serverId, tool.name),
                    description = "MCP $serverId: ${tool.description}".take(8_192),
                    parametersJson = tool.inputSchemaJson
                )
            }
        }
        .take(32)

    /** Maps a provider function name back to its registered MCP tool and enforces saved permission. */
    suspend fun executeProviderTool(providerName: String, argumentsJson: String): ToolExecutionResult {
        if (!providerName.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}$"))) {
            return ToolExecutionResult.Rejected(com.avambella.localai.agent.ToolRejection.NOT_REGISTERED)
        }
        if (providerTools().none { it.name == providerName }) {
            return ToolExecutionResult.Rejected(com.avambella.localai.agent.ToolRejection.NOT_REGISTERED)
        }
        val match = connectedTools.entries.asSequence()
            .filter { sessions[it.key]?.state == McpConnectionState.READY }
            .flatMap { (serverId, tools) -> tools.asSequence().map { serverId to it } }
            .firstOrNull { (serverId, tool) -> providerToolName(serverId, tool.name) == providerName }
            ?: return ToolExecutionResult.Rejected(com.avambella.localai.agent.ToolRejection.NOT_REGISTERED)
        val (serverId, tool) = match
        return execute("mcp:$serverId/${tool.name}", argumentsJson)
    }

    /**
     * Executes an exposed tool. ASK prompts for this invocation only; approval is never
     * persisted as ALLOW, and the dispatcher rechecks the registered descriptor and limits.
     */
    suspend fun executeProviderToolWithApproval(
        providerName: String,
        argumentsJson: String,
        requestApproval: suspend (toolId: String, description: String, arguments: String) -> Boolean
    ): ToolExecutionResult {
        if (!providerName.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}$")) ||
            providerTools().none { it.name == providerName }) {
            return ToolExecutionResult.Rejected(com.avambella.localai.agent.ToolRejection.NOT_REGISTERED)
        }
        val match = connectedTools.entries.asSequence()
            .filter { sessions[it.key]?.state == McpConnectionState.READY }
            .flatMap { (serverId, tools) -> tools.asSequence().map { serverId to it } }
            .firstOrNull { (serverId, tool) -> providerToolName(serverId, tool.name) == providerName }
            ?: return ToolExecutionResult.Rejected(com.avambella.localai.agent.ToolRejection.NOT_REGISTERED)
        val (serverId, tool) = match
        val toolId = "mcp:$serverId/${tool.name}"
        // Pin the exact live connection and registry before showing the approval prompt.
        // A disconnect/reconnect while the dialog is open must not inherit this approval.
        val approvedSession = sessions[serverId]
            ?: return ToolExecutionResult.Rejected(com.avambella.localai.agent.ToolRejection.NOT_REGISTERED)
        val approvedDispatcher = dispatchers[serverId]
            ?: return ToolExecutionResult.Rejected(com.avambella.localai.agent.ToolRejection.NOT_REGISTERED)
        val current = approvedDispatcher.execute(toolId, argumentsJson, permissionStore.policy())
        if (current !is ToolExecutionResult.Rejected ||
            current.reason != com.avambella.localai.agent.ToolRejection.APPROVAL_REQUIRED) return current

        if (!requestApproval(toolId, tool.description, argumentsJson)) {
            return ToolExecutionResult.Rejected(com.avambella.localai.agent.ToolRejection.PERMISSION_DENIED)
        }
        if (sessions[serverId] !== approvedSession ||
            dispatchers[serverId] !== approvedDispatcher ||
            approvedSession.state != McpConnectionState.READY) {
            return ToolExecutionResult.Rejected(com.avambella.localai.agent.ToolRejection.NOT_REGISTERED)
        }
        // Re-read persistent policy after the prompt: a concurrent DENY must win.
        when (permissionStore.get(toolId)) {
            PermissionEffect.DENY -> return ToolExecutionResult.Rejected(
                com.avambella.localai.agent.ToolRejection.PERMISSION_DENIED
            )
            PermissionEffect.ALLOW -> return approvedDispatcher.execute(
                toolId, argumentsJson, permissionStore.policy()
            )
            PermissionEffect.ASK -> Unit
        }
        // One-shot ALLOW exists only in this call; persistent ASK remains unchanged.
        return approvedDispatcher.execute(
            toolId,
            argumentsJson,
            ToolPermissionPolicy(listOf(ToolPermission(toolId, PermissionEffect.ALLOW)))
        )
    }

    private fun providerToolName(serverId: String, toolName: String): String {
        val raw = "mcp_${serverId}_${toolName}"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .take(6)
            .joinToString("") { "%02x".format(it) }
        val readable = raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(51)
        return "${readable}_${digest}"
    }

    fun setToolPermission(toolId: String, effect: PermissionEffect) {
        require(toolId.startsWith("mcp:") && toolId.substringBefore('/').removePrefix("mcp:").isNotBlank()) {
            "Invalid MCP tool identifier"
        }
        require(sessions.containsKey(toolId.substringBefore('/').removePrefix("mcp:"))) {
            "Connect the MCP server before changing its tool permissions"
        }
        permissionStore.set(toolId, effect)
    }

    fun getToolPermission(toolId: String): PermissionEffect = permissionStore.get(toolId)

    suspend fun execute(toolId: String, argumentsJson: String): ToolExecutionResult {
        val serverId = toolId.substringBefore('/', missingDelimiterValue = "")
            .removePrefix("mcp:")
        if (serverId.isBlank() || !toolId.startsWith("mcp:")) {
            return ToolExecutionResult.Rejected(
                com.avambella.localai.agent.ToolRejection.NOT_REGISTERED
            )
        }
        val dispatcher = dispatchers[serverId]
            ?: return ToolExecutionResult.Rejected(
                com.avambella.localai.agent.ToolRejection.NOT_REGISTERED
            )
        // Read the latest persisted decision for every invocation; never cache ALLOW.
        return dispatcher.execute(toolId, argumentsJson, permissionStore.policy())
    }

    suspend fun disconnectAll() = connectMutex.withLock {
        val active = sessions.values.toList()
        sessions.clear()
        dispatchers.clear()
        connectedToolIds.clear()
        connectedTools.clear()
        active.forEach { session -> runCatching { session.close() } }
    }
}
