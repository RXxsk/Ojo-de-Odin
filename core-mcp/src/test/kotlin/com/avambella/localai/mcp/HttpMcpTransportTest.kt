package com.avambella.localai.mcp

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Test

class HttpMcpTransportTest {
    @Test
    fun rejectsInsecureNonLoopbackEndpoints() {
        val transport = HttpMcpTransport()
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                transport.connect(McpServerConfig("remote", "Remote", "http://example.com/mcp"))
            }
        }
    }

    @Test
    fun rejectsEndpointsContainingCredentials() {
        val transport = HttpMcpTransport()
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                transport.connect(McpServerConfig("remote", "Remote", "https://user:pass@example.com/mcp"))
            }
        }
    }

    @Test
    fun acceptsHttpsAndLoopbackHttpEndpoints() = runBlocking {
        HttpMcpTransport().connect(
            McpServerConfig("secure", "Secure", "https://mcp.example.com/rpc")
        )
        val local = HttpMcpTransport()
        local.connect(McpServerConfig("local", "Local", "http://127.0.0.1:8080/mcp"))
        local.close()
    }

    @Test
    fun acceptsIpv6LoopbackHttpEndpoint() = runBlocking {
        val local = HttpMcpTransport()
        local.connect(McpServerConfig("ipv6", "IPv6 local", "http://[::1]:8080/mcp"))
        local.close()
    }

    @Test
    fun rejectsEndpointQueryAndFragment() {
        val transport = HttpMcpTransport()
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                transport.connect(McpServerConfig("query", "Query", "https://mcp.example.com/mcp?token=hidden"))
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                transport.connect(McpServerConfig("fragment", "Fragment", "https://mcp.example.com/mcp#section"))
            }
        }
    }

    @Test
    fun rejectsInvalidResponseLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            HttpMcpTransport(maxResponseBytes = 10)
        }
    }
}
