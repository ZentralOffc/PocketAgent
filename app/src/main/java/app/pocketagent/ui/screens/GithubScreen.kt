package app.pocketagent.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.R
import app.pocketagent.github.GithubAuth
import app.pocketagent.ui.components.FilledButton
import app.pocketagent.ui.components.GroupCard
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.TonalButton
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa

@Composable
fun GithubScreen(onBack: () -> Unit, vm: GithubVm = viewModel()) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(Unit) { vm.refresh() }
    Column(Modifier.fillMaxSize()) {
        PaTopBar(stringResource(R.string.github_title), onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val login = vm.login
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (login != null) {
                    Text(stringResource(R.string.github_signed_in, login), color = Pa.c.acc, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.github_signed_in_hint), color = Pa.c.mute, fontSize = 14.sp, lineHeight = 21.sp)
                } else {
                    Text(stringResource(R.string.github_signed_out), color = Pa.c.ink, fontSize = 15.sp, lineHeight = 22.sp)
                }
            }
            vm.code?.let { c ->
                GroupCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.github_code_label), color = Pa.c.mute, fontSize = 13.sp)
                        Text(
                            c, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 28.sp, fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TonalButton(stringResource(R.string.github_copy_code), { clipboard.setText(AnnotatedString(c)) }, Modifier.weight(1f))
                            FilledButton(
                                stringResource(R.string.github_open),
                                { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GithubAuth.VERIFY_URL))) },
                                Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            vm.message?.let { Text(it, color = Pa.c.mute, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp)) }
            if (login == null) {
                FilledButton(
                    if (vm.busy) stringResource(R.string.github_waiting) else stringResource(R.string.github_sign_in),
                    { if (!vm.busy) vm.start { } },
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    enabled = !vm.busy,
                )
            }
            Text(
                stringResource(R.string.github_trailer), color = Pa.c.mute, fontSize = 13.sp, lineHeight = 19.sp,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}
