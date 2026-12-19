package app.pocketagent.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.R
import app.pocketagent.backend.HealthStep
import app.pocketagent.backend.TERMUX_PERMISSION
import app.pocketagent.data.SshHost
import app.pocketagent.ui.components.FilledButton
import app.pocketagent.ui.components.GroupCard
import app.pocketagent.ui.components.GroupRow
import app.pocketagent.ui.components.IconBtn
import app.pocketagent.ui.components.PaField
import app.pocketagent.ui.components.PaSwitch
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.Segmented
import app.pocketagent.ui.components.SectionLabel
import app.pocketagent.ui.components.StatusDot
import app.pocketagent.ui.components.TextAction
import app.pocketagent.ui.components.TonalButton
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa

private const val ALLOW_EXTERNAL_CMD = "mkdir -p ~/.termux && echo 'allow-external-apps=true' >> ~/.termux/termux.properties"

@Composable
fun EnvironmentScreen(onBack: () -> Unit, health: HealthVm = viewModel(), ssh: SshVm = viewModel()) {
    var tab by remember { mutableIntStateOf(if (ssh.activeId == null) 0 else 1) }
    LaunchedEffect(Unit) { health.recheck() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { health.recheck() }

    Column(Modifier.fillMaxSize()) {
        PaTopBar(stringResource(R.string.env_title), onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Segmented(
                listOf(stringResource(R.string.env_tab_termux), stringResource(R.string.env_tab_ssh)), tab,
                { tab = it; if (it == 0) ssh.use(null) },
                Modifier.padding(horizontal = 16.dp),
            )
            if (tab == 0) TermuxSection(health) else SshSection(ssh)
            WorkspaceSection(health)
        }
    }
}

@Composable
private fun TermuxSection(vm: HealthVm) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val grant = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.recheck() }
    val st = vm.state
    SectionLabel(stringResource(R.string.env_health_title))
    GroupCard {
        val steps = listOf(
            HealthStep.Installed to R.string.env_step_installed,
            HealthStep.Permission to R.string.env_step_permission,
            HealthStep.ExternalApps to R.string.env_step_external,
            HealthStep.Workspace to R.string.env_step_workspace,
        )
        steps.forEachIndexed { i, (step, label) ->
            val done = step in st.passed
            val current = st.current == step
            GroupRow(
                title = stringResource(label),
                supporting = when {
                    done -> stringResource(R.string.env_done)
                    current && vm.checking -> stringResource(R.string.env_checking)
                    current -> stringResource(R.string.env_not_ready)
                    else -> stringResource(R.string.env_waiting)
                },
                leading = { StatusDot(if (done) Pa.c.acc else if (current) Pa.c.warn else Pa.c.line) },
                showDivider = i < steps.lastIndex,
            )
        }
    }
    if (st.ready) {
        Text(stringResource(R.string.env_ready), color = Pa.c.acc, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
        return
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (st.current) {
            HealthStep.Installed -> {
                Text(stringResource(R.string.env_hint_installed), color = Pa.c.ink, fontSize = 14.sp, lineHeight = 21.sp)
                FilledButton(stringResource(R.string.env_open_fdroid), {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux/")))
                }, Modifier.fillMaxWidth())
            }
            HealthStep.Permission -> {
                Text(stringResource(R.string.env_hint_permission), color = Pa.c.ink, fontSize = 14.sp, lineHeight = 21.sp)
                FilledButton(stringResource(R.string.env_grant), { grant.launch(TERMUX_PERMISSION) }, Modifier.fillMaxWidth())
            }
            HealthStep.ExternalApps -> {
                Text(stringResource(R.string.env_hint_external), color = Pa.c.ink, fontSize = 14.sp, lineHeight = 21.sp)
                Text(ALLOW_EXTERNAL_CMD, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 18.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TonalButton(stringResource(R.string.env_copy_cmd), { clipboard.setText(AnnotatedString(ALLOW_EXTERNAL_CMD)) }, Modifier.weight(1f))
                    TonalButton(stringResource(R.string.env_open_termux), {
                        ctx.packageManager.getLaunchIntentForPackage("com.termux")?.let(ctx::startActivity)
                    }, Modifier.weight(1f))
                }
                Text(stringResource(R.string.env_after_cmd), color = Pa.c.mute, fontSize = 13.sp, lineHeight = 19.sp)
                st.error?.let { Text(stringResource(R.string.env_check_result, it), color = Pa.c.dan, fontSize = 13.sp, lineHeight = 19.sp) }
            }
            HealthStep.Workspace -> {
                Text(stringResource(R.string.env_hint_workspace, vm.workspace), color = Pa.c.ink, fontSize = 14.sp, lineHeight = 21.sp)
                FilledButton(stringResource(R.string.env_create_folder), vm::createWorkspace, Modifier.fillMaxWidth())
                Text(stringResource(R.string.env_manual_folder, vm.workspace), color = Pa.c.mute, fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 18.sp)
            }
            null -> {}
        }
        vm.actionError?.let { Text(it, color = Pa.c.dan, fontSize = 13.sp, lineHeight = 19.sp) }
        TonalButton(stringResource(R.string.env_recheck), vm::recheck, Modifier.fillMaxWidth(), enabled = !vm.checking)
    }
}

@Composable
private fun WorkspaceSection(vm: HealthVm) {
    SectionLabel(stringResource(R.string.env_workspace_title))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PaField(stringResource(R.string.env_workspace_label), vm.workspaceDraft, { vm.workspaceDraft = it }, mono = true, onDone = vm::saveWorkspace)
        TonalButton(
            stringResource(R.string.env_workspace_save), vm::saveWorkspace, Modifier.fillMaxWidth(),
            enabled = vm.workspaceDraft.isNotBlank() && vm.workspaceDraft.trim().trimEnd('/') != vm.workspace,
        )
    }
}

@Composable
private fun SshSection(vm: SshVm) {
    var deleting by remember { mutableStateOf<SshHost?>(null) }
    if (vm.showForm) { SshForm(vm); return }
    SectionLabel(stringResource(R.string.env_ssh_title))
    if (vm.hosts.isEmpty()) {
        Text(stringResource(R.string.env_ssh_empty_title), color = Pa.c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp))
        Text(stringResource(R.string.env_ssh_empty_body), color = Pa.c.mute, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp))
    } else {
        GroupCard {
            vm.hosts.forEachIndexed { i, h ->
                val inUse = vm.activeId == h.id
                GroupRow(
                    title = h.name,
                    supporting = buildString {
                        append("${h.user}@${h.host}:${h.port}")
                        if (inUse) append("  ").append(stringResource(R.string.env_ssh_in_use))
                        if (h.production) append("  ").append(stringResource(R.string.env_ssh_production))
                    },
                    supportingMono = true,
                    onClick = { vm.use(h.id) },
                    leading = { StatusDot(if (inUse) Pa.c.acc else Pa.c.line) },
                    trailing = {
                        IconBtn(Icons.Outlined.Edit, stringResource(R.string.env_ssh_edit), { vm.edit(h) })
                        IconBtn(Icons.Outlined.Delete, stringResource(R.string.env_ssh_delete), { deleting = h }, tint = Pa.c.dan)
                    },
                    showDivider = i < vm.hosts.lastIndex,
                )
            }
        }
    }
    FilledButton(stringResource(R.string.env_ssh_add), vm::newHost, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp))
    deleting?.let { h ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.env_ssh_delete_title, h.name)) },
            text = { Text(stringResource(R.string.env_ssh_delete_body)) },
            confirmButton = { TextButton({ vm.remove(h.id); deleting = null }) { Text(stringResource(R.string.common_delete), color = Pa.c.dan) } },
            dismissButton = { TextButton({ deleting = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun SshForm(vm: SshVm) {
    val ctx = LocalContext.current
    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            ctx.contentResolver.openInputStream(it)?.use { s -> vm.importKey(s.readBytes().toString(Charsets.UTF_8)) }
        }
    }
    SectionLabel(stringResource(if (vm.editing) R.string.env_ssh_form_edit else R.string.env_ssh_form_new))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PaField(stringResource(R.string.env_ssh_name), vm.name, { vm.name = it }, placeholder = stringResource(R.string.env_ssh_name_hint))
        PaField(stringResource(R.string.env_ssh_host), vm.host, { vm.host = it }, placeholder = stringResource(R.string.env_ssh_host_hint), mono = true, keyboardType = KeyboardType.Uri)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PaField(stringResource(R.string.env_ssh_port), vm.port, { vm.port = it.filter(Char::isDigit).take(5) }, Modifier.weight(1f), mono = true, keyboardType = KeyboardType.Number)
            PaField(stringResource(R.string.env_ssh_user), vm.user, { vm.user = it }, Modifier.weight(2f), placeholder = stringResource(R.string.env_ssh_user_hint), mono = true)
        }
        Segmented(
            listOf(stringResource(R.string.env_ssh_auth_key), stringResource(R.string.env_ssh_auth_password)),
            if (vm.usesKey) 0 else 1, { vm.usesKey = it == 0 },
        )
        if (vm.usesKey) {
            TonalButton(
                stringResource(if (vm.keyImported) R.string.env_ssh_replace_key else R.string.env_ssh_import_key),
                { keyPicker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(),
            )
        }
        PaField(
            stringResource(if (vm.usesKey) R.string.env_ssh_passphrase else R.string.env_ssh_password),
            vm.secret, { vm.secret = it }, secret = true,
            placeholder = if (vm.editing) stringResource(R.string.env_ssh_secret_saved) else "",
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.env_ssh_production_title), color = Pa.c.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.env_ssh_production_body), color = Pa.c.mute, fontSize = 13.sp, lineHeight = 18.sp)
            }
            PaSwitch(vm.production, { vm.production = it }, stringResource(R.string.env_ssh_production_title))
        }
        Text(stringResource(R.string.env_ssh_tofu), color = Pa.c.mute, fontSize = 13.sp, lineHeight = 19.sp)
        vm.status?.let { Text(it, color = if (vm.statusIsError) Pa.c.dan else Pa.c.acc, fontSize = 14.sp, lineHeight = 20.sp) }
        TonalButton(
            stringResource(if (vm.busy) R.string.env_ssh_testing else R.string.env_ssh_test), vm::test,
            Modifier.fillMaxWidth(), enabled = vm.canSave && !vm.busy,
        )
        FilledButton(stringResource(R.string.env_ssh_save), vm::save, Modifier.fillMaxWidth(), enabled = vm.canSave && !vm.busy)
        TextAction(stringResource(R.string.common_cancel), vm::cancel, Modifier.align(Alignment.CenterHorizontally), color = Pa.c.mute)
    }
}
