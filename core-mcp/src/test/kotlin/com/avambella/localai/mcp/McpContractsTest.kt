package com.avambella.localai.mcp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class McpContractsTest {
    @Test
    fun serverConfigRejectsUnsafeIdentifiersAndInvalidTimeouts() {
        assertThrows(IllegalArgumentException::class.java) {
            McpServerConfig("../outside", "Example", "https://example.com/mcp")
        }
        assertThrows(IllegalArgumentException::class.java) {
            McpServerConfig("example", "Example", "https://example.com/mcp", requestTimeoutMs = 0)
        }
    }

    @Test
    fun serverConfigAcceptsBoundedValidValues() {
        val config = McpServerConfig(
            id = "local-mcp",
            name = "Local MCP",
            endpoint = "http://127.0.0.1:8080/mcp"
        )
        assertEquals("local-mcp", config.id)
        assertEquals(30_000, config.requestTimeoutMs)
    }

    @Test
    fun toolDefinitionRejectsInvalidNamesAndOversizedSchema() {
        assertThrows(IllegalArgumentException::class.java) {
            McpToolDefinition("../read", "Read files", "{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            McpToolDefinition("read_file", "Read files", "x".repeat(64 * 1024 + 1))
        }
    }

    @Test
    fun toolCallBoundsArgumentsAndValidatesName() {
        assertThrows(IllegalArgumentException::class.java) {
            McpToolCall(" ", "{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            McpToolCall("read_file", "x".repeat(64 * 1024 + 1))
        }
    }


    @Test
    fun endpointPolicyAcceptsHttpsAndLoopbackHttpIncludingIpv6() {
        McpEndpointPolicy.validate("https://mcp.example.com/v1")
        McpEndpointPolicy.validate("http://localhost:8080/mcp")
        McpEndpointPolicy.validate("http://127.0.0.1:8080/mcp")
        McpEndpointPolicy.validate("http://[::1]:8080/mcp")
    }

    @Test
    fun endpointPolicyRejectsRemoteHttpCredentialsAndUrlDecorations() {
        val invalid = listOf(
            "http://mcp.example.com/v1",
            "https://user:secret@mcp.example.com/v1",
            "https://mcp.example.com/v1?token=secret",
            "https://mcp.example.com/v1#fragment",
            "https://mcp.example.com:70000/v1",
            " https://mcp.example.com/v1"
        )
        invalid.forEach { endpoint ->
            assertThrows(IllegalArgumentException::class.java) {
                McpEndpointPolicy.validate(endpoint)
            }
        }
    }

    @Test
    fun defaultConnectionStateIsExplicitlyDisconnected() {
        assertEquals(McpConnectionState.DISCONNECTED, McpConnectionState.values().first())
    }
}
