package app.pocketagent.llm

import kotlinx.coroutines.flow.Flow

data class ChatMessage(val role: Role, val content: String) {
    enum class Role(val wire: String) { System("system"), User("user"), Assistant("assistant") }
}

/** Which wire format a provider speaks. Built-in Gemini/OpenAI/DeepSeek/OpenRouter all speak OpenAI-style. */
enum class ApiFormat { OpenAI, Gemini, Anthropic }

data class ProviderConfig(
    val id: String,
    val name: String,
    val baseUrl: String,
    val format: ApiFormat,
    val enabled: Boolean = true,
    val custom: Boolean = false,
    val models: List<String> = emptyList(),
)

sealed interface LlmEvent {
    data class Delta(val text: String) : LlmEvent
    data object Done : LlmEvent
}

interface LlmClient {
    fun stream(model: String, messages: List<ChatMessage>, temperature: Double): Flow<LlmEvent>
}

class LlmException(message: String, val code: Int? = null) : Exception(message)
