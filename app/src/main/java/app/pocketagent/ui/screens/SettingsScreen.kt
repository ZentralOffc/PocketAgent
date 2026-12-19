package app.pocketagent.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.backend.HealthStep
import app.pocketagent.ui.components.*
import app.pocketagent.ui.theme.*

import app.pocketagent.graph

@Composable
fun SettingsScreen(onBack: () -> Unit, onProviders: () -> Unit, onAgents: () -> Unit, onSsh: () -> Unit, onHealth: () -> Unit, onGithub: () -> Unit) {
    val g = LocalContext.current.graph
    var workspace by remember { mutableStateOf(g.store.workspace) }
    val host = g.activeHost()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackBar("Pengaturan", onBack)
        SectionHeader("Tampilan")
        Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            val modes = listOf("light" to "Terang", "dark" to "Gelap", "system" to "Ikuti sistem")
            TabsRow(modes.map { it.second }, modes.indexOfFirst { it.first == g.themeMode }.coerceAtLeast(0), { g.setTheme(modes[it].first) })
        }
        SectionHeader("Model dan agen")
        ListRow("Provider", supporting = "Kunci API dan server kustom", onClick = onProviders)
        ListRow("Agen dan skill", supporting = "Planner, Executor, SKILL.md", onClick = onAgents)
        SectionHeader("Eksekusi")
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            UnderlineField("Folder proyek", workspace, { workspace = it; g.store.workspace = it.trim() }, mono = true)
        }
        ListRow("Tempat eksekusi", supporting = host?.name ?: "Termux di perangkat ini", onClick = onSsh)
        ListRow("Cek Termux", supporting = "Periksa ulang izin dan setelan", onClick = onHealth)
        ListRow("Tingkat izin", supporting = "Segera hadir") // TODO: editor for the 3-tier rules
        SectionHeader("Git")
        // Co-authored-by is mandatory: no switch by design.
        ListRow("Co-authored-by", supporting = "Setiap commit agent menyertakan trailer ini") {
            Text("Selalu aktif", color = Pa.c.acc, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        ListRow("Akun GitHub", supporting = g.store.githubLogin ?: "Belum masuk", onClick = onGithub)
    }
}
