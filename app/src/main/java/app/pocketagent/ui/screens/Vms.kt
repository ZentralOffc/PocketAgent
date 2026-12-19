package app.pocketagent.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pocketagent.agent.ModelRef
import app.pocketagent.agent.Skill
import app.pocketagent.agent.SkillLoader
import app.pocketagent.backend.HealthState
import app.pocketagent.backend.q
import app.pocketagent.backend.TermuxHealth
import app.pocketagent.data.SshHost
import app.pocketagent.github.GithubAuth
import app.pocketagent.graph
import app.pocketagent.llm.ApiFormat
import app.pocketagent.llm.OpenAiCompatClient
import app.pocketagent.llm.ProviderConfig
import app.pocketagent.backend.SshBackend
import kotlinx.coroutines.launch
import java.util.UUID

/* ---------- Providers list ---------- */

data class ProviderRow(val cfg: ProviderConfig, val hasKey: Boolean)

class ProvidersVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    var rows by mutableStateOf(emptyList<ProviderRow>())
    fun refresh() { rows = g.store.allProviders(g.vault::has).map { ProviderRow(it, g.vault.has(it.id)) } }
    fun toggle(id: String, on: Boolean) { g.store.setEnabled(id, on); refresh() }
    init { refresh() }
}

/* ---------- Provider form (new custom, edit custom, edit built-in) ---------- */

class ProviderFormVm(app: Application, private val editId: String?) : AndroidViewModel(app) {
    private val g = app.graph
    private val existing = editId?.let { id -> g.store.allProviders(g.vault::has).firstOrNull { it.id == id } }
    val isBuiltIn = existing != null && !existing.custom
    val isEdit = existing != null

    var format by mutableStateOf(existing?.format ?: ApiFormat.OpenAI)
    var name by mutableStateOf(existing?.name ?: "")
    var baseUrl by mutableStateOf(existing?.baseUrl ?: "")
    var key by mutableStateOf("")
    val hasStoredKey = editId != null && g.vault.has(editId)
    var available = mutableStateListOf<String>().apply { addAll(existing?.models.orEmpty()) }
    val picked = mutableStateListOf<String>().apply { addAll(existing?.models.orEmpty()) }
    var status by mutableStateOf<String?>(null)
    var statusIsError by mutableStateOf(false)
    var busy by mutableStateOf(false)

    val canSave get() = !busy && format == ApiFormat.OpenAI &&
        (isBuiltIn || (name.isNotBlank() && baseUrl.startsWith("http")))

    fun fetchModels() {
        if (baseUrl.isBlank()) { status = "Isi Base URL dulu."; statusIsError = true; return }
        busy = true; status = null
        viewModelScope.launch {
            val k = key.ifBlank { editId?.let(g.vault::get) }
            runCatching { OpenAiCompatClient(baseUrl) { k }.listModels() }
                .onSuccess { list ->
                    available.clear(); available.addAll(list)
                    status = "Terhubung, ${list.size} model ditemukan"; statusIsError = false
                }
                .onFailure { status = "Gagal: ${it.message}. Periksa URL dan kunci."; statusIsError = true }
            busy = false
        }
    }

    fun save(): Boolean {
        if (!canSave) return false
        val id = editId ?: (name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-') + "-" + UUID.randomUUID().toString().take(4))
        if (!isBuiltIn) {
            val others = g.store.custom().filter { it.id != id }
            g.store.saveCustom(others + ProviderConfig(id, name.trim(), baseUrl.trim(), format, custom = true))
        }
        if (key.isNotBlank()) g.vault.put(id, key.trim())
        g.store.setModels(id, picked.toList())
        g.store.setEnabled(id, true)
        return true
    }

    fun delete() {
        val id = editId ?: return
        if (isBuiltIn) return
        g.store.saveCustom(g.store.custom().filter { it.id != id })
        g.vault.remove(id)
    }
}

/* ---------- SSH ---------- */

class SshVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    var hosts by mutableStateOf(g.store.hosts())
    var activeId by mutableStateOf(g.store.activeHostId)

    // form
    private var formId = UUID.randomUUID().toString().take(8)
    var name by mutableStateOf(""); var host by mutableStateOf(""); var port by mutableStateOf("22")
    var user by mutableStateOf(""); var usesKey by mutableStateOf(true)
    var secret by mutableStateOf(""); var keyImported by mutableStateOf(false)
    var production by mutableStateOf(false)
    var status by mutableStateOf<String?>(null); var statusIsError by mutableStateOf(false)
    var busy by mutableStateOf(false)

    val canSave get() = host.isNotBlank() && user.isNotBlank() && (port.toIntOrNull() ?: 0) in 1..65535 &&
        (if (usesKey) keyImported else secret.isNotBlank())

    fun use(id: String?) { g.store.activeHostId = id; activeId = id }

    fun importKey(pem: String) { g.vault.put("ssh:$formId:key", pem); keyImported = true }

    private fun draft() = SshHost(formId, name.ifBlank { host }, host.trim(), port.toIntOrNull() ?: 22, user.trim(), usesKey, production)

    private fun storeSecret() { if (secret.isNotBlank()) g.vault.put("ssh:$formId", secret) }

    fun test() {
        busy = true; status = null
        storeSecret()
        viewModelScope.launch {
            SshBackend(draft(), g.vault, g.store).test()
                .onSuccess { status = it; statusIsError = false }
                .onFailure {
                    val m = it.message.orEmpty()
                    status = when {
                        "Auth fail" in m -> "Login ditolak. Periksa username dan password. Untuk root, server harus mengizinkan login password (PermitRootLogin dan PasswordAuthentication)."
                        "timeout" in m.lowercase() || "timed out" in m.lowercase() -> "Server tidak menjawab. Periksa host dan port."
                        else -> "Gagal: $m"
                    }
                    statusIsError = true
                }
            busy = false
        }
    }

    fun save() {
        storeSecret()
        g.store.saveHosts(g.store.hosts() + draft())
        hosts = g.store.hosts()
        formId = UUID.randomUUID().toString().take(8)
        name = ""; host = ""; port = "22"; user = ""; secret = ""; keyImported = false; production = false; status = null
    }

    fun remove(id: String) {
        g.store.saveHosts(g.store.hosts().filter { it.id != id })
        g.vault.remove("ssh:$id"); g.vault.remove("ssh:$id:key")
        if (activeId == id) use(null)
        hosts = g.store.hosts()
    }
}

/* ---------- Termux health ---------- */

class HealthVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    var state by mutableStateOf(HealthState(emptySet()))
    var checking by mutableStateOf(false)
    val workspace get() = g.store.workspace

    fun recheck() {
        checking = true
        viewModelScope.launch {
            state = TermuxHealth.check(getApplication(), g.termux, g.store.workspace)
            checking = false
        }
    }

    var actionError by mutableStateOf<String?>(null)

    fun createWorkspace() {
        viewModelScope.launch {
            val r = g.termux.run("mkdir -p ${q(g.store.workspace)}", "~", 20_000)
            actionError = if (r.ok) null
            else "Gagal membuat folder: " + (r.error ?: r.stderr.lineSequence().firstOrNull { it.isNotBlank() } ?: "exit ${r.exitCode}")
            recheck()
        }
    }
}

/* ---------- Agents ---------- */

class AgentsVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    var planner by mutableStateOf(g.store.planner)
    var executor by mutableStateOf(g.store.executor)
    var skills by mutableStateOf<List<Skill>?>(null) // null = loading

    fun set(role: Int, ref: ModelRef) {
        if (role == 0) { g.store.planner = ref; planner = ref } else { g.store.executor = ref; executor = ref }
    }

    fun loadSkills() {
        viewModelScope.launch {
            skills = runCatching { SkillLoader(g.backend(), g.store.workspace).index() }.getOrDefault(emptyList())
        }
    }
}

/* ---------- GitHub ---------- */

class GithubVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    var login by mutableStateOf(g.store.githubLogin)
    var code by mutableStateOf<String?>(null)
    var message by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)

    fun refresh() {
        viewModelScope.launch {
            val a = GithubAuth(g.backend())
            if (!a.ghInstalled()) { message = "GitHub CLI (gh) belum terpasang."; return@launch }
            login = a.currentLogin(); g.store.githubLogin = login
        }
    }

    fun start(onOpenBrowser: () -> Unit) {
        busy = true; message = null; code = null
        viewModelScope.launch {
            val a = GithubAuth(g.backend())
            if (!a.ghInstalled()) {
                message = "Memasang gh…"
                if (!a.installGh()) { message = "Gagal memasang gh. Pasang manual: pkg install gh"; busy = false; return@launch }
            }
            val c = a.begin()
            if (c == null) { message = "Kode tidak terbaca. Coba lagi."; busy = false; return@launch }
            code = c; message = "Salin kode, lalu setujui di browser."
            onOpenBrowser()
            val who = a.awaitLogin()
            if (who != null) { login = who; g.store.githubLogin = who; message = null; code = null }
            else message = "Waktu habis. Mulai ulang."
            busy = false
        }
    }
}
