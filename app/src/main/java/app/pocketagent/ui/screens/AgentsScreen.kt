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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentsScreen(onBack: () -> Unit, vm: AgentsVm = viewModel()) {
    val ctx = LocalContext.current
    val g = remember { ctx.graph }
    var picking by remember { mutableStateOf(false) }
    var favs by remember { mutableStateOf(g.store.favorites) }
    LaunchedEffect(Unit) { vm.loadSkills() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackBar("Agen dan skill", onBack)
        RoleBlock("Planner", "Merancang dan memperbaiki kegagalan", vm.planner.model, vm.planner.providerId) { picking = true }
        RoleBlock("Executor", "Mengerjakan langkah rutin", vm.executor.model, vm.executor.providerId) { picking = true }
        SectionHeader("Skill")
        when (val s = vm.skills) {
            null -> Text("Memuat…", color = Pa.c.mute, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
            else -> if (s.isEmpty()) {
                Text("Belum ada skill. Simpan berkas SKILL.md di .pocketagent/skills/ pada proyek, atau di ~/.pocketagent/skills/ untuk semua proyek.", color = Pa.c.mute, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(20.dp))
            } else s.forEach { ListRow(it.trigger, supporting = it.description.ifBlank { it.path }) }
        }
    }
    if (picking) {
        ModalBottomSheet(
            onDismissRequest = { picking = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Pa.c.bg, scrimColor = Pa.c.scrim,
        ) {
            ModelPickerSheet(
                rows = g.store.allProviders(g.vault::has).filter { it.enabled }.flatMap { p -> p.models.map { PickRow(app.pocketagent.agent.ModelRef(p.id, it), p.name) } },
                planner = vm.planner, executor = vm.executor, favorites = favs,
                onToggleFav = { k -> favs = if (k in favs) favs - k else favs + k; g.store.favorites = favs },
                onPick = { role, ref -> vm.set(role, ref); picking = false },
            )
        }
    }
}

@Composable
private fun RoleBlock(role: String, hint: String, model: String, provider: String, onChange: () -> Unit) {
    SectionHeader(role)
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(model, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text("$provider. $hint", color = Pa.c.mute, fontSize = 13.sp)
        OutlineButton("Ganti model", onChange, Modifier.padding(top = 8.dp))
    }
}
