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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

@Composable
fun SshScreen(onBack: () -> Unit, vm: SshVm = viewModel()) {
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { vm.importKey(String(it.readBytes())) }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackBar("Eksekusi", onBack)
        SectionHeader("Tempat agent bekerja")
        ListRow("Termux di perangkat ini", supporting = if (vm.activeId == null) "Dipakai" else "Ketuk untuk memakai",
            supportingColor = if (vm.activeId == null) Pa.c.acc else Pa.c.mute, onClick = { vm.use(null) })
        vm.hosts.forEach { h ->
            val active = vm.activeId == h.id
            ListRow(h.name, supporting = "${h.user}@${h.host}:${h.port}" + (if (h.production) ", produksi" else "") + (if (active) ", dipakai" else ""),
                supportingColor = if (active) Pa.c.acc else Pa.c.mute, onClick = { vm.use(h.id) }) {
                LinkText("Hapus", { vm.remove(h.id) }, color = Pa.c.dan)
            }
        }
        SectionHeader("Host baru")
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            UnderlineField("Nama (opsional)", vm.name, { vm.name = it }, placeholder = "vps-produksi")
            UnderlineField("Host", vm.host, { vm.host = it }, placeholder = "203.0.113.10", mono = true)
            UnderlineField("Port", vm.port, { vm.port = it }, mono = true)
            UnderlineField("Username", vm.user, { vm.user = it }, placeholder = "deploy")
            TabsRow(listOf("Private key", "Password"), if (vm.usesKey) 0 else 1, { vm.usesKey = it == 0 })
            if (vm.usesKey) {
                LinkText(if (vm.keyImported) "Kunci terimpor. Ganti" else "Impor private key", { picker.launch(arrayOf("*/*")) })
            }
            UnderlineField(if (vm.usesKey) "Passphrase (opsional)" else "Password", vm.secret, { vm.secret = it }, secret = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Server produksi", color = Pa.c.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text("Beri peringatan ekstra pada izin ketat", color = Pa.c.mute, fontSize = 13.sp)
                }
                PaSwitch(vm.production, { vm.production = it }, "Server produksi")
            }
            vm.status?.let { Text(it, color = if (vm.statusIsError) Pa.c.dan else Pa.c.acc, fontSize = 13.sp) }
            Text("Kunci host dipercaya saat koneksi pertama dan ditolak bila berubah.", color = Pa.c.mute, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlineButton(if (vm.busy) "Menguji…" else "Tes koneksi", { if (!vm.busy && vm.canSave) vm.test() }, Modifier.weight(1f))
                PrimaryButton("Simpan host", { vm.save() }, Modifier.weight(1f), enabled = vm.canSave)
            }
        }
    }
}
