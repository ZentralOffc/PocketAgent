package app.pocketagent

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.pocketagent.backend.ExecutionBackend
import app.pocketagent.backend.SshBackend
import app.pocketagent.backend.TermuxLocalBackend
import app.pocketagent.data.SettingsStore
import app.pocketagent.data.SshHost
import app.pocketagent.llm.KeyStoreVault
import app.pocketagent.llm.ProviderRouter

class AppGraph(ctx: Context) {
    /** Text handed from another screen (e.g. Preview console errors) to the chat input. */
    var handoff by androidx.compose.runtime.mutableStateOf<String?>(null)

    val vault = KeyStoreVault(ctx)
    val store = SettingsStore(ctx)
    val router = ProviderRouter({ store.allProviders(vault::has) }, vault::get)
    val termux = TermuxLocalBackend(ctx)
    /** Chat shown in the Agent tab. Null means a fresh, unsaved chat. */
    var activeChatId by androidx.compose.runtime.mutableStateOf<String?>(null)
    val chats = app.pocketagent.data.ChatStore(ctx)
    var themeMode by androidx.compose.runtime.mutableStateOf(store.themeMode)
        private set
    fun setTheme(mode: String) { store.themeMode = mode; themeMode = mode }

    fun activeHost(): SshHost? = store.activeHostId?.let { id -> store.hosts().firstOrNull { it.id == id } }
    /** Creates the project folder on the active backend when it is missing. Safe to call repeatedly. */
    suspend fun ensureWorkspace(): Boolean =
        backend().run("mkdir -p ${app.pocketagent.backend.q(store.workspace)}", "~", 20_000).ok

    fun backend(): ExecutionBackend = activeHost()?.let { SshBackend(it, vault, store) } ?: termux
}

class PocketApp : Application() {
    lateinit var graph: AppGraph
        private set
    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}

val Context.graph: AppGraph get() = (applicationContext as PocketApp).graph
