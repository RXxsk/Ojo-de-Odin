package com.avambella.localai.mcp

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonRpcMcpSessionTest {
    private class FakeTransport(
        private val responses: ArrayDeque<String>
    ) : McpTransport {
        val sent = mutableListOf<String>()
        var connected = false
        var closed = false

        override suspend fun connect(config: McpServerConfig) { connected = true }
        override suspend fun send(message: String) { sent += message }
        override suspend fun receive(): String = responses.removeFirst()
        override suspend fun close() { closed = true }
    }

    @Test
    fun initializeListsToolsAndCallsTool() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(
            """{"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2025-03-26","serverInfo":{"name":"Test MCP","version":"1.0"},"capabilities":{"tools":{}}}}""",
            """{"jsonrpc":"2.0","id":2,"result":{"tools":[{"name":"echo","description":"Echo input","inputSchema":{"type":"object"}}]}}""",
            """{"jsonrpc":"2.0","id":3,"result":{"content":[{"type":"text","text":"hello"}],"isError":false}}"""
        )))
        val session = JsonRpcMcpSession(
            McpServerConfig("test", "Test", "http://127.0.0.1:8080/mcp"),
            transport
        )

        session.connect()
        assertEquals(McpConnectionState.INITIALIZING, session.state)
        val server = session.initialize()
        assertEquals("Test MCP", server.name)
        assertEquals(McpConnectionState.READY, session.state)

        val tools = session.listTools()
        assertEquals(1, tools.size)
        assertEquals("echo", tools.single().name)

        val result = session.callTool(McpToolCall("echo", """{"text":"hello"}"""))
        assertFalse(result.isError)
        assertEquals("hello", result.content.single().text)
        assertEquals("notifications/initialized", org.json.JSONObject(transport.sent[1]).getString("method"))

        session.close()
        assertTrue(transport.closed)
        assertEquals(McpConnectionState.DISCONNECTED, session.state)
    }

    @Test
    fun initializeRejectsUnsupportedProtocolVersion() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(
            """{"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"1900-01-01","serverInfo":{"name":"Test","version":"1"}}}"""
        )))
        val session = JsonRpcMcpSession(
            McpServerConfig("test", "Test", "http://127.0.0.1/mcp"), transport
        )
        session.connect()
        assertThrows(McpProtocolException::class.java) {
            runBlocking { session.initialize() }
        }
        assertEquals(McpConnectionState.FAILED, session.state)
    }

    @Test
    fun rejectsMismatchedJsonRpcId() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(
            """{"jsonrpc":"2.0","id":99,"result":{"protocolVersion":"2025-03-26","serverInfo":{"name":"Test","version":"1"}}}"""
        )))
        val session = JsonRpcMcpSession(
            McpServerConfig("test", "Test", "http://127.0.0.1/mcp"), transport
        )
        session.connect()
        assertThrows(McpProtocolException::class.java) {
            runBlocking { session.initialize() }
        }
    }

    @Test
    fun toolCallRequiresJsonObjectArguments() = runBlocking {
        val transport = FakeTransport(ArrayDeque(emptyList()))
        val session = JsonRpcMcpSession(
            McpServerConfig("test", "Test", "http://127.0.0.1/mcp"), transport
        )
        session.connect()
        // Initialize with a valid response before exercising tools/call validation.
        transport.responses.add("""{"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2025-03-26","serverInfo":{"name":"Test","version":"1"}}}""")
        session.initialize()
        assertThrows(McpProtocolException::class.java) {
            runBlocking { session.callTool(McpToolCall("echo", "not-json")) }
        }
    }
}
