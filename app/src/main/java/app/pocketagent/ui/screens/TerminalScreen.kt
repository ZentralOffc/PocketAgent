package app.pocketagent.ui.screens

import app.pocketagent.backend.q as pocketQ
import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.R
import app.pocketagent.graph
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.theme.DarkPa
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One command and its output. Streams are kept apart so stderr can be coloured. */
class TermEntry(val command: String) {
    var stdout by mutableStateOf("")
    var stderr by mutableStateOf("")
    /** Null while running. */
    var exit by mutableStateOf<Int?>(null)
    var note by mutableStateOf<String?>(null)
}

class TerminalVm(private val app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    val entries = mutableStateListOf<TermEntry>()
    private val history = ArrayList<String>()
    private var histPos = -1
    private var job: Job? = null
    var running by mutableStateOf(false)
        private set

    val backendLabel get() = g.backend().label
    val workspace get() = g.store.workspace

    private fun totalChars() = entries.sumOf { it.stdout.length + it.stderr.length + it.command.length }

    private fun trim() {
        // Keep the whole scrollback under ~200 KB by dropping the oldest finished entries.
        while (entries.size > 1 && totalChars() > MAX_CHARS && entries.first().exit != null) entries.removeAt(0)
    }

    fun run(command: String) {
        val cmd = command.trim()
        if (cmd.isEmpty() || running) return
        if (history.lastOrNull() != cmd) history += cmd
        histPos = -1
        val e = TermEntry(cmd)
        entries += e
        running = true
        job = viewModelScope.launch {
            try {
                g.ensureWorkspace()
                val r = g.backend().run("cd ${pocketQ(g.store.workspace)} && $cmd", "~", 600_000)
                e.stdout = r.stdout.takeLast(PER_RESULT)
                e.stderr = r.stderr.takeLast(PER_RESULT)
                if (r.truncated) e.note = app.getString(R.string.terminal_truncated)
                if (r.error != null) {
                    e.note = r.error
                    e.exit = -1
                } else e.exit = r.exitCode
            } catch (ex: kotlinx.coroutines.CancellationException) {
                e.note = app.getString(R.string.terminal_cancelled)
                e.exit = 130
                throw ex
            } catch (ex: Exception) {
                e.note = ex.message ?: app.getString(R.string.terminal_failed)
                e.exit = -1
            } finally {
                running = false
                trim()
            }
        }
    }

    /** Stops waiting for the command. A remote process may keep running until it ends by itself. */
    fun cancel() { job?.cancel() }

    fun clear() { if (!running) entries.clear() }

    fun previous(current: String): String? {
        if (history.isEmpty()) return null
        histPos = if (histPos == -1) history.lastIndex else maxOf(0, histPos - 1)
        return history[histPos]
    }

    fun next(): String? {
        if (histPos == -1) return null
        histPos++
        return if (histPos > history.lastIndex) { histPos = -1; "" } else history[histPos]
    }

    companion object {
        private const val MAX_CHARS = 200_000
        private const val PER_RESULT = 60_000
    }
}

@Composable
fun TerminalScreen(vm: TerminalVm = viewModel()) {
    // The terminal panel stays dark whatever the app theme is.
    val d = DarkPa
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var ctrl by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Follow output as new entries and results arrive.
    val last = vm.entries.lastOrNull()
    LaunchedEffect(vm.entries.size, last?.stdout?.length, last?.stderr?.length, last?.exit) {
        if (vm.entries.isNotEmpty()) listState.animateScrollToItem(vm.entries.lastIndex)
    }

    fun setInput(s: String) { input = TextFieldValue(s, TextRange(s.length)) }
    fun submit() { if (!vm.running) { vm.run(input.text); setInput("") } }

    Column(Modifier.fillMaxSize()) {
        PaTopBar(
            title = stringResource(R.string.tab_terminal),
            subtitle = vm.backendLabel + " " + vm.workspace,
        )
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp)).background(d.bg)
                .border(1.dp, d.line, RoundedCornerShape(16.dp)),
        ) {
            if (vm.entries.isEmpty()) {
                Text(
                    stringResource(R.string.terminal_empty), color = d.mute, fontSize = 13.sp, lineHeight = 19.sp,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
                    items(vm.entries.size) { i ->
                        val e = vm.entries[i]
                        Column(Modifier.padding(bottom = 12.dp)) {
                            Text(
                                androidx.compose.ui.text.buildAnnotatedString {
                                    pushStyle(androidx.compose.ui.text.SpanStyle(color = d.acc, fontWeight = FontWeight.Medium))
                                    append("$ ")
                                    pop()
                                    append(e.command)
                                },
                                color = d.ink, fontFamily = MonoFamily, fontSize = 13.sp, lineHeight = 19.sp,
                            )
                            if (e.stdout.isNotEmpty()) Text(e.stdout.trimEnd('\n'), color = d.ink, fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 18.sp)
                            if (e.stderr.isNotEmpty()) Text(e.stderr.trimEnd('\n'), color = d.warn, fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 18.sp)
                            e.note?.let { Text(it, color = d.mute, fontFamily = MonoFamily, fontSize = 12.sp) }
                            val x = e.exit
                            when {
                                x == null -> Text(stringResource(R.string.terminal_running), color = d.mute, fontFamily = MonoFamily, fontSize = 12.sp)
                                x != 0 -> Text(stringResource(R.string.terminal_exit, x), color = d.dan, fontFamily = MonoFamily, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Quick keys
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickKey("Ctrl", on = ctrl, desc = stringResource(R.string.terminal_key_ctrl)) { ctrl = !ctrl }
            QuickKey("Tab", desc = stringResource(R.string.terminal_key_tab)) {
                val t = input.text; val at = input.selection.start
                val s = t.substring(0, at) + "  " + t.substring(at)
                input = TextFieldValue(s, TextRange(at + 2))
            }
            QuickKey("Esc", desc = stringResource(R.string.terminal_key_esc)) { ctrl = false; setInput("") }
            QuickKey(icon = Icons.Outlined.ArrowUpward, desc = stringResource(R.string.terminal_key_prev)) { vm.previous(input.text)?.let(::setInput) }
            QuickKey(icon = Icons.Outlined.ArrowDownward, desc = stringResource(R.string.terminal_key_next)) { vm.next()?.let(::setInput) }
        }

        // Input row
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
                .heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(d.bg)
                .border(1.dp, if (ctrl) d.acc else d.line, RoundedCornerShape(14.dp))
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$", color = d.acc, fontFamily = MonoFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Box(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 12.dp)) {
                BasicTextField(
                    value = input,
                    onValueChange = { nv ->
                        if (ctrl && nv.text.length == input.text.length + 1) {
                            // Ctrl armed: the next typed letter is a control key, not text.
                            val ch = nv.text.getOrNull(nv.selection.start - 1)?.lowercaseChar()
                            ctrl = false
                            when (ch) {
                                'c' -> vm.cancel()
                                'l' -> vm.clear()
                                'u' -> setInput("")
                                else -> Unit
                            }
                        } else input = nv
                    },
                    singleLine = true,
                    textStyle = TextStyle(color = d.ink, fontFamily = MonoFamily, fontSize = 14.sp),
                    cursorBrush = SolidColor(d.acc),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { submit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (input.text.isEmpty()) {
                    Text(stringResource(R.string.terminal_hint), color = d.mute, fontFamily = MonoFamily, fontSize = 14.sp)
                }
            }
            val sendDesc = stringResource(if (vm.running) R.string.terminal_stop else R.string.terminal_run)
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(if (vm.running) d.dan else d.acc)
                    .clickable(role = Role.Button) { if (vm.running) vm.cancel() else submit() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (vm.running) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.Send, sendDesc,
                    tint = d.bg, modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickKey(
    label: String? = null, desc: String, on: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit,
) {
    val d = DarkPa
    Box(
        Modifier.widthIn(min = 52.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
            .background(if (on) d.acc else d.panel)
            .border(1.dp, if (on) d.acc else d.line, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, desc, tint = d.ink, modifier = Modifier.size(20.dp))
        else Text(
            label.orEmpty(), color = if (on) d.bg else d.ink, fontFamily = MonoFamily, fontSize = 13.sp,
            fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}
