package app.pocketagent.llm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Streams chat completions from any OpenAI-compatible server (OpenAI, DeepSeek, OpenRouter,
 * Gemini's OpenAI endpoint, Ollama /v1). The API key is passed in per call and never stored here.
 */
class OpenAiCompatClient(
    private val baseUrl: String,
    private val apiKey: () -> String?,
) : LlmClient {

    override fun stream(model: String, messages: List<ChatMessage>, temperature: Double): Flow<LlmEvent> = flow {
        val url = URL(baseUrl.trimEnd('/') + "/chat/completions")
        // Some models (reasoning models) only accept their default temperature and answer HTTP 400.
        // First try with our temperature, then once more without the parameter.
        for (attempt in 0..1) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 120_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "text/event-stream")
                apiKey()?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Authorization", "Bearer $it") }
            }
            try {
                val body = JSONObject()
                    .put("model", model)
                    .put("stream", true)
                    .put(
                        "messages",
                        JSONArray(messages.map { JSONObject().put("role", it.role.wire).put("content", it.content) }),
                    )
                if (attempt == 0) body.put("temperature", temperature)
                conn.outputStream.use { it.write(body.toString().toByteArray()) }

                val code = conn.responseCode
                if (code !in 200..299) {
                    val raw = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                    if (attempt == 0 && code == 400 && raw.contains("temperature", ignoreCase = true)) continue
                    throw LlmException("HTTP $code. ${errorMessage(raw)}", code)
                }
                conn.inputStream.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data == "[DONE]") break
                        val delta = JSONObject(data).optJSONArray("choices")
                            ?.optJSONObject(0)?.optJSONObject("delta")?.optString("content", "")
                        if (!delta.isNullOrEmpty()) emit(LlmEvent.Delta(delta))
                    }
                }
                emit(LlmEvent.Done)
                return@flow
            } finally {
                conn.disconnect()
            }
        }
    }.flowOn(Dispatchers.IO)

    /** Pulls error.message out of an OpenAI-style error body, falling back to the raw text. */
    private fun errorMessage(raw: String): String = try {
        val e = JSONObject(raw).opt("error")
        val msg = when (e) {
            is JSONObject -> e.optString("message")
            is String -> e
            else -> ""
        }
        msg.ifBlank { raw }.take(300)
    } catch (_: Exception) { raw.take(300) }

    /** GET {baseUrl}/models, used by "Ambil dari server" in the custom provider form. */
    suspend fun listModels(): List<String> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val conn = (URL(baseUrl.trimEnd('/') + "/models").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 15_000
            apiKey()?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        try {
            if (conn.responseCode !in 200..299) throw LlmException("HTTP ${conn.responseCode}", conn.responseCode)
            val arr = JSONObject(conn.inputStream.bufferedReader().readText()).optJSONArray("data") ?: JSONArray()
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("id") }.filter { it.isNotBlank() }
        } finally { conn.disconnect() }
    }
}
