package app.pocketagent.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pocketagent.R
import app.pocketagent.backend.HealthState
import app.pocketagent.backend.SshBackend
import app.pocketagent.backend.TermuxHealth
import app.pocketagent.backend.q
import app.pocketagent.data.SshHost
import app.pocketagent.graph
import kotlinx.coroutines.launch
import java.util.UUID

private fun newId() = UUID.randomUUID().toString().take(8)

/* ---------- SSH hosts ---------- */

class SshVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    private fun str(id: Int, vararg a: Any) = getApplication<Application>().getString(id, *a)

    var hosts by mutableStateOf(g.store.hosts())
    var activeId by mutableStateOf(g.store.activeHostId)

    // form
    var showForm by mutableStateOf(false)
    var editing by mutableStateOf(false)
    private var formId = newId()
    private var hadSecret = false
    var name by mutableStateOf(""); var host by mutableStateOf(""); var port by mutableStateOf("22")
    var user by mutableStateOf(""); var usesKey by mutableStateOf(true)
    var secret by mutableStateOf(""); var keyImported by mutableStateOf(false)
    var production by mutableStateOf(false)
    var status by mutableStateOf<String?>(null); var statusIsError by mutableStateOf(false)
    var busy by mutableStateOf(false)

    val canSave get() = host.isNotBlank() && user.isNotBlank() && (port.toIntOrNull() ?: 0) in 1..65535 &&
        (if (usesKey) keyImported else (secret.isNotBlank() || hadSecret))

    fun use(id: String?) { g.store.activeHostId = id; activeId = id }

    fun importKey(pem: String) { g.vault.put("ssh:$formId:key", pem); keyImported = true }

    private fun draft() = SshHost(formId, name.ifBlank { host.trim() }, host.trim(), port.toIntOrNull() ?: 22, user.trim(), usesKey, production)

    private fun storeSecret() { if (secret.isNotBlank()) g.vault.put("ssh:$formId", secret) }

    private fun resetForm() {
        formId = newId(); editing = false; hadSecret = false
        name = ""; host = ""; port = "22"; user = ""; usesKey = true; secret = ""; keyImported = false
        production = false; status = null; statusIsError = false
    }

    fun newHost() { resetForm(); showForm = true }

    fun edit(h: SshHost) {
        resetForm()
        formId = h.id; editing = true
        name = h.name; host = h.host; port = h.port.toString(); user = h.user
        usesKey = h.usesKey; production = h.production
        keyImported = g.vault.has("ssh:${h.id}:key")
        hadSecret = g.vault.has("ssh:${h.id}")
        showForm = true
    }

    fun cancel() {
        if (!editing) { g.vault.remove("ssh:$formId"); g.vault.remove("ssh:$formId:key") }
        resetForm(); showForm = false
    }

    fun test() {
        busy = true; status = null
        storeSecret()
        viewModelScope.launch {
            SshBackend(draft(), g.vault, g.store).test()
                .onSuccess { status = it; statusIsError = false }
                .onFailure {
                    val m = it.message.orEmpty()
                    status = when {
                        "Auth fail" in m -> str(R.string.env_ssh_err_auth)
                        "timeout" in m.lowercase() || "timed out" in m.lowercase() -> str(R.string.env_ssh_err_timeout)
                        else -> str(R.string.env_ssh_err_generic, m)
                    }
                    statusIsError = true
                }
            busy = false
        }
    }

    fun save() {
        storeSecret()
        val d = draft()
        val list = g.store.hosts()
        g.store.saveHosts(if (list.any { it.id == d.id }) list.map { if (it.id == d.id) d else it } else list + d)
        hosts = g.store.hosts()
        resetForm(); showForm = false
    }

    fun remove(id: String) {
        g.store.saveHosts(g.store.hosts().filter { it.id != id })
        g.vault.remove("ssh:$id"); g.vault.remove("ssh:$id:key")
        if (activeId == id) use(null)
        hosts = g.store.hosts()
    }
}

/* ---------- Termux health and workspace ---------- */

class HealthVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    var state by mutableStateOf(HealthState(emptySet()))
    var checking by mutableStateOf(false)
    var firstCheckDone by mutableStateOf(false)
    var workspace by mutableStateOf(g.store.workspace)
        private set
    var workspaceDraft by mutableStateOf(g.store.workspace)
    var actionError by mutableStateOf<String?>(null)

    fun recheck() {
        checking = true
        viewModelScope.launch {
            state = TermuxHealth.check(getApplication(), g.termux, g.store.workspace)
            checking = false
            firstCheckDone = true
        }
    }

    fun saveWorkspace() {
        val v = workspaceDraft.trim().trimEnd('/').ifBlank { return }
        g.store.workspace = v
        workspace = v; workspaceDraft = v
        recheck()
    }

    fun createWorkspace() {
        viewModelScope.launch {
            val r = g.termux.run("mkdir -p ${q(g.store.workspace)}", "~", 20_000)
            actionError = if (r.ok) null
            else getApplication<Application>().getString(
                R.string.env_workspace_err,
                r.error ?: r.stderr.lineSequence().firstOrNull { it.isNotBlank() } ?: "exit ${r.exitCode}",
            )
            recheck()
        }
    }
}
