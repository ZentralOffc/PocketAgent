package app.pocketagent.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import app.pocketagent.ui.components.IconBtn
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.R
import app.pocketagent.graph
import app.pocketagent.ui.components.EmptyState
import app.pocketagent.ui.components.FilledButton
import app.pocketagent.ui.components.Hairline
import app.pocketagent.ui.components.IconBtn
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.StatusDot
import app.pocketagent.ui.components.TonalButton
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa
import app.pocketagent.ui.theme.SansFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    onOpenChats: () -> Unit,
    onAddProvider: () -> Unit,
    vm: ChatViewModel = viewModel(),
) {
    val ctx = LocalContext.current
    val g = ctx.graph
    val activeId = g.activeChatId
    LaunchedEffect(activeId) { vm.switchTo(activeId) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refresh()
        g.handoff?.let { vm.input = vm.input + it; g.handoff = null }
    }

    var showModels by remember { mutableStateOf(false) }
    var showAttach by remember { mutableStateOf(false) }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(vm::addAttachment) }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::addAttachment) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp -> bmp?.let(vm::addCameraBitmap) }

    Column(Modifier.fillMaxSize()) {
        PaTopBar(
            title = vm.title.ifBlank { vm.projectName },
            actions = {
                IconBtn(Icons.Outlined.Menu, stringResource(R.string.chat_open_chats), onOpenChats)
                IconBtn(Icons.Outlined.Add, stringResource(R.string.chat_new_chat), vm::newChat)
            },
        )
        // Environment and model. Tapping opens the model picker.
        Row(
            Modifier.padding(horizontal = 12.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { showModels = true }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusDot(if (vm.needsModels) Pa.c.warn else Pa.c.acc)
            Text(
                vm.backendLabel + "  " + (vm.planner?.model ?: stringResource(R.string.chat_pick_none)),
                color = Pa.c.mute, fontSize = 13.sp, fontFamily = MonoFamily, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.chat_model_change), tint = Pa.c.mute, modifier = Modifier.size(16.dp))
        }
        Hairline(Modifier.padding(top = 4.dp))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                vm.providerCount == 0 -> EmptyState(
                    title = stringResource(R.string.chat_empty_no_provider_title),
                    body = stringResource(R.string.chat_empty_no_provider_body),
                    actionLabel = stringResource(R.string.chat_empty_add_provider),
                    onAction = onAddProvider,
                    modifier = Modifier.align(Alignment.Center),
                )
                vm.items.isEmpty() && vm.needsModels -> EmptyState(
                    title = stringResource(R.string.chat_empty_pick_title),
                    body = stringResource(R.string.chat_empty_pick_body),
                    actionLabel = stringResource(R.string.chat_empty_pick_action),
                    onAction = { showModels = true },
                    modifier = Modifier.align(Alignment.Center),
                )
                vm.items.isEmpty() && !vm.waiting -> EmptyChat(vm.workspace, onPick = { vm.input = it })
                else -> MessageList(vm)
            }
        }

        if (vm.providerCount > 0) {
            Composer(
                vm,
                onAttach = { showAttach = true },
                onSend = { if (vm.needsModels) showModels = true else vm.send() },
            )
        }
    }

    if (showAttach) {
        ModalBottomSheet(
            onDismissRequest = { showAttach = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = Pa.c.bg,
            scrimColor = Pa.c.scrim,
        ) {
            AttachSheet(
                onPhoto = { showAttach = false; pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onVideo = { showAttach = false; pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                onFile = { showAttach = false; pickFile.launch(arrayOf("*/*")) },
                onCamera = { showAttach = false; takePhoto.launch(null) },
            )
        }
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
                onOpenProviders = { showModels = false; onAddProvider() },
            )
        }
    }
}

/* ---------- Message list ---------- */

private sealed interface Block {
    data class One(val item: ChatItem) : Block
    data class Steps(val steps: List<ChatItem.Step>) : Block
}

/** Consecutive tool steps collapse into one card. */
private fun group(items: List<ChatItem>): List<Block> {
    val out = ArrayList<Block>()
    var run = ArrayList<ChatItem.Step>()
    fun flush() { if (run.isNotEmpty()) { out += Block.Steps(run); run = ArrayList() } }
    for (i in items) {
        if (i is ChatItem.Step) run.add(i) else { flush(); out += Block.One(i) }
    }
    flush()
    return out
}

@Composable
private fun MessageList(vm: ChatViewModel) {
    val blocks by remember(vm) { derivedStateOf { group(vm.items) } }
    val listState = rememberLazyListState()
    val approval = vm.pendingApproval
    val extra = if (vm.waiting || approval != null) 1 else 0
    LaunchedEffect(blocks.size, vm.items.size, vm.waiting, approval) {
        val n = blocks.size + extra
        if (n > 0) listState.animateScrollToItem(n - 1)
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val lastAgent = vm.items.lastOrNull { it is ChatItem.Agent }
        itemsIndexed(blocks) { _, b ->
            when (b) {
                is Block.One -> ItemView(
                    b.item, busy = vm.waiting, canRetry = b.item === lastAgent,
                    onRetry = vm::retry, onEdit = { (b.item as? ChatItem.User)?.let(vm::edit) },
                )
                is Block.Steps -> StepsCard(b.steps)
            }
        }
        if (vm.waiting) item { Thinking() }
        else if (approval != null) item {
            ApprovalCard(approval, onDeny = { vm.resolveApproval(false) }, onAllow = { vm.resolveApproval(true) })
        }
    }
}

@Composable
private fun EmptyChat(workspace: String, onPick: (String) -> Unit) {
    val ideas = listOf(
        stringResource(R.string.chat_idea_1),
        stringResource(R.string.chat_idea_2),
        stringResource(R.string.chat_idea_3),
    )
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
        Text(
            stringResource(R.string.chat_empty_ready_title), color = Pa.c.ink, fontSize = 26.sp, lineHeight = 31.sp,
            fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp,
        )
        Text(
            stringResource(R.string.chat_empty_ready_body, workspace.trimEnd('/').substringAfterLast('/').ifBlank { workspace }),
            color = Pa.c.mute, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp),
        )
        ideas.forEach { idea ->
            Box(
                Modifier.padding(bottom = 8.dp).fillMaxWidth().heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp)).background(Pa.c.panel)
                    .border(1.dp, Pa.c.line, RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { onPick(idea) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) { Text(idea, color = Pa.c.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

@Composable
private fun ItemView(item: ChatItem, busy: Boolean, canRetry: Boolean, onRetry: () -> Unit, onEdit: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    when (item) {
        is ChatItem.User -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Column(
                Modifier.widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)).background(Pa.c.tint)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item.files.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Description, null, tint = Pa.c.mute, modifier = Modifier.size(16.dp))
                        Text(f.name, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (item.text.isNotBlank()) Text(item.text, color = Pa.c.ink, fontSize = 15.sp, lineHeight = 22.sp)
            }
            Row {
                IconBtn(Icons.Outlined.ContentCopy, stringResource(R.string.chat_action_copy), { clipboard.setText(AnnotatedString(item.text)) }, tint = Pa.c.mute)
                if (!busy) IconBtn(Icons.Outlined.Edit, stringResource(R.string.chat_action_edit), onEdit, tint = Pa.c.mute)
            }
        }
        is ChatItem.Agent -> Column(Modifier.fillMaxWidth()) {
            Text(item.text, color = Pa.c.ink, fontSize = 15.sp, lineHeight = 23.sp, modifier = Modifier.fillMaxWidth())
            Row {
                IconBtn(Icons.Outlined.ContentCopy, stringResource(R.string.chat_action_copy), { clipboard.setText(AnnotatedString(item.text)) }, tint = Pa.c.mute)
                if (canRetry && !busy) IconBtn(Icons.Outlined.Refresh, stringResource(R.string.chat_action_retry), onRetry, tint = Pa.c.mute)
            }
        }
        is ChatItem.Diff -> DiffCard(item)
        is ChatItem.Step -> StepsCard(listOf(item))
        is ChatItem.Approval -> ApprovalCard(item, {}, {})
    }
}

@Composable
private fun CardBox(modifier: Modifier = Modifier, borderWidth: Int = 1, borderColor: Color = Pa.c.line, content: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Pa.c.panel)
            .border(borderWidth.dp, borderColor, RoundedCornerShape(14.dp)),
    ) { content() }
}

@Composable
private fun StepsCard(steps: List<ChatItem.Step>) {
    CardBox {
        Column(Modifier.padding(horizontal = 12.dp)) {
            steps.forEachIndexed { i, s ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        if (s.ok) Icons.Outlined.Check else Icons.Outlined.WarningAmber, null,
                        tint = if (s.ok) Pa.c.acc else Pa.c.warn, modifier = Modifier.size(16.dp),
                    )
                    Text(s.text, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (i < steps.lastIndex) Hairline()
            }
        }
    }
}

@Composable
private fun DiffCard(d: ChatItem.Diff) {
    CardBox {
        Column {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Description, null, tint = Pa.c.mute, modifier = Modifier.size(18.dp))
                Text(d.file, color = Pa.c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("+${d.added}", color = Pa.c.addInk, fontFamily = MonoFamily, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                Text("\u2212${d.removed}", color = Pa.c.delInk, fontFamily = MonoFamily, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                d.lines.forEach { l ->
                    val (bg, fg, mark) = when (l.kind) {
                        DiffLine.Kind.Add -> Triple(Pa.c.addBg, Pa.c.addInk, "+")
                        DiffLine.Kind.Del -> Triple(Pa.c.delBg, Pa.c.delInk, "\u2212")
                        DiffLine.Kind.Context -> Triple(Color.Transparent, Pa.c.mute, " ")
                    }
                    Row(Modifier.background(bg).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(mark, color = fg, fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 20.sp)
                        Text(l.text, color = fg, fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 20.sp, softWrap = false)
                    }
                }
            }
            Hairline(Modifier.padding(top = 8.dp))
            Row(Modifier.heightIn(min = 40.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Check, null, tint = Pa.c.acc, modifier = Modifier.size(15.dp))
                Text(stringResource(R.string.chat_diff_applied), color = Pa.c.acc, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ApprovalCard(a: ChatItem.Approval, onDeny: () -> Unit, onAllow: () -> Unit) {
    CardBox(borderWidth = 2, borderColor = Pa.c.ink) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.WarningAmber, null, tint = Pa.c.warn, modifier = Modifier.size(16.dp))
                Text(a.title, color = Pa.c.warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                a.command, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Pa.c.tint).padding(horizontal = 12.dp, vertical = 8.dp),
            )
            if (a.production) Text(stringResource(R.string.chat_approval_production), color = Pa.c.dan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TonalButton(stringResource(R.string.chat_approval_deny), onDeny, Modifier.weight(1f))
                FilledButton(
                    stringResource(if (a.session) R.string.chat_approval_allow_session else R.string.chat_approval_allow_once),
                    onAllow, Modifier.weight(2f),
                )
            }
        }
    }
}

@Composable
private fun Thinking() {
    val t = rememberInfiniteTransition(label = "thinking")
    val desc = stringResource(R.string.chat_thinking)
    Row(
        Modifier.semantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 0 until 3) {
                val a by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(600, delayMillis = i * 150), RepeatMode.Reverse), label = "dot$i")
                Box(Modifier.size(7.dp).alpha(a).clip(CircleShape).background(Pa.c.acc))
            }
        }
        Text(desc, color = Pa.c.mute, fontSize = 13.sp)
    }
}

/* ---------- Composer ---------- */

@Composable
private fun Composer(vm: ChatViewModel, onAttach: () -> Unit, onSend: () -> Unit) {
    val canSend = vm.input.isNotBlank() || vm.attachments.isNotEmpty()
    val active = vm.waiting || canSend
    Column(Modifier.fillMaxWidth().background(Pa.c.bg)) {
        if (vm.attachments.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                vm.attachments.forEach { a ->
                    Row(
                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(Pa.c.tint).padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(a.name, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp))
                        IconBtn(Icons.Outlined.Close, stringResource(R.string.chat_remove_attachment, a.name), { vm.removeAttachment(a) }, tint = Pa.c.mute)
                    }
                }
            }
        }
        vm.uploadError?.let {
            Text(it, color = Pa.c.dan, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp, top = 4.dp)
                .clip(RoundedCornerShape(28.dp)).background(Pa.c.panel)
                .border(1.dp, Pa.c.line, RoundedCornerShape(28.dp))
                .padding(5.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Pa.c.tint)
                    .clickable(role = Role.Button, onClick = onAttach),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.AttachFile, stringResource(R.string.chat_attach), tint = Pa.c.ink, modifier = Modifier.size(22.dp))
            }
            Box(Modifier.weight(1f).heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) {
                BasicTextField(
                    value = vm.input, onValueChange = { vm.input = it },
                    textStyle = TextStyle(color = Pa.c.ink, fontSize = 15.sp, lineHeight = 21.sp, fontFamily = SansFamily),
                    cursorBrush = SolidColor(Pa.c.acc),
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 11.dp),
                )
                if (vm.input.isEmpty()) {
                    Text(stringResource(R.string.chat_placeholder), color = Pa.c.mute, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(if (active) Pa.c.btn else Pa.c.line)
                    .clickable(enabled = active, role = Role.Button) { if (vm.waiting) vm.stop() else onSend() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (vm.waiting) Icons.Filled.Stop else Icons.AutoMirrored.Filled.Send,
                    stringResource(if (vm.waiting) R.string.chat_stop else R.string.chat_send),
                    tint = if (active) Pa.c.btnInk else Pa.c.mute, modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
