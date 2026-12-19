package app.pocketagent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.R
import app.pocketagent.graph
import app.pocketagent.ui.components.EmptyState
import app.pocketagent.ui.components.FilledButton
import app.pocketagent.ui.components.Hairline
import app.pocketagent.ui.components.IconBtn
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.TextAction
import app.pocketagent.ui.components.TonalButton
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa

@Composable
fun FilesScreen(onAskAgent: () -> Unit, vm: FilesVm = viewModel()) {
    val g = LocalContext.current.graph
    LaunchedEffect(Unit) { if (!vm.loaded) vm.reload() }

    val ask = {
        vm.askAbout()?.let { g.handoff = it; onAskAgent() }
        Unit
    }

    if (vm.viewer !is Viewer.None) {
        BackHandler { if (vm.editing) vm.cancelEdit() else vm.close() }
        FileViewer(vm, onAsk = ask)
        return
    }

    Column(Modifier.fillMaxSize()) {
        PaTopBar(
            title = stringResource(R.string.tab_files),
            subtitle = vm.root,
            actions = {
                IconBtn(Icons.Outlined.Refresh, stringResource(R.string.files_refresh), { vm.reload() })
            },
        )
        vm.branch?.let { b ->
            val changed = vm.gitStatus.size
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp)).background(Pa.c.tint).padding(start = 14.dp, end = 4.dp)
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.AccountTree, null, tint = Pa.c.acc, modifier = Modifier.size(18.dp))
                Text(b, color = Pa.c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
                Text(
                    if (changed == 0) stringResource(R.string.files_clean) else stringResource(R.string.files_changed, changed),
                    color = Pa.c.mute, fontSize = 14.sp, modifier = Modifier.padding(start = 10.dp).weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (changed > 0) {
                    val prompt = stringResource(R.string.files_commit_prompt)
                    TextAction(stringResource(R.string.files_commit), { g.handoff = prompt; onAskAgent() })
                }
            }
        }

        val rows = vm.rows()
        when {
            vm.treeError != null -> EmptyState(
                title = stringResource(R.string.files_err_title),
                body = vm.treeError.orEmpty() + "\n" + stringResource(R.string.files_err_hint),
                actionLabel = stringResource(R.string.common_retry),
                onAction = { vm.reload() },
            )
            !vm.loaded || (vm.treeLoading && rows.isEmpty()) -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = Pa.c.acc, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            }
            rows.isEmpty() -> EmptyState(
                title = stringResource(R.string.files_empty_title),
                body = stringResource(R.string.files_empty_body),
            )
            else -> LazyColumn(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp)).background(Pa.c.panel)
                    .border(1.dp, Pa.c.line, RoundedCornerShape(16.dp)),
            ) {
                items(rows, key = { it.path }) { e ->
                    val rel = vm.rel(e.path)
                    val badge = vm.gitStatus[rel]
                    Column {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 50.dp)
                                .clickable(role = Role.Button) { if (e.dir) vm.toggle(e) else vm.open(e) }
                                .padding(start = (12 + e.depth * 18).dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (e.dir) {
                                Icon(
                                    if (vm.isExpanded(e.path)) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight,
                                    null, tint = Pa.c.mute, modifier = Modifier.size(16.dp),
                                )
                                Icon(Icons.Outlined.Folder, null, tint = Pa.c.acc, modifier = Modifier.padding(start = 10.dp).size(20.dp))
                            } else {
                                Box(Modifier.width(16.dp))
                                Icon(Icons.AutoMirrored.Outlined.InsertDriveFile, null, tint = Pa.c.mute, modifier = Modifier.padding(start = 10.dp).size(20.dp))
                            }
                            Text(
                                e.name, color = Pa.c.ink, fontSize = 15.sp,
                                fontWeight = if (e.dir) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 10.dp).weight(1f),
                            )
                            if (badge != null) {
                                Text(
                                    badge, color = if (badge == "D") Pa.c.delInk else Pa.c.addInk,
                                    fontFamily = MonoFamily, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .background(if (badge == "D") Pa.c.delBg else Pa.c.addBg)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Hairline(Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FileViewer(vm: FilesVm, onAsk: () -> Unit) {
    val v = vm.viewer
    val path = when (v) {
        is Viewer.Text -> v.path
        is Viewer.Message -> v.path
        else -> vm.root
    }
    Column(Modifier.fillMaxSize()) {
        PaTopBar(
            title = path.substringAfterLast('/'),
            subtitle = vm.rel(path),
            onBack = { if (vm.editing) vm.cancelEdit() else vm.close() },
            actions = {
                if (v is Viewer.Text && !vm.editing) {
                    if (!v.clipped) IconBtn(Icons.Outlined.Edit, stringResource(R.string.files_edit), { vm.startEdit() })
                    TextAction(stringResource(R.string.files_ask_agent), onAsk)
                } else if (vm.editing) {
                    TextAction(stringResource(R.string.common_cancel), { vm.cancelEdit() }, color = Pa.c.mute)
                    TextAction(
                        if (vm.saving) stringResource(R.string.files_saving) else stringResource(R.string.common_save),
                        { vm.save() },
                    )
                }
            },
        )
        vm.saveError?.let {
            Text(it, color = Pa.c.dan, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }
        when {
            v is Viewer.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = Pa.c.acc, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            }
            v is Viewer.Message -> EmptyState(title = stringResource(R.string.files_cannot_show), body = v.text)
            v is Viewer.Text && vm.editing -> {
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(16.dp)).background(Pa.c.panel)
                        .border(1.dp, Pa.c.line, RoundedCornerShape(16.dp)),
                ) {
                    BasicTextField(
                        value = vm.draft, onValueChange = { vm.draft = it },
                        textStyle = androidx.compose.ui.text.TextStyle(color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 13.sp, lineHeight = 19.sp),
                        cursorBrush = SolidColor(Pa.c.acc),
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                    )
                }
            }
            v is Viewer.Text -> {
                if (vm.selStart > 0) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.files_lines_selected, vm.selStart, vm.selEnd),
                            color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.weight(1f),
                        )
                        FilledButton(stringResource(R.string.files_ask_selection), onAsk)
                    }
                }
                val hScroll = rememberScrollState()
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(16.dp)).background(Pa.c.panel)
                        .border(1.dp, Pa.c.line, RoundedCornerShape(16.dp)),
                ) {
                    itemsIndexed(v.lines) { i, line ->
                        val n = i + 1
                        val sel = vm.selStart in 1..n && n <= vm.selEnd
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 26.dp)
                                .background(if (sel) Pa.c.tint else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable(role = Role.Button) { vm.tapLine(n) }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                n.toString().padStart(4), color = Pa.c.mute, fontFamily = MonoFamily, fontSize = 12.sp,
                                modifier = Modifier.padding(end = 10.dp),
                            )
                            Text(
                                line.ifEmpty { " " }, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 13.sp,
                                softWrap = false, modifier = Modifier.horizontalScroll(hScroll),
                            )
                        }
                    }
                    if (v.clipped) item {
                        Text(
                            stringResource(R.string.files_clipped), color = Pa.c.mute, fontSize = 13.sp,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        }
    }
}
