package com.avambella.localai.app.agent

import com.avambella.localai.agent.ToolDescriptor
import com.avambella.localai.agent.ToolHandler
import com.avambella.localai.agent.ToolRegistry
import com.avambella.localai.mcp.McpConnectionState
import com.avambella.localai.mcp.McpServerConfig
import com.avambella.localai.mcp.McpSession
import com.avambella.localai.mcp.McpToolCall
import com.avambella.localai.mcp.McpToolDefinition
import com.avambella.localai.mcp.McpToolIdentity
import com.avambella.localai.mcp.McpInputSchemaValidator
import org.json.JSONArray
import org.json.JSONObject

/**
 * Converts tools discovered from one ready MCP session into the agent's permission-gated registry.
 * No MCP tool is executed here; ToolDispatcher remains the only execution gate.
 */
object McpToolRegistryFactory {
    fun create(server: McpServerConfig, session: McpSession, tools: List<McpToolDefinition>): ToolRegistry {
        require(server.enabled) { "MCP server is disabled" }
        require(session.state == McpConnectionState.READY) { "MCP session is not ready" }
        val handlers = LinkedHashMap<ToolDescriptor, ToolHandler>()
        val seenNames = HashSet<String>()

        tools.forEach { tool ->
            require(seenNames.add(tool.name)) { "Duplicate MCP tool name: ${tool.name}" }
            val toolId = McpToolIdentity.permissionId(server.id, tool.name)
            val descriptor = ToolDescriptor(
                id = toolId,
                description = "MCP ${server.name}: ${tool.description}",
                requiresNetwork = true,
                modifiesData = true
            )
            handlers[descriptor] = ToolHandler { arguments ->
                McpInputSchemaValidator.validate(tool.inputSchemaJson, arguments)
                val result = session.callTool(McpToolCall(tool.name, arguments))
                if (result.isError) throw IllegalStateException("MCP tool reported an error")
                val blocks = JSONArray()
                result.content.forEach { block ->
                    val item = JSONObject().put("type", block.type)
                    block.text?.let { item.put("text", it) }
                    block.mimeType?.let { item.put("mimeType", it) }
                    block.data?.let { item.put("data", it) }
                    blocks.put(item)
                }
                JSONObject().put("content", blocks).toString()
            }
        }
        return ToolRegistry(handlers)
    }
}
