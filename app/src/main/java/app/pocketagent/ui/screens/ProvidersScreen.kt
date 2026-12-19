package app.pocketagent.ui.screens

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.llm.ApiFormat
import app.pocketagent.ui.components.*
import app.pocketagent.ui.theme.*

@Composable
fun ProvidersScreen(onBack: () -> Unit, onAdd: () -> Unit, onEdit: (String) -> Unit, vm: ProvidersVm = viewModel()) {
    LaunchedEffect(Unit) { vm.refresh() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackBar("Provider", onBack)
        SectionHeader("Bawaan")
        vm.rows.filter { !it.cfg.custom }.forEach { ProviderRowView(it, onEdit, vm) }
        SectionHeader("Kustom")
        val custom = vm.rows.filter { it.cfg.custom }
        if (custom.isEmpty()) {
            Text("Belum ada. Tambahkan server Ollama, LM Studio, atau endpoint OpenAI-compatible lain.", color = Pa.c.mute, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
        }
        custom.forEach { ProviderRowView(it, onEdit, vm) }
        Box(Modifier.padding(20.dp)) { PrimaryButton("Tambah provider kustom", onAdd, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun ProviderRowView(r: ProviderRow, onEdit: (String) -> Unit, vm: ProvidersVm) {
    val n = r.cfg.models.size
    val status = (if (r.hasKey) "Kunci tersimpan" else "Belum ada kunci") + if (n > 0) ", $n model" else ""
    ListRow(r.cfg.name, supporting = status, supportingColor = if (r.hasKey) Pa.c.acc else Pa.c.mute, onClick = { onEdit(r.cfg.id) }) {
        PaSwitch(r.cfg.enabled, { vm.toggle(r.cfg.id, it) }, "Aktifkan ${r.cfg.name}")
    }
}
