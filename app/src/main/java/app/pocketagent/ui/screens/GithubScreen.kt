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

import android.content.Intent
import android.net.Uri
import app.pocketagent.github.GithubAuth

@Composable
fun GithubScreen(onBack: () -> Unit, vm: GithubVm = viewModel()) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(Unit) { vm.refresh() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackBar("Akun GitHub", onBack)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val login = vm.login
            if (login != null) {
                Text("Masuk sebagai $login", color = Pa.c.acc, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("git push memakai token dari gh. Token disimpan oleh gh di Termux, bukan oleh PocketAgent.", color = Pa.c.mute, fontSize = 14.sp, lineHeight = 21.sp)
            } else {
                Text("Belum masuk. Masuk lewat GitHub CLI dengan kode sekali pakai.", color = Pa.c.ink, fontSize = 15.sp, lineHeight = 22.sp)
            }
            vm.code?.let { c ->
                Pocket(Modifier.fillMaxWidth(), focal = true) {
                    Text("Kode verifikasi", color = Pa.c.mute, fontSize = 13.sp)
                    Text(c, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineButton("Salin kode", { clipboard.setText(AnnotatedString(c)) }, Modifier.weight(1f))
                        PrimaryButton("Buka GitHub", { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GithubAuth.VERIFY_URL))) }, Modifier.weight(1f))
                    }
                }
            }
            vm.message?.let { Text(it, color = Pa.c.mute, fontSize = 14.sp) }
            if (login == null) {
                PrimaryButton(if (vm.busy) "Menunggu persetujuan…" else "Masuk dengan GitHub", {
                    if (!vm.busy) vm.start { }
                }, Modifier.fillMaxWidth(), enabled = !vm.busy)
            }
            Text("Trailer Co-authored-by ditambahkan ke setiap commit agent dan tidak bisa dimatikan.", color = Pa.c.mute, fontSize = 13.sp)
        }
    }
}
