package com.avambella.localai.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Test

class AgentContractsTest {
    @Test
    fun parsesSlashCommandAndArguments() {
        val parsed = SlashCommandParser.parse("/models local")
        assertEquals("models", parsed?.name)
        assertEquals("local", parsed?.arguments)
    }

    @Test
    fun rejectsOrdinaryTextAndMalformedCommands() {
        assertNull(SlashCommandParser.parse("hello"))
        assertNull(SlashCommandParser.parse("//models"))
        assertNull(SlashCommandParser.parse("/bad?command"))
    }

    @Test
    fun deniesToolsWithoutExplicitPolicy() {
        val policy = ToolPermissionPolicy(emptyList())
        assertEquals(PermissionEffect.DENY, policy.evaluate("filesystem.write"))
    }

    @Test
    fun askIsNotConvertedToAllow() {
        val policy = ToolPermissionPolicy(listOf(ToolPermission("network.fetch", PermissionEffect.ASK)))
        assertEquals(PermissionEffect.ASK, policy.evaluate("network.fetch"))
    }

    @Test
    fun permissionCodecDefaultsMalformedValuesToDeny() {
        assertEquals(PermissionEffect.DENY, ToolPermissionCodec.decode(null))
        assertEquals(PermissionEffect.DENY, ToolPermissionCodec.decode("UNKNOWN"))
        assertEquals(PermissionEffect.ALLOW, ToolPermissionCodec.decode("ALLOW"))
    }

    @Test
    fun permissionCodecRejectsUnsafeToolIdentifiers() {
        assertEquals(true, ToolPermissionCodec.isValidToolId("network.fetch"))
        assertEquals(true, ToolPermissionCodec.isValidToolId("mcp:filesystem/read"))
        assertEquals(false, ToolPermissionCodec.isValidToolId("../secret"))
        assertEquals(false, ToolPermissionCodec.isValidToolId(""))
        assertEquals(false, ToolPermissionCodec.isValidToolId("tool with spaces"))
    }

    @Test
    fun parsesSafeSkillManifest() {
        val source = "---\\nname: Summarizer\\ndescription: Summarizes supplied text\\n---\\nUse only the text supplied by the user."
            .replace("\\n", "\n")
        val parsed = SkillManifestParser.parse("summarizer", source)
        assertEquals("Summarizer", parsed.name)
        assertEquals("Summarizes supplied text", parsed.description)
        assertEquals("Use only the text supplied by the user.", parsed.instructions)
    }

    @Test
    fun parsesCrLfSkillManifestAndQuotedScalars() {
        val source = "---\\r\\nname: \"Research Helper\"\\r\\ndescription: 'Summarizes trusted sources'\\r\\n---\\r\\nCompare claims and cite uncertainty."
            .replace("\\r", "\r")
            .replace("\\n", "\n")
        val parsed = SkillManifestParser.parse("research-helper", source)
        assertEquals("Research Helper", parsed.name)
        assertEquals("Summarizes trusted sources", parsed.description)
        assertEquals("Compare claims and cite uncertainty.", parsed.instructions)
    }

    @Test
    fun rejectsDuplicateSkillMetadataAndEmptyInstructions() {
        val duplicate = "---\\nname: One\\nname: Two\\ndescription: Example\\n---\\nBody"
            .replace("\\n", "\n")
        assertThrows(IllegalArgumentException::class.java) {
            SkillManifestParser.parse("duplicate", duplicate)
        }
        val emptyBody = "---\\nname: Empty\\ndescription: No instructions\\n---\\n"
            .replace("\\n", "\n")
        assertThrows(IllegalArgumentException::class.java) {
            SkillManifestParser.parse("empty", emptyBody)
        }
    }

    @Test
    fun rejectsOversizedSkillAndInvalidSkillIdentifiers() {
        val source = "---\\nname: Large\\ndescription: Too large\\n---\\n" +
            "x".repeat(SkillManifestParser.MAX_FILE_CHARS)
        assertThrows(IllegalArgumentException::class.java) {
            SkillManifestParser.parse("large", source)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SkillManifestParser.parse("../escape", "---\\nname: Bad\\ndescription: Invalid id\\n---\\nBody"
                .replace("\\n", "\n"))
        }
    }

    @Test
    fun slashParserHandlesWhitespaceAndRejectsInvalidNames() {
        val parsed = SlashCommandParser.parse("  /models\\tlocal")
        assertEquals("models", parsed?.name)
        assertEquals("local", parsed?.arguments)
        assertNull(SlashCommandParser.parse("/"))
        assertNull(SlashCommandParser.parse("/UpperCase"))
        assertNull(SlashCommandParser.parse("/bad?name"))
    }

    @Test
    fun rejectsUnknownSkillMetadata() {
        val source = "---\\nname: Unsafe\\ndescription: Example\\nexecute: true\\n---\\nDo something."
            .replace("\\n", "\n")
        assertThrows(IllegalArgumentException::class.java) {
            SkillManifestParser.parse("unsafe", source)
        }
    }
    @Test
    fun authorizationGateFailsClosedForMissingPermission() {
        val tool = ToolDescriptor("filesystem.read", "Read a file")
        assertEquals(
            ToolAuthorization.DENIED,
            ToolAuthorizationGate.evaluate(tool, ToolPermissionPolicy(emptyList()))
        )
    }

    @Test
    fun authorizationGateKeepsAskSeparateFromAllow() {
        val tool = ToolDescriptor("network.fetch", "Fetch a URL", requiresNetwork = true)
        val policy = ToolPermissionPolicy(listOf(ToolPermission(tool.id, PermissionEffect.ASK)))
        assertEquals(ToolAuthorization.APPROVAL_REQUIRED, ToolAuthorizationGate.evaluate(tool, policy))
    }

    @Test
    fun authorizationGateAllowsOnlyExplicitAllow() {
        val tool = ToolDescriptor("filesystem.read", "Read a file")
        val policy = ToolPermissionPolicy(listOf(ToolPermission(tool.id, PermissionEffect.ALLOW)))
        assertEquals(ToolAuthorization.ALLOWED, ToolAuthorizationGate.evaluate(tool, policy))
    }

    @Test
    fun authorizationGateRejectsMalformedToolId() {
        val tool = ToolDescriptor("../secret", "Invalid identifier")
        val policy = ToolPermissionPolicy(listOf(ToolPermission(tool.id, PermissionEffect.ALLOW)))
        assertEquals(ToolAuthorization.DENIED, ToolAuthorizationGate.evaluate(tool, policy))
    }

    @Test
    fun dispatcherDoesNotRunUnregisteredTools() = runBlocking {
        var executed = false
        val registry = ToolRegistry(emptyMap())
        val dispatcher = ToolDispatcher(registry)
        val result = dispatcher.execute(
            "filesystem.read",
            "{}",
            ToolPermissionPolicy(listOf(ToolPermission("filesystem.read", PermissionEffect.ALLOW)))
        )
        assertEquals(ToolExecutionResult.Rejected(ToolRejection.NOT_REGISTERED), result)
        assertEquals(false, executed)
    }

    @Test
    fun dispatcherRequiresExplicitAllowAndDoesNotRunAsk() = runBlocking {
        var executions = 0
        val descriptor = ToolDescriptor("network.fetch", "Fetch remote content", requiresNetwork = true)
        val registry = ToolRegistry(mapOf(descriptor to ToolHandler {
            executions++
            "ok"
        }))
        val dispatcher = ToolDispatcher(registry)
        val ask = dispatcher.execute(
            descriptor.id, "{}", ToolPermissionPolicy(listOf(ToolPermission(descriptor.id, PermissionEffect.ASK)))
        )
        assertEquals(ToolExecutionResult.Rejected(ToolRejection.APPROVAL_REQUIRED), ask)
        assertEquals(0, executions)
        val denied = dispatcher.execute(descriptor.id, "{}", ToolPermissionPolicy(emptyList()))
        assertEquals(ToolExecutionResult.Rejected(ToolRejection.PERMISSION_DENIED), denied)
        assertEquals(0, executions)
    }

    @Test
    fun dispatcherExecutesOnlyExplicitlyAllowedRegisteredTool() = runBlocking {
        var received = ""
        val descriptor = ToolDescriptor("filesystem.read", "Read a user-approved file")
        val dispatcher = ToolDispatcher(
            ToolRegistry(mapOf(descriptor to ToolHandler { args -> received = args; "file contents" }))
        )
        val result = dispatcher.execute(
            descriptor.id, """{"path":"notes.txt"}""",
            ToolPermissionPolicy(listOf(ToolPermission(descriptor.id, PermissionEffect.ALLOW)))
        )
        assertEquals(ToolExecutionResult.Completed("file contents"), result)
        assertEquals("""{"path":"notes.txt"}""", received)
    }

    @Test
    fun dispatcherRejectsOversizedInputBeforeExecution() = runBlocking {
        var executions = 0
        val descriptor = ToolDescriptor("filesystem.read", "Read a file")
        val dispatcher = ToolDispatcher(
            ToolRegistry(mapOf(descriptor to ToolHandler { executions++; "ok" })),
            maxInputChars = 3
        )
        val result = dispatcher.execute(
            descriptor.id, "1234",
            ToolPermissionPolicy(listOf(ToolPermission(descriptor.id, PermissionEffect.ALLOW)))
        )
        assertEquals(ToolExecutionResult.Rejected(ToolRejection.INPUT_TOO_LARGE), result)
        assertEquals(0, executions)
    }

    @Test
    fun registryRejectsInvalidAndDuplicateToolIds() {
        assertThrows(IllegalArgumentException::class.java) {
            ToolRegistry(mapOf(ToolDescriptor("../bad", "Bad") to ToolHandler { "never" }))
        }
        val first = ToolDescriptor("filesystem.read", "Read")
        val second = ToolDescriptor("filesystem.read", "Read again")
        assertThrows(IllegalArgumentException::class.java) {
            ToolRegistry(linkedMapOf(first to ToolHandler { "one" }, second to ToolHandler { "two" }))
        }
    }


    @Test
    fun providerToolContractsBoundNamesDescriptionsAndSchemas() {
        val tool = ProviderTool("lookup_weather", "Look up weather", """{"type":"object"}""")
        assertEquals("lookup_weather", tool.name)
        assertThrows(IllegalArgumentException::class.java) {
            ProviderTool("invalid name", "Description", """{"type":"object"}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProviderTool("lookup", " ", """{"type":"object"}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProviderToolCall("", "lookup", "{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProviderToolCall("call-1", "lookup", "x".repeat(64 * 1024 + 1))
        }
    }

}
