package com.avambella.localai.app.agent

import android.content.Context
import com.avambella.localai.agent.ToolDispatcher
import com.avambella.localai.agent.ToolExecutionResult
import com.avambella.localai.agent.ToolPermissionStore
import com.avambella.localai.agent.PermissionEffect
import com.avambella.localai.mcp.HttpMcpTransport
import com.avambella.localai.mcp.McpClientInfo
import com.avambella.localai.mcp.McpConnectionState
import com.avambella.localai.mcp.McpServerConfig
import com.avambella.localai.mcp.McpServerRepository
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
        sessions.remove(serverId)?.close()
        Unit
    }

    fun connectedServers(): Set<String> =
        sessions.filterValues { it.state == McpConnectionState.READY }.keys.toSet()

    fun availableToolIds(serverId: String): List<String> =
        connectedToolIds[serverId].orEmpty()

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
        active.forEach { session -> runCatching { session.close() } }
    }
}
