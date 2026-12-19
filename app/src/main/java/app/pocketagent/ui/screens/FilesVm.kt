package app.pocketagent.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pocketagent.backend.q
import app.pocketagent.graph
import kotlinx.coroutines.launch

data class FileEntry(val path: String, val name: String, val depth: Int, val dir: Boolean)

sealed interface Viewer {
    data object None : Viewer
    data object Loading : Viewer
    data class Text(val path: String, val lines: List<String>, val clipped: Boolean) : Viewer
    data class Message(val text: String) : Viewer
}

class FilesVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    private val ignore = setOf(".git", "node_modules", "__pycache__", ".gradle", "build", ".idea")

    val root get() = g.store.workspace
    private val children = mutableStateMapOf<String, List<FileEntry>>()
    private val expanded = mutableStateListOf<String>()
    var treeLoading by mutableStateOf(false)
    var treeError by mutableStateOf<String?>(null)

    var viewer by mutableStateOf<Viewer>(Viewer.None)
    var selStart by mutableStateOf(0)   // 1-based, 0 = nothing selected
    var selEnd by mutableStateOf(0)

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

    fun reload() {
        children.clear(); expanded.clear(); treeError = null
        viewModelScope.launch { g.ensureWorkspace(); load(root, 0) }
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
                treeError = r.error ?: r.stderr.lineSequence().firstOrNull { it.isNotBlank() } ?: "Gagal membaca folder"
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
        viewer = Viewer.Loading; selStart = 0; selEnd = 0
        viewModelScope.launch {
            viewer = try {
                // Size guard before pulling a big file through Binder/SFTP.
                val size = g.backend().run("wc -c < ${q(e.path)}", "~", 10_000).stdout.trim().toLongOrNull() ?: 0L
                if (size > 400_000) Viewer.Message("Berkas terlalu besar untuk ditampilkan (${size / 1024} KB).")
                else {
                    val text = g.backend().readFile(e.path)
                    if (text.contains('\u0000')) Viewer.Message("Berkas biner tidak bisa ditampilkan.")
                    else {
                        val all = text.lines()
                        Viewer.Text(e.path, all.take(2_000), clipped = all.size > 2_000)
                    }
                }
            } catch (ex: Exception) {
                Viewer.Message("Gagal membuka berkas. ${ex.message.orEmpty()}")
            }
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

    /** Text to drop into the chat input for the selected block. */
    fun askAboutSelection(): String? {
        val v = viewer as? Viewer.Text ?: return null
        if (selStart == 0) return null
        val code = v.lines.subList(selStart - 1, selEnd).joinToString("\n")
        val rel = v.path.removePrefix(root.trimEnd('/') + "/")
        return "Tentang $rel baris $selStart-$selEnd:\n```\n$code\n```\n"
    }
}
