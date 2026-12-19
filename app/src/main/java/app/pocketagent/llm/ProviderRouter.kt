package app.pocketagent.llm

/** Resolves a provider id to a client. Planner and Executor each name a provider plus a model. */
class ProviderRouter(
    private val providers: () -> List<ProviderConfig>,
    private val keyFor: (providerId: String) -> String?,
) {
    fun client(providerId: String): LlmClient {
        val p = providers().firstOrNull { it.id == providerId && it.enabled }
            ?: throw LlmException("Provider $providerId tidak aktif")
        return when (p.format) {
            ApiFormat.OpenAI -> OpenAiCompatClient(p.baseUrl) { keyFor(p.id) }
            // TODO: native Gemini and Anthropic clients. Gemini also exposes an OpenAI-compatible endpoint.
            ApiFormat.Gemini, ApiFormat.Anthropic ->
                throw LlmException("Format ${p.format} belum didukung")
        }
    }

    companion object {
        val BuiltIn = listOf(
            ProviderConfig("gemini", "Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", ApiFormat.OpenAI),
            ProviderConfig("openai", "OpenAI", "https://api.openai.com/v1", ApiFormat.OpenAI),
            ProviderConfig("deepseek", "DeepSeek", "https://api.deepseek.com", ApiFormat.OpenAI),
            ProviderConfig("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", ApiFormat.OpenAI),
        )
    }
}
