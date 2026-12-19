package app.pocketagent.agent

import app.pocketagent.llm.ChatMessage
import app.pocketagent.llm.LlmEvent
import app.pocketagent.llm.LlmException
import app.pocketagent.llm.ProviderRouter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow

data class ModelRef(val providerId: String, val model: String)

/** Ordered list: first is primary, the rest are used on HTTP 429 or other provider failure. */
data class RoleModels(val chain: List<ModelRef>, val temperature: Double)

data class ApprovalRequest(val call: ToolCall, val tier: Tier, val production: Boolean)

sealed interface AgentEvent {
    data class Text(val delta: String) : AgentEvent
    data class ToolStarted(val call: ToolCall, val tier: Tier) : AgentEvent
    data class ToolFinished(val call: ToolCall, val result: ToolResult) : AgentEvent
    data class Denied(val call: ToolCall) : AgentEvent
    data class FellBack(val from: ModelRef, val to: ModelRef) : AgentEvent
    /** Three failed attempts in a row (PRD auto-debug limit). The user has to step in. */
    data class NeedsUser(val reason: String) : AgentEvent
    data class Failed(val message: String) : AgentEvent
    /** One model completion finished (with or without a tool call). */
    data object TurnEnd : AgentEvent
    data object Done : AgentEvent
}

class AgentLoop(
    private val router: ProviderRouter,
    private val planner: RoleModels,
    private val executor: RoleModels,
    private val executorTools: ToolExecutor,
    private val ws: Workspace,
    /** Suspends until the user taps Izinkan or Tolak. */
    private val ask: suspend (ApprovalRequest) -> Boolean,
    private val maxSteps: Int = 25,
    private val maxFailures: Int = 3,
) {
    /** Tier 2 is approved once per project session. */
    private var sessionApproved = false

    fun run(system: String, history: List<ChatMessage>, userText: String): Flow<AgentEvent> = flow {
        val msgs = ArrayList<ChatMessage>()
        msgs += ChatMessage(ChatMessage.Role.System, system)
        msgs += history
        msgs += ChatMessage(ChatMessage.Role.User, userText)

        var failures = 0
        for (step in 0 until maxSteps) {
            // Planner thinks first and after any failure. Executor handles routine steps.
            val role = if (step == 0 || failures > 0) planner else executor
            val text = try {
                complete(role, msgs)
            } catch (e: LlmException) {
                emit(AgentEvent.Failed(e.message ?: "LLM error")); return@flow
            }
            emit(AgentEvent.TurnEnd)
            val parsed = XmlToolParser.parse(text)
            val call = parsed.call
            if (call == null) {
                if (parsed.error != null) {
                    msgs += ChatMessage(ChatMessage.Role.Assistant, text)
                    msgs += ChatMessage(ChatMessage.Role.User, "<tool_result>${parsed.error}</tool_result>")
                    continue
                }
                emit(AgentEvent.Done); return@flow
            }

            val tier = PermissionPolicy.forTool(call, ws)
            val allowed = when (tier) {
                Tier.Auto -> true
                Tier.Session -> sessionApproved || ask(ApprovalRequest(call, tier, ws.remoteProduction)).also { if (it) sessionApproved = true }
                Tier.Strict -> ask(ApprovalRequest(call, tier, ws.remoteProduction))
            }
            msgs += ChatMessage(ChatMessage.Role.Assistant, text)
            if (!allowed) {
                emit(AgentEvent.Denied(call))
                msgs += ChatMessage(ChatMessage.Role.User, "<tool_result>Pengguna menolak. Jangan ulangi tanpa alasan baru.</tool_result>")
                continue
            }

            emit(AgentEvent.ToolStarted(call, tier))
            val result = executorTools.execute(call)
            emit(AgentEvent.ToolFinished(call, result))

            failures = if (result.ok) 0 else failures + 1
            if (failures >= maxFailures) {
                emit(AgentEvent.NeedsUser("Gagal $maxFailures kali berturut-turut. Periksa log lalu beri arahan."))
                return@flow
            }
            // Cap what goes back into context so one noisy command cannot eat the window.
            msgs += ChatMessage(ChatMessage.Role.User, "<tool_result>${result.output.take(8_000)}</tool_result>")
        }
        emit(AgentEvent.NeedsUser("Batas $maxSteps langkah tercapai."))
    }

    /** Streams one completion, walking the fallback chain on 429 or provider errors. */
    private suspend fun FlowCollector<AgentEvent>.complete(role: RoleModels, msgs: List<ChatMessage>): String {
        var last: LlmException? = null
        for ((i, ref) in role.chain.withIndex()) {
            try {
                val sb = StringBuilder()
                router.client(ref.providerId).stream(ref.model, msgs, role.temperature).collect { ev ->
                    if (ev is LlmEvent.Delta) { sb.append(ev.text); emit(AgentEvent.Text(ev.text)) }
                }
                return sb.toString()
            } catch (e: LlmException) {
                last = e
                val retryable = e.code == 429 || e.code == null || e.code >= 500
                val next = role.chain.getOrNull(i + 1)
                if (!retryable || next == null) throw e
                emit(AgentEvent.FellBack(ref, next))
            }
        }
        throw last ?: LlmException("Tidak ada model untuk peran ini")
    }
}
