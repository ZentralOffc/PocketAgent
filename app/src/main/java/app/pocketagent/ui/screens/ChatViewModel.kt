package app.pocketagent.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pocketagent.R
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
import app.pocketagent.backend.writeBytes
import app.pocketagent.data.ChatSession
import app.pocketagent.graph
import app.pocketagent.llm.ChatMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** A file the agent can read at [path], relative to the project root. */
data class AttachedFile(val name: String, val path: String, val mime: String, val size: Long) {
    fun note(): String = "[attached: $path ($mime, ${maxOf(1L, size / 1024)} KB)]"
}

/** A file picked in the composer that has not been uploaded yet. */
data class Attachment(val uri: Uri, val name: String, val mime: String, val size: Long)

sealed interface ChatItem {
    data class User(val text: String, val files: List<AttachedFile> = emptyList()) : ChatItem {
        /** What the model sees. ChatMessage is text only, so attachments travel as path notes. */
        fun modelText(): String = (listOf(text).filter { it.isNotBlank() } + files.map { it.note() }).joinToString("\n")
    }
    data class Agent(val text: String) : ChatItem
    data class Diff(
        val file: String, val added: Int, val removed: Int, val lines: List<DiffLine>,
        /** Agent edits are already applied by the time the card shows. */
        val reviewable: Boolean = false,
    ) : ChatItem
    data class Step(val text: String, val ok: Boolean = true) : ChatItem
    /** [session] is true for the once-per-session tier, false for a single command. */
    data class Approval(val title: String, val command: String, val production: Boolean = false, val session: Boolean = false) : ChatItem
}

data class DiffLine(val kind: Kind, val text: String) {
    enum class Kind { Context, Add, Del }
}

private const val MAX_UPLOAD = 20L * 1024 * 1024

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    val items = mutableStateListOf<ChatItem>()
    val attachments = mutableStateListOf<Attachment>()
    var input by mutableStateOf("")
    var waiting by mutableStateOf(false)
    var pendingApproval by mutableStateOf<ChatItem.Approval?>(null)
    var uploadError by mutableStateOf<String?>(null)
    var title by mutableStateOf("")
        private set

    private val g = app.graph
    private var currentId: String? = null
    private val saveLock = Mutex()
    private val ws get() = Workspace(root = g.store.workspace, remoteProduction = g.activeHost()?.production == true)

    var planner by mutableStateOf(g.store.planner)
    var executor by mutableStateOf(g.store.executor)
    var favorites by mutableStateOf(g.store.favorites)
    var providerCount by mutableStateOf(g.store.allProviders(g.vault::has).size)
    val needsModels get() = planner == null || executor == null

    val projectName get() = g.store.workspace.trimEnd('/').substringAfterLast('/').ifBlank { s(R.string.chat_default_project) }
    val backendLabel get() = g.activeHost()?.name ?: "Termux"
    val workspace get() = g.store.workspace
    private var skillIndex = emptyList<app.pocketagent.agent.Skill>()

    private fun s(@StringRes id: Int, vararg a: Any): String = getApplication<Application>().getString(id, *a)

    /** Re-reads settings that other screens can change (providers, model roles). */
    fun refresh() {
        val p = g.store.planner
        val e = g.store.executor
        if (p != planner || e != executor) loop = null
        planner = p; executor = e
        favorites = g.store.favorites
        providerCount = g.store.allProviders(g.vault::has).size
    }

    fun pickRows(): List<PickRow> = g.store.allProviders(g.vault::has).filter { it.enabled }
        .flatMap { p -> p.models.map { PickRow(ModelRef(p.id, it), p.name) } }

    fun pickModel(role: Int, ref: ModelRef) {
        // The first pick fills both roles so one tap is enough to start. The user can split them later.
        if (role == 0) { g.store.planner = ref; planner = ref; if (executor == null) { g.store.executor = ref; executor = ref } }
        else { g.store.executor = ref; executor = ref; if (planner == null) { g.store.planner = ref; planner = ref } }
        loop = null // next message builds a loop with the new roles
    }

    fun toggleFavorite(key: String) {
        favorites = if (key in favorites) favorites - key else favorites + key
        g.store.favorites = favorites
    }

    /* ---------- sessions ---------- */

    /** Called when AppGraph.activeChatId changes. Null means a fresh chat. */
    fun switchTo(id: String?) {
        if (id == currentId) return
        persist()
        stop()
        items.clear(); attachments.clear()
        uploadError = null; pendingApproval = null; input = ""
        loop = null
        currentId = id
        title = ""
        if (id != null) viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { g.chats.load(id) }
            if (currentId == id && session != null) {
                title = session.title
                items.addAll(session.items)
            }
        }
    }

    fun newChat() {
        g.activeChatId = null
        switchTo(null)
    }

    private fun persist() {
        val id = currentId ?: return
        if (items.isEmpty()) return
        val snapshot = items.toList()
        val t = title.ifBlank { s(R.string.chat_untitled) }
        viewModelScope.launch(Dispatchers.IO) {
            saveLock.withLock { g.chats.save(ChatSession(id, t, System.currentTimeMillis(), snapshot)) }
        }
    }

    /* ---------- attachments ---------- */

    fun addAttachment(uri: Uri) {
        val cr = getApplication<Application>().contentResolver
        var name: String? = null
        var size = -1L
        runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0)
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        }
        val display = (name ?: uri.lastPathSegment ?: "file").substringAfterLast('/')
        val mime = cr.getType(uri) ?: "application/octet-stream"
        if (size > MAX_UPLOAD) { uploadError = s(R.string.chat_upload_too_large, display); return }
        uploadError = null
        attachments += Attachment(uri, safeName(display), mime, size)
    }

    /** Camera capture without FileProvider: the preview bitmap is saved to cache as JPEG. */
    fun addCameraBitmap(bmp: Bitmap) {
        viewModelScope.launch {
            val a = withContext(Dispatchers.IO) {
                val f = File(getApplication<Application>().cacheDir, "camera-${System.currentTimeMillis()}.jpg")
                f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                Attachment(Uri.fromFile(f), f.name, "image/jpeg", f.length())
            }
            uploadError = null
            attachments += a
        }
    }

    fun removeAttachment(a: Attachment) { attachments.remove(a) }

    private fun safeName(n: String) = n.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_', '.').ifBlank { "file" }.takeLast(80)

    /** Returns the uploaded files, or null after setting [uploadError]. */
    private suspend fun upload(picked: List<Attachment>): List<AttachedFile>? {
        val backend = g.backend()
        val cr = getApplication<Application>().contentResolver
        val stamp = System.currentTimeMillis()
        val root = ws.root.trimEnd('/')
        val out = ArrayList<AttachedFile>()
        for ((i, a) in picked.withIndex()) {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { cr.openInputStream(a.uri)?.use { it.readBytes() } }.getOrNull()
            }
            if (bytes == null) { uploadError = s(R.string.chat_upload_read_failed, a.name); return null }
            if (bytes.size > MAX_UPLOAD) { uploadError = s(R.string.chat_upload_too_large, a.name); return null }
            val rel = ".pocketagent/uploads/${stamp + i}-${a.name}"
            if (!backend.writeBytes("$root/$rel", bytes)) { uploadError = s(R.string.chat_upload_failed, a.name); return null }
            out += AttachedFile(a.name, rel, a.mime, bytes.size.toLong())
        }
        return out
    }

    /* ---------- agent run ---------- */

    private var approvalGate: CompletableDeferred<Boolean>? = null
    private var job: Job? = null

    // One loop per chat so Tier 2 "once per session" approval sticks.
    private var loop: AgentLoop? = null
    private var skills: SkillLoader? = null
    private fun loop(p: ModelRef, e: ModelRef): AgentLoop = loop ?: run {
        val backend = g.backend()
        val w = ws
        skills = SkillLoader(backend, w.root)
        AgentLoop(
            g.router, RoleModels(listOf(p), 0.2), RoleModels(listOf(e), 0.0),
            ToolExecutor(backend, w, skills!!) { skillIndex },
            w, ask = ::askUser,
        )
    }.also { loop = it }

    /** Runs the last user message again, dropping everything the agent did after it. */
    fun retry() {
        if (waiting) return
        val i = items.indexOfLast { it is ChatItem.User }
        if (i < 0) return
        val u = items[i] as ChatItem.User
        while (items.size > i) items.removeAt(items.lastIndex)
        send(resend = u)
    }

    /** Puts a sent message back in the composer so its text can be changed. Later messages are dropped. */
    fun edit(item: ChatItem.User) {
        if (waiting) return
        val i = items.indexOfFirst { it === item }
        if (i < 0) return
        while (items.size > i) items.removeAt(items.lastIndex)
        input = item.text
        attachments.clear()
        loop = null
        persist()
    }

    fun send(resend: ChatItem.User? = null) {
        val text = resend?.text ?: input.trim()
        if (waiting || (resend == null && text.isEmpty() && attachments.isEmpty())) return
        val p = planner ?: return
        val e = executor ?: return
        val picked = if (resend == null) attachments.toList() else emptyList()
        val runId = currentId ?: g.chats.newId().also { currentId = it; g.activeChatId = it }
        waiting = true
        uploadError = null
        job = viewModelScope.launch {
            try {
                val files = when {
                    resend != null -> resend.files
                    picked.isEmpty() -> emptyList()
                    else -> upload(picked) ?: return@launch
                }
                val history = items.mapNotNull {
                    when (it) {
                        is ChatItem.User -> ChatMessage(ChatMessage.Role.User, it.modelText())
                        is ChatItem.Agent -> ChatMessage(ChatMessage.Role.Assistant, it.text)
                        else -> null
                    }
                }
                val sent = ChatItem.User(text, files)
                items += sent
                if (resend == null) { input = ""; attachments.clear() }
                if (title.isBlank()) title = (text.ifBlank { files.firstOrNull()?.name.orEmpty() }).lineSequence().first().take(40)
                persist()

                g.ensureWorkspace() // a missing project folder would make every command fail on `cd`
                val agent = loop(p, e)
                skillIndex = runCatching { skills!!.index() }.getOrDefault(emptyList())
                val system = ToolPrompt.xmlInstructions(skills!!.promptIndex(skillIndex))
                var raw = StringBuilder()
                var slot = -1 // index of the Agent item being streamed
                agent.run(system, history, sent.modelText()).collect { ev ->
                    if (currentId != runId) return@collect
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
                            if (ev.result.ok) s(R.string.chat_step_done, describe(ev.call))
                            else s(R.string.chat_step_failed, describe(ev.call)) + ". " +
                                ev.result.output.lineSequence().filter { it.isNotBlank() }.take(3).joinToString(" ").take(300),
                            ev.result.ok,
                        )
                        is AgentEvent.Denied -> items += ChatItem.Step(s(R.string.chat_step_denied, describe(ev.call)), false)
                        is AgentEvent.FellBack -> items += ChatItem.Step(s(R.string.chat_step_switched, ev.from.providerId, ev.to.providerId), true)
                        is AgentEvent.NeedsUser -> items += ChatItem.Agent(ev.reason)
                        is AgentEvent.Failed -> items += ChatItem.Agent(friendly(ev.message))
                        AgentEvent.Done -> {}
                    }
                }
                // A run that ends on a tool step or a hidden tool call would otherwise leave the chat silent.
                if (currentId == runId && items.lastOrNull() !is ChatItem.Agent) items += ChatItem.Agent(s(R.string.chat_empty_reply))
            } finally {
                if (currentId == runId) {
                    waiting = false
                    pendingApproval = null
                    approvalGate = null
                    persist()
                }
            }
        }
    }

    fun stop() {
        approvalGate?.complete(false)
        job?.cancel()
        waiting = false
    }

    fun resolveApproval(allow: Boolean) {
        approvalGate?.complete(allow)
        pendingApproval = null
    }

    private suspend fun askUser(req: ApprovalRequest): Boolean {
        val gate = CompletableDeferred<Boolean>()
        approvalGate = gate
        pendingApproval = ChatItem.Approval(
            title = if (req.tier == Tier.Session) s(R.string.chat_approval_session_title) else s(R.string.chat_approval_cmd_title),
            command = describe(req.call),
            production = req.production,
            session = req.tier == Tier.Session,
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
        is ToolCall.WriteFile -> ChatItem.Step(s(R.string.chat_step_writing, c.path))
        else -> ChatItem.Step(s(R.string.chat_step_running, describe(c)))
    }

    private fun describe(c: ToolCall): String = when (c) {
        is ToolCall.RunTerminal -> c.command
        is ToolCall.ReadFile -> s(R.string.chat_desc_read, c.path)
        is ToolCall.ApplyDiff -> s(R.string.chat_desc_edit, c.path)
        is ToolCall.WriteFile -> s(R.string.chat_desc_write, c.path)
        is ToolCall.ListProjectTree -> s(R.string.chat_desc_list)
        is ToolCall.LoadSkill -> s(R.string.chat_desc_skill, c.skillName)
        is ToolCall.GitCommitAndPush -> s(if (c.push) R.string.chat_desc_git_push else R.string.chat_desc_git)
    }

    /** Hides tool-call markup (either style) and a half-streamed opening tag from the chat text. */
    private fun visible(t: String): String = app.pocketagent.agent.XmlToolParser.visiblePart(t)

    private fun friendly(msg: String) =
        if (msg.contains("HTTP 401")) s(R.string.chat_err_auth) else s(R.string.chat_err_call, msg)
}
