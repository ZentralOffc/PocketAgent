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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import app.pocketagent.backend.TERMUX_PERMISSION
import app.pocketagent.backend.TERMUX_PKG

@Composable
fun HealthScreen(onDone: () -> Unit, onSkipToSsh: () -> Unit, vm: HealthVm = viewModel()) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    // Re-check every time the user comes back from Termux or the permission dialog.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.recheck() }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.recheck() }

    val steps = listOf(
        HealthStep.Installed to "Termux terpasang",
        HealthStep.Permission to "Izin RUN_COMMAND",
        HealthStep.ExternalApps to "Izinkan aplikasi eksternal",
        HealthStep.Workspace to "Folder proyek",
    )
    val current = vm.state.current
    val command = "mkdir -p ~/.termux && echo \"allow-external-apps=true\" >> ~/.termux/termux.properties"
    fun openTermux() { ctx.packageManager.getLaunchIntentForPackage(TERMUX_PKG)?.let { ctx.startActivity(it) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        LogoMark(48.dp)
        Text("Siapkan Termux", color = Pa.c.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
        Text("Agent menjalankan perintah lewat Termux di perangkat ini.", color = Pa.c.mute, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
        Hairline(color = Pa.c.ink)
        steps.forEachIndexed { i, (step, title) ->
            val done = step in vm.state.passed
            val isCurrent = step == current
            Column(Modifier.padding(vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text("${i + 1}", color = if (done || isCurrent) Pa.c.ink else Pa.c.mute, fontFamily = MonoFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = if (done || isCurrent) Pa.c.ink else Pa.c.mute, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            when {
                                done -> "Selesai"
                                isCurrent && vm.checking -> "Memeriksa…"
                                isCurrent -> when (step) {
                                    HealthStep.Installed -> "Pasang Termux dari F-Droid. Versi Play Store tidak didukung."
                                    HealthStep.Permission -> "PocketAgent perlu izin untuk menjalankan perintah di Termux."
                                    HealthStep.ExternalApps -> "Jalankan perintah ini di Termux, lalu kembali ke sini."
                                    HealthStep.Workspace -> "Buat folder ${vm.workspace}."
                                }
                                else -> "Menunggu"
                            },
                            color = if (done) Pa.c.acc else Pa.c.mute, fontSize = 13.sp,
                        )
                    }
                }
                if (isCurrent && !vm.checking) when (step) {
                    HealthStep.Installed -> Row(Modifier.padding(top = 12.dp)) {
                        OutlineButton("Buka F-Droid", {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux/")))
                        })
                    }
                    HealthStep.Permission -> Box(Modifier.padding(top = 12.dp)) {
                        PrimaryButton("Beri izin", { askPermission.launch(TERMUX_PERMISSION) })
                    }
                    HealthStep.ExternalApps -> Pocket(Modifier.padding(top = 12.dp).fillMaxWidth(), focal = true) {
                        Text(command, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 18.sp)
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlineButton("Salin perintah", { clipboard.setText(AnnotatedString(command)) }, Modifier.weight(1f))
                            PrimaryButton("Buka Termux", { openTermux() }, Modifier.weight(1f))
                        }
                        Text("Lalu di Termux jalankan: termux-reload-settings. Jika masih gagal, tutup Termux sepenuhnya (exit) dan buka lagi.", color = Pa.c.mute, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp))
                        vm.state.error?.let { Text("Hasil pemeriksaan: $it", color = Pa.c.dan, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp)) }
                        OutlineButton("Periksa lagi", { vm.recheck() }, Modifier.padding(top = 10.dp).fillMaxWidth())
                    }
                    HealthStep.Workspace -> Box(Modifier.padding(top = 12.dp)) {
                        Column {
                            PrimaryButton("Buat folder", { vm.createWorkspace() })
                            vm.actionError?.let { Text(it, color = Pa.c.dan, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp)) }
                            Text("Atau buat sendiri di Termux: mkdir -p ${vm.workspace}", color = Pa.c.mute, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
            Hairline()
        }
        PrimaryButton("Masuk ke workspace", onDone, Modifier.padding(top = 24.dp).fillMaxWidth(), enabled = vm.state.ready)
        LinkText("Lewati, pakai server SSH saja", onSkipToSsh, Modifier.padding(top = 8.dp))
    }
}
