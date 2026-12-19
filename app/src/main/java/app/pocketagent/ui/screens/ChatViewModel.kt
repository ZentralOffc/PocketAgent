package app.pocketagent.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pocketagent.agent.AgentEvent
import app.pocketagent.agent.AgentLoop
import app.pocketagent.agent.ApprovalRequest
import app.pocketagent.agent.ModelRef
import app.pocketagent.agent.RoleModels
import app.pocketagent.agent.SkillLoader
import app.pocketagent.agent.Tier
import app.pocketagent.agent.ToolCall
import app.pocketagent.agent.ToolExecutor
import app.pocketagent.agent.ToolPrompt
import app.pocketagent.agent.Workspace
import app.pocketagent.graph
import app.pocketagent.llm.ChatMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface ChatItem {
    data class User(val text: String) : ChatItem
    data class Agent(val text: String) : ChatItem
    data class Diff(
        val file: String, val added: Int, val removed: Int, val lines: List<DiffLine>,
        /** Agent edits are already applied by the time the card shows. */
        val reviewable: Boolean = false,
    ) : ChatItem
    data class Step(val text: String, val ok: Boolean = true) : ChatItem
    data class Approval(val title: String, val command: String) : ChatItem
}

data class DiffLine(val kind: Kind, val text: String) {
    enum class Kind { Context, Add, Del }
}

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    val items = mutableStateListOf<ChatItem>()
    var input by mutableStateOf("")
    var waiting by mutableStateOf(false)
    var pendingApproval by mutableStateOf<ChatItem.Approval?>(null)

    private val g = app.graph
    private val ws get() = Workspace(root = g.store.workspace, remoteProduction = g.activeHost()?.production == true)
    var planner by mutableStateOf(g.store.planner)
    var executor by mutableStateOf(g.store.executor)
    var favorites by mutableStateOf(g.store.favorites)
    val projectName get() = g.store.workspace.trimEnd('/').substringAfterLast('/').ifBlank { "proyek" }
    val backendLabel get() = g.activeHost()?.name ?: "Termux"
    private var skillIndex = emptyList<app.pocketagent.agent.Skill>()

    fun pickRows(): List<PickRow> = g.store.allProviders(g.vault::has).filter { it.enabled }
        .flatMap { p -> p.models.map { PickRow(ModelRef(p.id, it), p.name) } }

    fun pickModel(role: Int, ref: ModelRef) {
        if (role == 0) { g.store.planner = ref; planner = ref } else { g.store.executor = ref; executor = ref }
        loop = null // next message builds a loop with the new roles
    }

    fun toggleFavorite(key: String) {
        favorites = if (key in favorites) favorites - key else favorites + key
        g.store.favorites = favorites
    }

    private var approvalGate: CompletableDeferred<Boolean>? = null
    private var job: Job? = null

    // One loop per chat so Tier 2 "once per session" approval sticks.
    private var loop: AgentLoop? = null
    private var skills: SkillLoader? = null
    private fun loop(): AgentLoop = loop ?: run {
        val backend = g.backend()
        val w = ws
        skills = SkillLoader(backend, w.root)
        AgentLoop(
            g.router, RoleModels(listOf(planner), 0.2), RoleModels(listOf(executor), 0.0),
            ToolExecutor(backend, w, skills!!) { skillIndex },
            w, ask = ::askUser,
        )
    }.also { loop = it }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || waiting) return
        val history = items.mapNotNull {
            when (it) {
                is ChatItem.User -> ChatMessage(ChatMessage.Role.User, it.text)
                is ChatItem.Agent -> ChatMessage(ChatMessage.Role.Assistant, it.text)
                else -> null
            }
        }
        items += ChatItem.User(text)
        input = ""
        waiting = true
        job = viewModelScope.launch {
            try {
                g.ensureWorkspace() // a missing project folder would make every command fail on `cd`
                val agent = loop()
                skillIndex = runCatching { skills!!.index() }.getOrDefault(emptyList())
                val system = ToolPrompt.xmlInstructions(skills!!.promptIndex(skillIndex))
                var raw = StringBuilder()
                var slot = -1 // index of the Agent item being streamed
                agent.run(system, history, text).collect { ev ->
                    when (ev) {
                        is AgentEvent.Text -> {
                            raw.append(ev.delta)
                            val shown = visible(raw.toString())
                            if (shown.isNotBlank()) {
                                if (slot < 0) { items += ChatItem.Agent(shown); slot = items.lastIndex }
                                else items[slot] = ChatItem.Agent(shown)
                            }
                        }
                        AgentEvent.TurnEnd -> { raw = StringBuilder(); slot = -1 }
                        is AgentEvent.ToolStarted -> items += startedItem(ev.call)
                        is AgentEvent.ToolFinished -> items += ChatItem.Step(
                            (if (ev.result.ok) "Selesai: " else "Gagal: ") + describe(ev.call) +
                                if (ev.result.ok) "" else ". " + ev.result.output.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty(),
                            ev.result.ok,
                        )
                        is AgentEvent.Denied -> items += ChatItem.Step("Ditolak: " + describe(ev.call), false)
                        is AgentEvent.FellBack -> items += ChatItem.Step("Beralih dari ${ev.from.providerId} ke ${ev.to.providerId}", true)
                        is AgentEvent.NeedsUser -> items += ChatItem.Agent(ev.reason)
                        is AgentEvent.Failed -> items += ChatItem.Agent(friendly(ev.message))
                        AgentEvent.Done -> {}
                    }
                }
            } finally {
                waiting = false
                pendingApproval = null
                approvalGate = null
            }
        }
    }

    fun stop() {
        approvalGate?.complete(false)
        job?.cancel()
        waiting = false
    }

    fun newChat() {
        stop()
        items.clear()
        loop = null // resets Tier 2 session approval
    }

    fun resolveApproval(allow: Boolean) {
        approvalGate?.complete(allow)
        pendingApproval = null
    }

    private suspend fun askUser(req: ApprovalRequest): Boolean {
        val gate = CompletableDeferred<Boolean>()
        approvalGate = gate
        val prod = if (req.production) " Server produksi." else ""
        pendingApproval = ChatItem.Approval(
            title = if (req.tier == Tier.Session) "Izinkan agent mengubah proyek?" else "Izinkan perintah ini?",
            command = describe(req.call) + prod,
        )
        waiting = false // the typing bubble would hide the approval card
        val ok = gate.await()
        waiting = true
        return ok
    }

    private fun startedItem(c: ToolCall): ChatItem = when (c) {
        is ToolCall.ApplyDiff -> {
            val old = c.searchBlock.lines(); val new = c.replaceBlock.lines()
            ChatItem.Diff(
                c.path, new.size, old.size,
                old.map { DiffLine(DiffLine.Kind.Del, it) } + new.map { DiffLine(DiffLine.Kind.Add, it) },
            )
        }
        is ToolCall.WriteFile -> ChatItem.Step("Menulis ${c.path}")
        else -> ChatItem.Step("Menjalankan: " + describe(c))
    }

    private fun describe(c: ToolCall): String = when (c) {
        is ToolCall.RunTerminal -> c.command
        is ToolCall.ReadFile -> "baca ${c.path}"
        is ToolCall.ApplyDiff -> "ubah ${c.path}"
        is ToolCall.WriteFile -> "tulis ${c.path}"
        is ToolCall.ListProjectTree -> "daftar berkas"
        is ToolCall.LoadSkill -> "muat skill ${c.skillName}"
        is ToolCall.GitCommitAndPush -> "git commit" + if (c.push) " dan push" else ""
    }

    /** Hides the <tool_call> block (and a half-streamed opening tag) from the chat text. */
    private fun visible(t: String): String {
        val i = t.indexOf("<tool_call")
        val cut = if (i >= 0) t.substring(0, i) else t.replace(Regex("<t[a-z_]*$"), "")
        return cut.trim()
    }

    private fun friendly(msg: String) =
        if (msg.contains("HTTP 401")) "Kunci API ditolak. Periksa kunci di Pengaturan, Provider."
        else "Gagal memanggil model. $msg"
}
