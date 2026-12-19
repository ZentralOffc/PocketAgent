package app.pocketagent.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pocketagent.R
import app.pocketagent.backend.q
import app.pocketagent.graph
import kotlinx.coroutines.launch

data class FileEntry(val path: String, val name: String, val depth: Int, val dir: Boolean)

sealed interface Viewer {
    data object None : Viewer
    data object Loading : Viewer
    data class Text(val path: String, val lines: List<String>, val clipped: Boolean) : Viewer
    data class Message(val path: String, val text: String) : Viewer
}

class FilesVm(private val app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    private val ignore = setOf(".git", "node_modules", "__pycache__", ".gradle", "build", ".idea")

    val root get() = g.store.workspace
    val backendLabel get() = g.backend().label
    private val children = mutableStateMapOf<String, List<FileEntry>>()
    private val expanded = mutableStateListOf<String>()
    var treeLoading by mutableStateOf(false)
    var treeError by mutableStateOf<String?>(null)

    /** Git info for the workspace. Null branch means not a git repo. */
    var branch by mutableStateOf<String?>(null)
    val gitStatus = mutableStateMapOf<String, String>()

    var viewer by mutableStateOf<Viewer>(Viewer.None)
    var selStart by mutableStateOf(0)   // 1-based, 0 = nothing selected
    var selEnd by mutableStateOf(0)

    var editing by mutableStateOf(false)
    var draft by mutableStateOf("")
    var saving by mutableStateOf(false)
    var saveError by mutableStateOf<String?>(null)

    /** Flattened visible rows. */
    fun rows(): List<FileEntry> {
        val out = ArrayList<FileEntry>()
        fun walk(dir: String) {
            children[dir]?.forEach { e ->
                out += e
                if (e.dir && e.path in expanded) walk(e.path)
            }
        }
        walk(root)
        return out
    }

    fun isExpanded(path: String) = path in expanded
    val loaded get() = children.containsKey(root)
    fun rel(path: String) = path.removePrefix(root.trimEnd('/') + "/")

    fun reload() {
        children.clear(); expanded.clear(); treeError = null
        viewModelScope.launch { g.ensureWorkspace(); load(root, 0); loadGit() }
    }

    private suspend fun loadGit() {
        gitStatus.clear(); branch = null
        val cmd = "cd ${q(root)} && git rev-parse --is-inside-work-tree >/dev/null 2>&1 && " +
            "{ echo \"B:\$(git branch --show-current)\"; git status --porcelain; }"
        val r = g.backend().run(cmd, "~", 20_000)
        if (!r.ok) return
        r.stdout.lines().forEach { l ->
            if (l.startsWith("B:")) branch = l.removePrefix("B:").ifBlank { "HEAD" }
            else if (l.length > 3) {
                val code = l.substring(0, 2).trim().ifEmpty { "M" }
                gitStatus[l.substring(3).trim().trim('"')] = if (code == "??") "U" else code.take(1)
            }
        }
    }

    fun toggle(e: FileEntry) {
        if (e.path in expanded) { expanded.remove(e.path); return }
        expanded.add(e.path)
        if (!children.containsKey(e.path)) load(e.path, e.depth + 1)
    }

    private fun load(dir: String, depth: Int) {
        treeLoading = true
        viewModelScope.launch {
            val r = g.backend().run("ls -1Ap -- ${q(dir)}", "~", 20_000)
            if (!r.ok) {
                treeError = r.error ?: r.stderr.lineSequence().firstOrNull { it.isNotBlank() }
                    ?: app.getString(R.string.files_err_read)
            } else {
                val list = r.stdout.lines().filter { it.isNotBlank() }.map { it.trim() }
                    .filter { it.trimEnd('/') !in ignore }
                    .map { n ->
                        val isDir = n.endsWith("/"); val name = n.trimEnd('/')
                        FileEntry(dir.trimEnd('/') + "/" + name, name, depth, isDir)
                    }
                    .sortedWith(compareByDescending<FileEntry> { it.dir }.thenBy { it.name.lowercase() })
                children[dir] = list
            }
            treeLoading = false
        }
    }

    fun open(e: FileEntry) {
        viewer = Viewer.Loading; selStart = 0; selEnd = 0; editing = false; saveError = null
        viewModelScope.launch {
            viewer = try {
                // Size guard before pulling a big file through Binder/SFTP.
                val size = g.backend().run("wc -c < ${q(e.path)}", "~", 10_000).stdout.trim().toLongOrNull() ?: 0L
                if (size > 400_000) Viewer.Message(e.path, app.getString(R.string.files_too_big, size / 1024))
                else {
                    val text = g.backend().readFile(e.path)
                    if (text.contains('\u0000')) Viewer.Message(e.path, app.getString(R.string.files_binary))
                    else {
                        val all = text.lines()
                        Viewer.Text(e.path, all.take(2_000), clipped = all.size > 2_000)
                    }
                }
            } catch (ex: Exception) {
                Viewer.Message(e.path, app.getString(R.string.files_err_open, ex.message.orEmpty()))
            }
        }
    }

    fun close() { viewer = Viewer.None; editing = false; saveError = null; selStart = 0; selEnd = 0 }

    fun startEdit() {
        val v = viewer as? Viewer.Text ?: return
        if (v.clipped) return
        draft = v.lines.joinToString("\n"); editing = true; saveError = null
    }

    fun cancelEdit() { editing = false; saveError = null }

    fun save() {
        val v = viewer as? Viewer.Text ?: return
        if (saving) return
        saving = true; saveError = null
        viewModelScope.launch {
            try {
                g.backend().writeFile(v.path, draft)
                viewer = Viewer.Text(v.path, draft.lines(), clipped = false)
                editing = false
                loadGit()
            } catch (ex: Exception) {
                saveError = app.getString(R.string.files_err_save, ex.message.orEmpty())
            }
            saving = false
        }
    }

    fun tapLine(n: Int) {
        // First tap selects one line, a later tap below it extends the range, tap on the start clears.
        when {
            selStart == 0 || n < selStart -> { selStart = n; selEnd = n }
            n == selStart && selEnd == selStart -> { selStart = 0; selEnd = 0 }
            else -> selEnd = n
        }
    }

    /** Text for the chat input: the selected block, or the whole file path when nothing is selected. */
    fun askAbout(): String? {
        val v = viewer as? Viewer.Text ?: (viewer as? Viewer.Message)?.let {
            return app.getString(R.string.files_ask_file, rel(it.path))
        } ?: return null
        val rel = rel(v.path)
        if (selStart == 0) return app.getString(R.string.files_ask_file, rel)
        val code = v.lines.subList(selStart - 1, selEnd).joinToString("\n")
        return app.getString(R.string.files_ask_lines, rel, selStart, selEnd, code)
    }

    /** Kept for older callers. Null when no lines are selected. */
    fun askAboutSelection(): String? = if (selStart == 0) null else askAbout()
}
