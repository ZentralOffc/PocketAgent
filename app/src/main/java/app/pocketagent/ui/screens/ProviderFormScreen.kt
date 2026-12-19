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
fun ProviderFormScreen(editId: String?, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val vm: ProviderFormVm = viewModel(key = "pf-${editId ?: "new"}") { ProviderFormVm(app, editId) }
    var show by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackBar(if (vm.isBuiltIn) vm.name else if (vm.isEdit) "Ubah provider" else "Provider kustom", onBack)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            if (!vm.isBuiltIn) {
                Column {
                    Text("Format API", color = Pa.c.mute, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    TabsRow(listOf("OpenAI", "Gemini", "Anthropic"), vm.format.ordinal, { vm.format = ApiFormat.entries[it] })
                    if (vm.format != ApiFormat.OpenAI) {
                        Text("Format ini belum didukung. Gunakan endpoint OpenAI-compatible.", color = Pa.c.warn, fontSize = 13.sp)
                    }
                }
                UnderlineField("Nama", vm.name, { vm.name = it }, placeholder = "Ollama PC")
                UnderlineField("Base URL", vm.baseUrl, { vm.baseUrl = it }, placeholder = "http://192.168.1.10:11434/v1", mono = true)
            }
            UnderlineField(
                "Kunci API", vm.key, { vm.key = it }, secret = !show,
                placeholder = if (vm.hasStoredKey) "Tersimpan. Isi untuk mengganti" else "Opsional untuk server lokal",
            ) { LinkText(if (show) "Sembunyikan" else "Tampilkan", { show = !show }) }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Model", color = Pa.c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    LinkText(if (vm.busy) "Menghubungi…" else "Ambil dari server", { if (!vm.busy) vm.fetchModels() })
                }
                val msg = vm.status
                if (msg != null) Text(msg, color = if (vm.statusIsError) Pa.c.dan else Pa.c.acc, fontSize = 13.sp)
                else if (vm.available.isEmpty()) Text("Isi Base URL dan kunci, lalu ambil daftar model.", color = Pa.c.mute, fontSize = 13.sp)
                vm.available.forEach { m ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = m in vm.picked,
                            onCheckedChange = { if (it) vm.picked.add(m) else vm.picked.remove(m) },
                            colors = CheckboxDefaults.colors(checkedColor = Pa.c.ink, checkmarkColor = Pa.c.bg, uncheckedColor = Pa.c.mute),
                        )
                        Text(m, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 14.sp)
                    }
                    Hairline()
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (vm.isEdit && !vm.isBuiltIn) OutlineButton("Hapus", { vm.delete(); onBack() }, Modifier.weight(1f), color = Pa.c.dan)
                PrimaryButton("Simpan", { if (vm.save()) onBack() }, Modifier.weight(1f), enabled = vm.canSave)
            }
        }
    }
}
