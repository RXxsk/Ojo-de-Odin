package com.avambella.localai.agent

/**
 * Stable, serializable domain contracts for Ojo de Odín's extensible agent runtime.
 * Secrets are represented only by opaque vault references, never by API-key strings.
 */
enum class ProviderProtocol {
    OPENAI_CHAT_COMPLETIONS,
    ANTHROPIC_MESSAGES,
    GOOGLE_GEMINI
}

enum class ProviderAuth {
    BEARER,
    API_KEY_HEADER,
    CUSTOM_HEADER,
    NONE
}

data class ProviderModel(
    val id: String,
    val displayName: String,
    val contextWindow: Int? = null,
    val maxOutputTokens: Int? = null,
    val supportsStreaming: Boolean = true,
    val supportsTools: Boolean = false
)

data class ApiProvider(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val protocol: ProviderProtocol,
    val auth: ProviderAuth,
    val credentialRef: String? = null,
    val models: List<ProviderModel> = emptyList(),
    val enabled: Boolean = true
)

data class SkillDescriptor(
    val id: String,
    val name: String,
    val description: String,
    val source: SkillSource,
    val enabled: Boolean = true
)

enum class SkillSource { BUILT_IN, IMPORTED }

enum class PermissionEffect { ALLOW, ASK, DENY }

data class ToolPermission(
    val toolId: String,
    val effect: PermissionEffect
)

data class ToolDescriptor(
    val id: String,
    val description: String,
    val requiresNetwork: Boolean = false,
    val modifiesData: Boolean = false
)

/** Provider-neutral function schema; execution remains in the permission-gated agent runtime. */
data class ProviderTool(val name: String, val description: String, val parametersJson: String) {
    init {
        require(name.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}$")))
        require(description.isNotBlank() && description.length <= 8_192)
        require(parametersJson.isNotBlank() && parametersJson.length <= 64 * 1024)
    }
}

data class ProviderToolCall(val id: String, val name: String, val argumentsJson: String) {
    init {
        require(id.isNotBlank() && id.length <= 256)
        require(name.isNotBlank() && name.length <= 64)
        require(argumentsJson.length <= 64 * 1024)
    }
}

data class SlashCommand(
    val name: String,
    val description: String,
    val usage: String = "",
    val enabled: Boolean = false
)

data class ParsedSlashCommand(
    val name: String,
    val arguments: String
)

/** Parses only command syntax; dispatch and side effects belong to the runtime. */
object SlashCommandParser {
    private val validName = Regex("^[a-z0-9][a-z0-9/_-]{0,63}$")

    fun parse(input: String): ParsedSlashCommand? {
        val trimmed = input.trimStart()
        if (!trimmed.startsWith("/") || trimmed.startsWith("//")) return null
        val body = trimmed.drop(1)
        val separator = body.indexOfFirst(Char::isWhitespace)
        val name = if (separator < 0) body else body.substring(0, separator)
        if (!validName.matches(name)) return null
        val arguments = if (separator < 0) "" else body.substring(separator).trim()
        return ParsedSlashCommand(name = name, arguments = arguments)
    }
}

/**
 * Safe default is DENY. An explicit per-tool policy is required before execution.
 * ASK is surfaced to the UI for a user decision; it is never treated as ALLOW.
 */
class ToolPermissionPolicy(permissions: Collection<ToolPermission>) {
    private val effects = permissions.associate { it.toolId to it.effect }

    fun evaluate(toolId: String): PermissionEffect =
        effects[toolId] ?: PermissionEffect.DENY
}
