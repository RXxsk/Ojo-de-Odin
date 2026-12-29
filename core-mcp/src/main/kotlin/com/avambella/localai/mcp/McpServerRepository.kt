package com.avambella.localai.mcp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stores MCP endpoint metadata only. Authentication material is intentionally not
 * accepted here; secrets must be supplied through a dedicated encrypted vault flow.
 */
class McpServerRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "odin_mcp_servers_v1",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun list(): List<McpServerConfig> {
        val raw = preferences.getString(KEY_SERVERS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    runCatching { decode(array.getJSONObject(index)) }
                        .getOrNull()?.let(::add)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun get(id: String): McpServerConfig? = list().firstOrNull { it.id == id }

    @Synchronized
    fun save(server: McpServerConfig) {
        validate(server)
        val servers = list().filterNot { it.id == server.id } + server
        val encoded = JSONArray().apply { servers.forEach { put(encode(it)) } }.toString()
        check(preferences.edit().putString(KEY_SERVERS, encoded).commit()) {
            "Unable to persist MCP server configuration"
        }
    }

    @Synchronized
    fun delete(id: String): Boolean {
        if (!ID_PATTERN.matches(id)) return false
        val current = list()
        if (current.none { it.id == id }) return false
        val encoded = JSONArray().apply {
            current.filterNot { it.id == id }.forEach { put(encode(it)) }
        }.toString()
        return preferences.edit().putString(KEY_SERVERS, encoded).commit()
    }

    private fun validate(server: McpServerConfig) {
        require(ID_PATTERN.matches(server.id)) { "Invalid MCP server id" }
        require(server.name.isNotBlank() && server.name.length <= 120) { "Invalid MCP server name" }
        require(server.endpoint.length <= 2048) { "MCP endpoint is too long" }
        val uri = try { java.net.URI(server.endpoint.trim()) } catch (_: Exception) {
            throw IllegalArgumentException("MCP endpoint is invalid")
        }
        require(uri.host?.isNotBlank() == true && uri.userInfo == null &&
            uri.query == null && uri.fragment == null) {
            "MCP endpoint must not contain credentials, query, or fragment"
        }
        val host = uri.host.orEmpty().removePrefix("[").removeSuffix("]").lowercase()
        require(uri.scheme.equals("https", true) ||
            (uri.scheme.equals("http", true) &&
                (host == "localhost" || host == "127.0.0.1" || host == "::1"))) {
            "MCP endpoints must use HTTPS (HTTP is allowed only on loopback)"
        }
    }

    private fun encode(server: McpServerConfig) = JSONObject().apply {
        put("id", server.id)
        put("name", server.name)
        put("endpoint", server.endpoint)
        put("enabled", server.enabled)
        put("connectTimeoutMs", server.connectTimeoutMs)
        put("requestTimeoutMs", server.requestTimeoutMs)
    }

    private fun decode(json: JSONObject) = McpServerConfig(
        id = json.getString("id"),
        name = json.getString("name"),
        endpoint = json.getString("endpoint"),
        enabled = json.optBoolean("enabled", true),
        connectTimeoutMs = json.optInt("connectTimeoutMs", 15_000),
        requestTimeoutMs = json.optInt("requestTimeoutMs", 30_000)
    ).also(::validate)

    private companion object {
        const val KEY_SERVERS = "servers_json"
        val ID_PATTERN = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}$")
    }
}
