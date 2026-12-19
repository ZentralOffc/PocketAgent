package app.pocketagent.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketagent.R
import app.pocketagent.data.ChatMeta
import app.pocketagent.graph
import app.pocketagent.ui.components.EmptyState
import app.pocketagent.ui.components.GroupCard
import app.pocketagent.ui.components.GroupRow
import app.pocketagent.ui.components.IconBtn
import app.pocketagent.ui.components.PaField
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.TextAction
import app.pocketagent.ui.theme.Pa
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun ChatsListScreen(onBack: () -> Unit, onOpened: () -> Unit) {
    val g = LocalContext.current.graph
    val scope = rememberCoroutineScope()
    var chats by remember { mutableStateOf<List<ChatMeta>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<ChatMeta?>(null) }
    var deleting by remember { mutableStateOf<ChatMeta?>(null) }

    fun reload() = scope.launch {
        chats = withContext(Dispatchers.IO) { g.chats.list() }
        loaded = true
    }
    LaunchedEffect(Unit) { reload() }

    Column(Modifier.fillMaxSize()) {
        PaTopBar(
            title = stringResource(R.string.chat_list_title), onBack = onBack,
            actions = {
                IconBtn(Icons.Outlined.Add, stringResource(R.string.chat_new_chat), { g.activeChatId = null; onOpened() })
            },
        )
        when {
            !loaded -> Box(Modifier.fillMaxSize())
            chats.isEmpty() -> EmptyState(
                title = stringResource(R.string.chat_list_empty_title),
                body = stringResource(R.string.chat_list_empty_body),
                actionLabel = stringResource(R.string.chat_new_chat),
                onAction = { g.activeChatId = null; onOpened() },
            )
            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp)) {
                GroupCard {
                    chats.forEachIndexed { i, c ->
                        var menu by remember { mutableStateOf(false) }
                        GroupRow(
                            title = c.title,
                            supporting = c.preview.ifBlank { null },
                            showDivider = i < chats.lastIndex,
                            onClick = { g.activeChatId = c.id; onOpened() },
                            trailing = {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(relativeTime(c.updatedAt), color = Pa.c.mute, fontSize = 12.sp)
                                    if (c.id == g.activeChatId) {
                                        Text(stringResource(R.string.chat_list_opened), color = Pa.c.acc, fontSize = 12.sp, lineHeight = 16.sp)
                                    }
                                }
                                Box {
                                    IconBtn(Icons.Outlined.MoreVert, stringResource(R.string.chat_list_more), { menu = true }, tint = Pa.c.mute)
                                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Pa.c.panel) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.chat_list_rename), color = Pa.c.ink) },
                                            onClick = { menu = false; renaming = c },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.chat_list_delete), color = Pa.c.dan) },
                                            onClick = { menu = false; deleting = c },
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    renaming?.let { c ->
        var text by remember(c.id) { mutableStateOf(c.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            containerColor = Pa.c.panel,
            title = { Text(stringResource(R.string.chat_list_rename), color = Pa.c.ink) },
            text = { PaField(stringResource(R.string.chat_list_rename_label), text, { text = it }) },
            confirmButton = {
                TextAction(stringResource(R.string.common_save), {
                    val id = c.id; val t = text
                    renaming = null
                    scope.launch {
                        withContext(Dispatchers.IO) { g.chats.rename(id, t) }
                        reload()
                    }
                })
            },
            dismissButton = { TextAction(stringResource(R.string.common_cancel), { renaming = null }, color = Pa.c.mute) },
        )
    }
    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = Pa.c.panel,
            title = { Text(stringResource(R.string.chat_list_delete_title), color = Pa.c.ink) },
            text = { Text(stringResource(R.string.chat_list_delete_body, c.title), color = Pa.c.mute) },
            confirmButton = {
                TextAction(stringResource(R.string.common_delete), {
                    val id = c.id
                    deleting = null
                    if (g.activeChatId == id) g.activeChatId = null
                    scope.launch {
                        withContext(Dispatchers.IO) { g.chats.delete(id) }
                        reload()
                    }
                }, color = Pa.c.dan)
            },
            dismissButton = { TextAction(stringResource(R.string.common_cancel), { deleting = null }, color = Pa.c.mute) },
        )
    }
}

@Composable
private fun relativeTime(ts: Long): String {
    val minutes = ((System.currentTimeMillis() - ts) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> stringResource(R.string.chat_time_now)
        minutes < 60 -> stringResource(R.string.chat_time_min, minutes.toInt())
        minutes < 1440 -> stringResource(R.string.chat_time_hour, (minutes / 60).toInt())
        minutes < 2880 -> stringResource(R.string.chat_time_yesterday)
        else -> DateFormat.getDateInstance(DateFormat.SHORT, LocalConfiguration.current.locales[0]).format(Date(ts))
    }
}
