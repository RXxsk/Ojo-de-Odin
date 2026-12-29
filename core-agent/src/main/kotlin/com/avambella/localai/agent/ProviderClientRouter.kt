package com.avambella.localai.agent

/** Single entry point for remote providers; protocol-specific clients remain isolated. */
class ProviderClientRouter(
    private val openAi: OpenAiCompatibleClient,
    private val remote: RemoteProviderClient
) {
    suspend fun complete(
        provider: ApiProvider,
        model: ProviderModel,
        messages: List<ProviderChatMessage>,
        maxOutputTokens: Int = 512,
        temperature: Double = 0.7,
        tools: List<ProviderTool> = emptyList()
    ): ProviderCompletion = when (provider.protocol) {
        ProviderProtocol.OPENAI_CHAT_COMPLETIONS ->
            openAi.complete(provider, model, messages, maxOutputTokens, temperature, tools)
        ProviderProtocol.ANTHROPIC_MESSAGES,
        ProviderProtocol.GOOGLE_GEMINI -> {
            require(tools.isEmpty()) { "Tool calling is not yet supported for this provider protocol" }
            remote.complete(provider, model, messages, maxOutputTokens, temperature)
        }
    }
}
