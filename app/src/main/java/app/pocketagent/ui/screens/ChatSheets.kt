package app.pocketagent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketagent.R
import app.pocketagent.agent.ModelRef
import app.pocketagent.ui.components.GroupCard
import app.pocketagent.ui.components.GroupRow
import app.pocketagent.ui.components.Hairline
import app.pocketagent.ui.components.IconBtn
import app.pocketagent.ui.components.Segmented
import app.pocketagent.ui.components.TonalButton
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa

/* ---------- Attach sheet ---------- */

@Composable
fun AttachSheet(onPhoto: () -> Unit, onVideo: () -> Unit, onFile: () -> Unit, onCamera: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text(
            stringResource(R.string.chat_attach_title), color = Pa.c.ink, fontSize = 22.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        )
        GroupCard {
            AttachRow(Icons.Outlined.Image, R.string.chat_attach_photo, R.string.chat_attach_photo_sub, onPhoto)
            AttachRow(Icons.Outlined.Videocam, R.string.chat_attach_video, R.string.chat_attach_video_sub, onVideo)
            AttachRow(Icons.Outlined.Description, R.string.chat_attach_file, R.string.chat_attach_file_sub, onFile)
            AttachRow(Icons.Outlined.PhotoCamera, R.string.chat_attach_camera, R.string.chat_attach_camera_sub, onCamera, last = true)
        }
    }
}

@Composable
private fun AttachRow(icon: ImageVector, title: Int, sub: Int, onClick: () -> Unit, last: Boolean = false) {
    GroupRow(
        title = stringResource(title), supporting = stringResource(sub), onClick = onClick, showDivider = !last,
        leading = {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Pa.c.tint),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = Pa.c.ink, modifier = Modifier.size(22.dp)) }
        },
        trailing = {},
    )
}

/* ---------- Model picker sheet ---------- */

data class PickRow(val ref: ModelRef, val providerName: String) {
    val key get() = "${ref.providerId}/${ref.model}"
}

@Composable
fun ModelPickerSheet(
    rows: List<PickRow>,
    planner: ModelRef?,
    executor: ModelRef?,
    favorites: Set<String>,
    onToggleFav: (String) -> Unit,
    onPick: (role: Int, ref: ModelRef) -> Unit,
    onOpenProviders: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val selected = if (tab == 0) planner else executor
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text(
            stringResource(R.string.chat_pick_title), color = Pa.c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Segmented(
            listOf(stringResource(R.string.chat_pick_planner), stringResource(R.string.chat_pick_executor)),
            tab, { tab = it }, Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        Text(
            stringResource(if (tab == 0) R.string.chat_pick_planner_hint else R.string.chat_pick_executor_hint),
            color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            selected?.model ?: stringResource(R.string.chat_pick_none),
            color = if (selected == null) Pa.c.mute else Pa.c.ink, fontFamily = MonoFamily, fontSize = 13.sp,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
        )
        if (rows.isEmpty()) {
            Text(
                stringResource(R.string.chat_pick_empty), color = Pa.c.mute, fontSize = 14.sp, lineHeight = 21.sp,
                modifier = Modifier.padding(20.dp),
            )
            TonalButton(stringResource(R.string.chat_pick_add_provider), onOpenProviders, Modifier.padding(horizontal = 16.dp))
            return@Column
        }
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
            val groups = buildList {
                add(stringResource(R.string.chat_pick_favorites) to rows.filter { it.key in favorites })
                rows.map { it.providerName }.distinct().forEach { name -> add(name to rows.filter { it.providerName == name }) }
            }
            groups.forEach { (name, list) ->
                if (list.isEmpty()) return@forEach
                Text(
                    name, color = Pa.c.mute, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 6.dp),
                )
                GroupCard {
                    list.forEachIndexed { i, m ->
                        val fav = m.key in favorites
                        Column {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                    .clickable(role = Role.Button) { onPick(tab, m.ref) }
                                    .padding(start = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    m.ref.model, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f),
                                )
                                if (m.ref == selected) {
                                    Text(
                                        stringResource(R.string.chat_pick_in_use), color = Pa.c.acc, fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                IconBtn(
                                    if (fav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                    stringResource(if (fav) R.string.chat_pick_fav_remove else R.string.chat_pick_fav_add),
                                    { onToggleFav(m.key) },
                                    tint = if (fav) Pa.c.warn else Pa.c.mute,
                                )
                            }
                            if (i < list.lastIndex) Hairline(Modifier.padding(start = 16.dp))
                        }
                    }
                }
            }
        }
    }
}
