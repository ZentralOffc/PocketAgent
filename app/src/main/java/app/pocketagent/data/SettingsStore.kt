package app.pocketagent.data

import android.content.Context
import app.pocketagent.agent.ModelRef
import app.pocketagent.llm.ApiFormat
import app.pocketagent.llm.ProviderConfig
import app.pocketagent.llm.ProviderRouter
import org.json.JSONArray
import org.json.JSONObject

data class SshHost(
    val id: String, val name: String, val host: String, val port: Int, val user: String,
    val usesKey: Boolean, val production: Boolean = false,
)

/**
 * Non-secret settings in SharedPreferences. Secrets (API keys, SSH passwords, private keys) never
 * land here: they go through KeyStoreVault under ids like "deepseek" or "ssh:<hostId>".
 */
class SettingsStore(ctx: Context) {
    private val p = ctx.getSharedPreferences("pa_settings", Context.MODE_PRIVATE)

    // ---- providers ----
    fun custom(): List<ProviderConfig> = arr("custom").map {
        ProviderConfig(
            it.getString("id"), it.getString("name"), it.getString("baseUrl"),
            ApiFormat.valueOf(it.getString("format")), custom = true,
        )
    }
    fun saveCustom(list: List<ProviderConfig>) = put("custom", JSONArray(list.map {
        JSONObject().put("id", it.id).put("name", it.name).put("baseUrl", it.baseUrl).put("format", it.format.name)
    }))
    fun isEnabled(id: String, default: Boolean) = p.getBoolean("on:$id", default)
    fun setEnabled(id: String, on: Boolean) = p.edit().putBoolean("on:$id", on).apply()

    fun models(id: String): List<String> {
        val raw = p.getString("models:$id", null)
            ?: return if (id == "deepseek") listOf("deepseek-chat", "deepseek-reasoner") else emptyList()
        return JSONArray(raw).let { a -> (0 until a.length()).map(a::getString) }
    }
    fun setModels(id: String, models: List<String>) = p.edit().putString("models:$id", JSONArray(models).toString()).apply()

    /** Built-in plus custom, with enabled flag and model list resolved. */
    fun allProviders(hasKey: (String) -> Boolean): List<ProviderConfig> =
        ProviderRouter.BuiltIn.map { it.copy(enabled = isEnabled(it.id, hasKey(it.id)), models = models(it.id)) } +
            custom().map { it.copy(enabled = isEnabled(it.id, true), models = models(it.id)) }

    // ---- roles ----
    var planner: ModelRef
        get() = ref("planner") ?: ModelRef("deepseek", "deepseek-reasoner")
        set(v) = setRef("planner", v)
    var executor: ModelRef
        get() = ref("executor") ?: ModelRef("deepseek", "deepseek-chat")
        set(v) = setRef("executor", v)
    private fun ref(k: String) = p.getString("role:$k", null)?.split("|", limit = 2)?.takeIf { it.size == 2 }?.let { ModelRef(it[0], it[1]) }
    private fun setRef(k: String, v: ModelRef) = p.edit().putString("role:$k", "${v.providerId}|${v.model}").apply()

    var favorites: Set<String>
        get() = p.getStringSet("favs", emptySet()) ?: emptySet()
        set(v) = p.edit().putStringSet("favs", v).apply()

    // ---- workspace ----
    var workspace: String
        get() = p.getString("workspace", null)?.trim()?.ifBlank { null } ?: DEFAULT_WORKSPACE
        set(v) = p.edit().putString("workspace", v).apply()

    // ---- ssh ----
    fun hosts(): List<SshHost> = arr("hosts").map {
        SshHost(it.getString("id"), it.getString("name"), it.getString("host"), it.getInt("port"),
            it.getString("user"), it.getBoolean("usesKey"), it.optBoolean("production"))
    }
    fun saveHosts(list: List<SshHost>) = put("hosts", JSONArray(list.map {
        JSONObject().put("id", it.id).put("name", it.name).put("host", it.host).put("port", it.port)
            .put("user", it.user).put("usesKey", it.usesKey).put("production", it.production)
    }))
    /** Null means run locally in Termux. */
    var activeHostId: String?
        get() = p.getString("activeHost", null)
        set(v) = p.edit().putString("activeHost", v).apply()
    var knownHosts: String
        get() = p.getString("knownHosts", "") ?: ""
        set(v) = p.edit().putString("knownHosts", v).apply()

    /** "light" (default), "dark" or "system". */
    var themeMode: String
        get() = p.getString("theme", "light") ?: "light"
        set(v) = p.edit().putString("theme", v).apply()

    // ---- github ----
    var githubLogin: String?
        get() = p.getString("ghLogin", null)
        set(v) = p.edit().putString("ghLogin", v).apply()

    private fun arr(k: String): List<JSONObject> =
        JSONArray(p.getString(k, "[]")).let { a -> (0 until a.length()).map(a::getJSONObject) }
    private fun put(k: String, a: JSONArray) = p.edit().putString(k, a.toString()).apply()

    companion object { const val DEFAULT_WORKSPACE = "~/projects/app" }
}
