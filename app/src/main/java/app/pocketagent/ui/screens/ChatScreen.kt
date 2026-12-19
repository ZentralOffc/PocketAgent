package app.pocketagent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.pocketagent.graph
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextOverflow
import app.pocketagent.ui.components.IconBtn
import app.pocketagent.ui.components.Hairline
import app.pocketagent.ui.components.LogoMark
import app.pocketagent.ui.components.OutlineButton
import app.pocketagent.ui.components.Pocket
import app.pocketagent.ui.components.PrimaryButton
import app.pocketagent.ui.theme.LogoGradient
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    onSettings: () -> Unit,
    onPreview: () -> Unit,
    vm: ChatViewModel = viewModel(),
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        val g = ctx.graph
        g.handoff?.let { vm.input = vm.input + it; g.handoff = null }
    }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showTerminal by remember { mutableStateOf(false) }
    var showModels by remember { mutableStateOf(false) }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.widthIn(max = 336.dp),
                drawerContainerColor = Pa.c.bg,
            ) {
                FilesDrawer(onAsk = { snippet ->
                    vm.input = vm.input + snippet
                    scope.launch { drawer.close() }
                })
            }
        },
        scrimColor = Pa.c.scrim,
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                name = vm.projectName, backend = vm.backendLabel, model = vm.planner.model,
                onMenu = { scope.launch { drawer.open() } },
                onModel = { showModels = true },
                onPreview = onPreview,
                onTerminal = { showTerminal = true },
                onSettings = onSettings,
                onNew = vm::newChat,
            )
            Hairline()
            val listState = rememberLazyListState()
            LaunchedEffect(vm.items.size, vm.waiting) {
                val n = vm.items.size + if (vm.waiting || vm.pendingApproval != null) 1 else 0
                if (n > 0) listState.animateScrollToItem(n - 1)
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (vm.items.isEmpty()) item {
                    EmptyChat(
                        project = vm.projectName,
                        onPick = { vm.input = it },
                        modifier = Modifier.fillParentMaxHeight(0.9f),
                    )
                }
                items(vm.items) { item -> ChatItemView(item, vm.planner.model) }
                if (vm.waiting) item { TypingBubble() }
                else vm.pendingApproval?.let { a ->
                    item { ApprovalPocket(a, onDeny = { vm.resolveApproval(false) }, onAllow = { vm.resolveApproval(true) }) }
                }
            }
            Composer(vm)
        }
    }

    if (showTerminal) {
        ModalBottomSheet(
            onDismissRequest = { showTerminal = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Pa.c.bg,
            scrimColor = Pa.c.scrim,
        ) { TerminalSheet() }
    }
    if (showModels) {
        ModalBottomSheet(
            onDismissRequest = { showModels = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Pa.c.bg,
            scrimColor = Pa.c.scrim,
        ) {
            ModelPickerSheet(
                rows = vm.pickRows(), planner = vm.planner, executor = vm.executor,
                favorites = vm.favorites, onToggleFav = vm::toggleFavorite,
                onPick = { role, ref -> vm.pickModel(role, ref) },
            )
        }
    }
}

@Composable
private fun TopBar(
    name: String, backend: String, model: String,
    onMenu: () -> Unit, onModel: () -> Unit, onPreview: () -> Unit,
    onTerminal: () -> Unit, onSettings: () -> Unit, onNew: () -> Unit,
) {
    var more by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icons.Outlined.Menu, "Buka berkas", onMenu)
        Column(
            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button, onClick = onModel)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Text(name, color = Pa.c.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(backend, color = Pa.c.acc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    model, color = Pa.c.mute, fontSize = 12.sp, fontFamily = MonoFamily, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp, end = 4.dp, ),
                )
            }
        }
        IconBtn(Icons.Outlined.Language, "Pratinjau", onPreview)
        IconBtn(Icons.Outlined.Terminal, "Terminal", onTerminal)
        Box {
            IconBtn(Icons.Outlined.MoreVert, "Menu lainnya", { more = true })
            DropdownMenu(expanded = more, onDismissRequest = { more = false }, containerColor = Pa.c.panel) {
                DropdownMenuItem(text = { Text("Obrolan baru", color = Pa.c.ink) }, onClick = { more = false; onNew() })
                DropdownMenuItem(text = { Text("Pengaturan", color = Pa.c.ink) }, onClick = { more = false; onSettings() })
            }
        }
    }
}

@Composable
private fun EmptyChat(project: String, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val ideas = listOf(
        "Jelaskan struktur proyek ini",
        "Jalankan tes dan perbaiki yang gagal",
        "Tulis README untuk proyek ini",
    )
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
        LogoMark(56.dp)
        Text("Mau mengerjakan apa?", color = Pa.c.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
        Text("Agent bekerja di folder $project.", color = Pa.c.mute, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))
        Hairline(color = Pa.c.ink)
        ideas.forEach { idea ->
            Column {
                Text(
                    idea, color = Pa.c.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .clickable(role = Role.Button) { onPick(idea) }
                        .padding(vertical = 14.dp),
                )
                Hairline()
            }
        }
    }
}

@Composable
private fun ChatItemView(item: ChatItem, model: String) {
    when (item) {
        is ChatItem.User -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Pocket(Modifier.widthIn(max = 300.dp), fill = Pa.c.tint) {
                Text(item.text, color = Pa.c.ink, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
        is ChatItem.Agent -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LogoMark(20.dp)
                Text(model, color = Pa.c.mute, fontSize = 12.sp, fontFamily = MonoFamily)
            }
            Text(item.text, color = Pa.c.ink, fontSize = 15.sp, lineHeight = 23.sp)
        }
        is ChatItem.Diff -> DiffPocket(item)
        is ChatItem.Step -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (item.ok) "ok" else "gagal", color = if (item.ok) Pa.c.acc else Pa.c.dan, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = MonoFamily)
            Text(item.text, color = Pa.c.mute, fontSize = 13.sp, maxLines = 2)
        }
        is ChatItem.Approval -> ApprovalPocket(item, {}, {})
    }
}

@Composable
private fun DiffPocket(d: ChatItem.Diff) {
    var decided by remember { mutableStateOf<String?>(null) }
    Pocket(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(d.file, color = Pa.c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = MonoFamily, modifier = Modifier.weight(1f))
            Text("+${d.added}", color = Pa.c.addInk, fontSize = 12.sp, fontFamily = MonoFamily, fontWeight = FontWeight.Bold)
            Text("  -${d.removed}", color = Pa.c.delInk, fontSize = 12.sp, fontFamily = MonoFamily, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.padding(top = 10.dp).clip(RoundedCornerShape(6.dp))) {
            d.lines.forEach { l ->
                val (bg, fg, mark) = when (l.kind) {
                    DiffLine.Kind.Add -> Triple(Pa.c.addBg, Pa.c.addInk, "+")
                    DiffLine.Kind.Del -> Triple(Pa.c.delBg, Pa.c.delInk, "-")
                    DiffLine.Kind.Context -> Triple(Color.Transparent, Pa.c.mute, " ")
                }
                Text("$mark ${l.text}", color = fg, fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 18.sp,
                    modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
        if (!d.reviewable) {
            Text("Diterapkan", color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        } else if (decided == null) {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlineButton("Batalkan", { decided = "Dibatalkan" }, Modifier.weight(1f))
                PrimaryButton("Terima", { decided = "Diterima" }, Modifier.weight(1f))
            }
        } else {
            Text(decided!!, color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun ApprovalPocket(a: ChatItem.Approval, onDeny: () -> Unit, onAllow: () -> Unit) {
    Pocket(Modifier.fillMaxWidth(), focal = true) {
        Text(a.title, color = Pa.c.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text("Perintah ini mengubah repositori jarak jauh.", color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        Text(a.command, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 13.sp,
            modifier = Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Pa.c.tint).padding(10.dp))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton("Tolak", onDeny, Modifier.weight(1f))
            PrimaryButton("Izinkan", onAllow, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TypingBubble() {
    val t = rememberInfiniteTransition(label = "typing")
    val colors = listOf(Color(0xFF00D68F), Color(0xFF1FB6E8), Color(0xFF6D4AFF))
    Row(
        Modifier.semantics { contentDescription = "Agent sedang berpikir" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LogoMark(20.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            colors.forEachIndexed { i, c ->
                val a by t.animateFloat(
                    0.3f, 1f,
                    infiniteRepeatable(tween(600, delayMillis = i * 150), RepeatMode.Reverse),
                    label = "dot$i",
                )
                Box(Modifier.size(7.dp).alpha(a).clip(RoundedCornerShape(2.dp)).background(c))
            }
        }
        Text("Agent sedang berpikir", color = Pa.c.mute, fontSize = 13.sp)
    }
}

@Composable
private fun Composer(vm: ChatViewModel) {
    val canSend = vm.input.isNotBlank()
    Column(Modifier.fillMaxWidth().background(Pa.c.bg)) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Pa.c.line, RoundedCornerShape(14.dp))
                    .background(Pa.c.panel)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = vm.input, onValueChange = { vm.input = it },
                    textStyle = TextStyle(color = Pa.c.ink, fontSize = 15.sp, lineHeight = 21.sp),
                    cursorBrush = SolidColor(Pa.c.acc),
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (vm.input.isEmpty()) Text("Minta agent mengerjakan sesuatu", color = Pa.c.mute, fontSize = 15.sp)
            }
            val active = vm.waiting || canSend
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (active) Pa.c.btn else Pa.c.line)
                    .clickable(enabled = active, role = Role.Button) { if (vm.waiting) vm.stop() else vm.send() },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    if (vm.waiting) Icons.Filled.Stop else Icons.AutoMirrored.Filled.Send,
                    contentDescription = if (vm.waiting) "Hentikan" else "Kirim",
                    tint = if (active) Pa.c.btnInk else Pa.c.mute,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
