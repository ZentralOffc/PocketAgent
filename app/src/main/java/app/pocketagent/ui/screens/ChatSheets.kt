package app.pocketagent.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketagent.ui.components.Hairline
import app.pocketagent.ui.components.LinkText
import app.pocketagent.ui.components.OutlineButton
import app.pocketagent.ui.components.PrimaryButton
import app.pocketagent.ui.components.TabsRow
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa

/* ---------- Files drawer ---------- */

@Composable
fun FilesDrawer(onAsk: (String) -> Unit, vm: FilesVm = androidx.lifecycle.viewmodel.compose.viewModel()) {
    androidx.compose.runtime.LaunchedEffect(Unit) { if (!vm.loaded) vm.reload() }
    val name = vm.root.trimEnd('/').substringAfterLast('/').ifBlank { "proyek" }
    Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, color = Pa.c.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(vm.root, color = Pa.c.mute, fontSize = 12.sp, fontFamily = MonoFamily)
            }
            LinkText("Muat ulang", { vm.reload() })
        }
        Hairline(Modifier.padding(top = 8.dp))

        // Tree
        Column(Modifier.weight(0.45f).verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
            val err = vm.treeError
            val rows = vm.rows()
            when {
                err != null -> Text("Tidak bisa membaca folder. $err", color = Pa.c.dan, fontSize = 13.sp, modifier = Modifier.padding(20.dp))
                !vm.loaded && vm.treeLoading -> Text("Memuat…", color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(20.dp))
                rows.isEmpty() -> Text("Folder kosong. Minta agent membuat berkas pertama.", color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(20.dp))
                else -> rows.forEach { n ->
                    val opened = (vm.viewer as? Viewer.Text)?.path == n.path
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            .background(if (opened) Pa.c.tint else Color.Transparent)
                            .clickable(role = Role.Button) { if (n.dir) vm.toggle(n) else vm.open(n) }
                            .padding(start = (20 + n.depth * 16).dp, end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Icon(
                            when {
                                n.dir && vm.isExpanded(n.path) -> androidx.compose.material.icons.Icons.Outlined.FolderOpen
                                n.dir -> androidx.compose.material.icons.Icons.Outlined.Folder
                                else -> androidx.compose.material.icons.Icons.Outlined.Description
                            },
                            contentDescription = null, tint = if (n.dir) Pa.c.acc else Pa.c.mute,
                            modifier = Modifier.padding(end = 10.dp).size(18.dp),
                        )
                        Text(
                            n.name,
                            fontSize = 14.sp, fontFamily = MonoFamily,
                            color = if (n.dir) Pa.c.mute else Pa.c.ink,
                            fontWeight = if (opened) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
        Hairline()

        // Viewer
        Column(Modifier.weight(0.55f).fillMaxWidth()) {
            when (val v = vm.viewer) {
                Viewer.None -> Text("Pilih berkas untuk melihat isinya.", color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(20.dp))
                Viewer.Loading -> Text("Membuka…", color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(20.dp))
                is Viewer.Message -> Text(v.text, color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(20.dp))
                is Viewer.Text -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                    v.lines.forEachIndexed { i, line ->
                        val n = i + 1
                        val sel = vm.selStart != 0 && n in vm.selStart..vm.selEnd
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (sel) Pa.c.tint else Color.Transparent)
                                .clickable { vm.tapLine(n) }
                                .padding(horizontal = 20.dp, vertical = 1.dp),
                        ) {
                            Text("$n", color = Pa.c.mute, fontFamily = MonoFamily, fontSize = 12.sp, modifier = Modifier.width(36.dp))
                            Text(line, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 12.sp)
                        }
                    }
                    if (v.clipped) Text("Hanya 2000 baris pertama ditampilkan.", color = Pa.c.mute, fontSize = 12.sp, modifier = Modifier.padding(20.dp))
                }
            }
        }
        Hairline()
        Box(Modifier.padding(20.dp)) {
            val can = vm.selStart != 0
            if (can) OutlineButton("Tanya AI tentang blok ini", { vm.askAboutSelection()?.let(onAsk) }, Modifier.fillMaxWidth())
            else Text("Ketuk baris untuk memilih blok. Ketuk baris lain di bawahnya untuk memperluas.", color = Pa.c.mute, fontSize = 12.sp)
        }
    }
}

/* ---------- Terminal sheet ---------- */

@Composable
fun TerminalSheet() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        Text("Terminal", color = Pa.c.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Sesi aktif di Termux", color = Pa.c.acc, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 2.dp))
        // Real terminal surface, the one place a dark console is correct.
        Column(
            Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 280.dp)
                .clip(RoundedCornerShape(12.dp)).background(Color(0xFF0B0F0E)).padding(14.dp),
        ) {
            listOf("$ npm run dev", "> api-app@1.0.0 dev", "> node server.js", "listening on :3000").forEach {
                Text(it, color = Color(0xFFE9EEEA), fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton("Stop (Ctrl+C)", { /* TODO: send SIGINT via backend */ }, Modifier.weight(1f), color = Pa.c.dan)
            PrimaryButton("Buka Termux", { /* TODO: launch com.termux */ }, Modifier.weight(1f))
        }
    }
}

/* ---------- Model picker sheet ---------- */

data class PickRow(val ref: app.pocketagent.agent.ModelRef, val providerName: String) {
    val key get() = "${ref.providerId}/${ref.model}"
}

@Composable
fun ModelPickerSheet(
    rows: List<PickRow>,
    planner: app.pocketagent.agent.ModelRef,
    executor: app.pocketagent.agent.ModelRef,
    favorites: Set<String>,
    onToggleFav: (String) -> Unit,
    onPick: (role: Int, ref: app.pocketagent.agent.ModelRef) -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    val selected = if (tab == 0) planner else executor
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text("Pilih model", color = Pa.c.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))
        TabsRow(listOf("Planner", "Executor"), tab, { tab = it }, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        Text(
            if (tab == 0) "Merancang dan memperbaiki kegagalan." else "Mengerjakan langkah rutin.",
            color = Pa.c.mute, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        Hairline()
        if (rows.isEmpty()) {
            Text("Belum ada model. Aktifkan provider dan ambil daftar modelnya di Pengaturan, Provider.", color = Pa.c.mute, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
        }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            val groups = buildList {
                add("Favorit" to rows.filter { it.key in favorites })
                rows.map { it.providerName }.distinct().forEach { g -> add(g to rows.filter { it.providerName == g }) }
            }
            groups.forEach { (g, list) ->
                if (list.isEmpty()) return@forEach
                Text(g, color = Pa.c.mute, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp))
                list.forEach { m ->
                    Column {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { onPick(tab, m.ref) }.padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(m.ref.model, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            if (m.ref == selected) Text("Dipakai", color = Pa.c.acc, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            val fav = m.key in favorites
                            LinkText(if (fav) "Hapus favorit" else "Favorit", { onToggleFav(m.key) }, color = Pa.c.mute)
                        }
                        Hairline(Modifier.padding(horizontal = 20.dp))
                    }
                }
            }
        }
    }
}
