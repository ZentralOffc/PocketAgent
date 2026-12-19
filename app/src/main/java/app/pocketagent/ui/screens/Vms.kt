package app.pocketagent.ui.screens

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pocketagent.LocaleHelper
import app.pocketagent.R
import app.pocketagent.agent.ModelRef
import app.pocketagent.github.GithubAuth
import app.pocketagent.graph
import app.pocketagent.llm.ApiFormat
import app.pocketagent.llm.OpenAiCompatClient
import app.pocketagent.llm.ProviderConfig
import app.pocketagent.llm.ProviderRouter
import kotlinx.coroutines.launch
import java.util.UUID

/** String lookup that follows the in-app language, not only the system one. */
private fun Application.str(@StringRes id: Int, vararg args: Any): String =
    LocaleHelper.wrap(this).getString(id, *args)

/* ---------- Providers list ---------- */

data class ProviderRow(val cfg: ProviderConfig, val hasKey: Boolean)

class ProvidersVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    var rows by mutableStateOf(emptyList<ProviderRow>())
    var planner by mutableStateOf<ModelRef?>(null)
    var executor by mutableStateOf<ModelRef?>(null)

    fun refresh() {
        rows = g.store.allProviders(g.vault::has).map { ProviderRow(it, g.vault.has(it.id)) }
        planner = g.store.planner
        executor = g.store.executor
    }

    fun toggle(id: String, on: Boolean) { g.store.setEnabled(id, on); refresh() }

    /** Models the user can pick for a role: enabled providers only. */
    fun pickable(): List<Pair<ProviderConfig, String>> =
        rows.map { it.cfg }.filter { it.enabled }.flatMap { p -> p.models.map { p to it } }

    /** role 0 = planner, 1 = executor. */
    fun pick(role: Int, ref: ModelRef) {
        if (role == 0) g.store.planner = ref else g.store.executor = ref
        refresh()
    }

    init { refresh() }
}

/* ---------- Provider picker ---------- */

/** Built-in providers not yet added. */
fun availableBuiltIns(app: Application): List<ProviderConfig> =
    ProviderRouter.BuiltIn.filter { it.id !in app.graph.store.addedIds }

/* ---------- Provider form (new built-in, new custom, edit) ---------- */

class ProviderFormVm(app: Application, private val presetId: String?, private val editId: String?) : AndroidViewModel(app) {
    private val g = app.graph
    private val existing = editId?.let { id -> g.store.allProviders(g.vault::has).firstOrNull { it.id == id } }
    private val preset = if (existing != null) null else ProviderRouter.BuiltIn.firstOrNull { it.id == presetId }
    private val base = existing ?: preset

    /** Built-in providers have a fixed URL and name. Custom ones are editable. */
    val isBuiltIn = base != null && !base.custom
    val isEdit = existing != null
    /** Id this provider is saved under. Custom providers get one on first save. */
    private val fixedId: String? = editId ?: preset?.id

    var format by mutableStateOf(base?.format ?: ApiFormat.OpenAI)
    var name by mutableStateOf(base?.name ?: "")
    var baseUrl by mutableStateOf(base?.baseUrl ?: "")
    var key by mutableStateOf("")
    val hasStoredKey = editId != null && g.vault.has(editId)

    /** Ids the provider reported. Tap to add to [picked]. */
    val available = mutableStateListOf<String>()
    val picked = mutableStateListOf<String>().apply { addAll(existing?.models.orEmpty()) }
    var manual by mutableStateOf("")
    var status by mutableStateOf<String?>(null)
    var statusIsError by mutableStateOf(false)
    var busy by mutableStateOf(false)

    /** First problem that blocks saving, or null. Shown only after a save attempt. */
    private fun problem(): String? = with(getApplication<Application>()) {
        when {
            !isBuiltIn && name.isBlank() -> str(R.string.provider_err_name)
            !isBuiltIn && !(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) -> str(R.string.provider_err_url)
            format != ApiFormat.OpenAI -> str(R.string.provider_err_format)
            key.isBlank() && !hasStoredKey -> str(R.string.provider_err_key)
            else -> null
        }
    }

    fun addManual() {
        val m = manual.trim()
        if (m.isNotEmpty() && m !in picked) picked.add(m)
        manual = ""
    }

    fun toggleAvailable(id: String) { if (id in picked) picked.remove(id) else picked.add(id) }

    fun fetchModels() {
        val app = getApplication<Application>()
        if (baseUrl.isBlank()) { status = app.str(R.string.provider_err_url_first); statusIsError = true; return }
        busy = true; status = null
        viewModelScope.launch {
            val k = key.ifBlank { editId?.let(g.vault::get) }
            runCatching { OpenAiCompatClient(baseUrl.trim()) { k }.listModels() }
                .onSuccess { list ->
                    available.clear(); available.addAll(list)
                    status = app.str(R.string.provider_connected, list.size); statusIsError = false
                }
                .onFailure {
                    status = app.str(R.string.provider_fetch_failed, it.message ?: it.javaClass.simpleName)
                    statusIsError = true
                }
            busy = false
        }
    }

    /** Returns true when saved. On false, [status] says what to fix. */
    fun save(): Boolean {
        problem()?.let { status = it; statusIsError = true; return false }
        // A model typed but not yet added still counts.
        if (manual.isNotBlank()) addManual()
        val id = fixedId ?: (name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "custom" } +
            "-" + UUID.randomUUID().toString().take(4))
        if (isBuiltIn) {
            g.store.addProvider(id)
        } else {
            val others = g.store.custom().filter { it.id != id }
            g.store.saveCustom(others + ProviderConfig(id, name.trim(), baseUrl.trim(), format, custom = true))
        }
        if (key.isNotBlank()) g.vault.put(id, key.trim())
        g.store.setModels(id, picked.toList())
        g.store.setEnabled(id, true)
        return true
    }

    fun remove() {
        val id = fixedId ?: return
        g.store.removeProvider(id)
        g.vault.remove(id)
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
            if (!a.ghInstalled()) { message = getApplication<Application>().str(R.string.github_no_gh); return@launch }
            login = a.currentLogin(); g.store.githubLogin = login
        }
    }

    fun start(onOpenBrowser: () -> Unit) {
        val app = getApplication<Application>()
        busy = true; message = null; code = null
        viewModelScope.launch {
            val a = GithubAuth(g.backend())
            if (!a.ghInstalled()) {
                message = app.str(R.string.github_installing)
                if (!a.installGh()) { message = app.str(R.string.github_install_failed); busy = false; return@launch }
            }
            val c = a.begin()
            if (c == null) {
                val tail = a.lastLog()
                message = app.str(R.string.github_code_unreadable) + if (tail.isNotBlank()) "\n" + app.str(R.string.github_log_tail, tail) else ""
                busy = false; return@launch
            }
            code = c; message = app.str(R.string.github_copy_then_approve)
            onOpenBrowser()
            val who = a.awaitLogin()
            if (who != null) { login = who; g.store.githubLogin = who; message = null; code = null }
            else message = app.str(R.string.github_timeout)
            busy = false
        }
    }
}
