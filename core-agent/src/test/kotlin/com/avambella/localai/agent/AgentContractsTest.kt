package com.avambella.localai.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun rejectsUnknownSkillMetadata() {
        val source = "---\\nname: Unsafe\\ndescription: Example\\nexecute: true\\n---\\nDo something."
            .replace("\\n", "\n")
        assertThrows(IllegalArgumentException::class.java) {
            SkillManifestParser.parse("unsafe", source)
        }
    }
}
