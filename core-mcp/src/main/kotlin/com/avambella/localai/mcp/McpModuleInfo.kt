package com.avambella.localai.mcp

data class McpModuleInfo(val name: String, val version: String, val enabledInOfflineMode: Boolean, val requiresNetwork: Boolean)

object CoreMcpModules {
    val registry = listOf(McpModuleInfo("local-tools", "0.1.0", true, false), McpModuleInfo("remote-connectors", "0.1.0", false, true))
}
