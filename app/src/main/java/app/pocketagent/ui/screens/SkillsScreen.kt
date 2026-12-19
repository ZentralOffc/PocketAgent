package app.pocketagent.ui.screens

import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.R
import app.pocketagent.agent.Skill
import app.pocketagent.agent.SkillLoader
import app.pocketagent.data.SkillErr
import app.pocketagent.data.SkillInstallException
import app.pocketagent.data.SkillInstaller
import app.pocketagent.graph
import app.pocketagent.ui.components.EmptyState
import app.pocketagent.ui.components.FilledButton
import app.pocketagent.ui.components.GroupCard
import app.pocketagent.ui.components.GroupRow
import app.pocketagent.ui.components.IconBtn
import app.pocketagent.ui.components.PaField
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.SectionLabel
import app.pocketagent.ui.components.TonalButton
import app.pocketagent.ui.theme.Pa
import kotlinx.coroutines.launch

class SkillsVm(app: Application) : AndroidViewModel(app) {
    private val g = app.graph
    val skills = mutableStateListOf<Skill>()
    var url by mutableStateOf("")
    var busy by mutableStateOf(false)
    var loading by mutableStateOf(true)
    var message by mutableStateOf<String?>(null)
    var isError by mutableStateOf(false)

    private fun str(id: Int, vararg a: Any) = getApplication<Application>().getString(id, *a)

    fun refresh() {
        viewModelScope.launch {
            loading = true
            val list = runCatching { SkillLoader(g.backend(), g.store.workspace).index() }.getOrDefault(emptyList())
            skills.clear(); skills.addAll(list.sortedBy { it.name })
            loading = false
        }
    }

    private fun report(e: Throwable) {
        isError = true
        message = if (e is SkillInstallException) {
            val d = e.detail.orEmpty()
            when (e.code) {
                SkillErr.NotHttps -> str(R.string.skills_err_NotHttps)
                SkillErr.BadUrl -> str(R.string.skills_err_BadUrl)
                SkillErr.Network -> str(R.string.skills_err_Network, d)
                SkillErr.TooBig -> str(R.string.skills_err_TooBig)
                SkillErr.NotZipOrSkill -> str(R.string.skills_err_NotZipOrSkill)
                SkillErr.NoSkillMd -> str(R.string.skills_err_NoSkillMd)
                SkillErr.NoName -> str(R.string.skills_err_NoName)
                SkillErr.NoDescription -> str(R.string.skills_err_NoDescription)
                SkillErr.UnsafePath -> str(R.string.skills_err_UnsafePath, d)
                SkillErr.TooManyFiles -> str(R.string.skills_err_TooManyFiles)
                SkillErr.WriteFailed -> str(R.string.skills_err_WriteFailed, d)
            }
        } else str(R.string.skills_err_unknown, e.message.orEmpty())
    }

    private fun install(block: suspend () -> String) {
        if (busy) return
        busy = true; message = null
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { isError = false; message = str(R.string.skills_ok, it); url = ""; refresh() }
                .onFailure { report(it) }
            busy = false
        }
    }

    fun addFromLink() { val u = url.trim(); if (u.isNotEmpty()) install { SkillInstaller.fromUrl(u, g.backend()) } }

    fun addFromUri(uri: Uri) = install {
        val ctx = getApplication<Application>()
        val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            ctx.contentResolver.openInputStream(uri)?.use { SkillInstaller.readCapped(it) }
                ?: throw SkillInstallException(SkillErr.NotZipOrSkill)
        }
        SkillInstaller.fromBytes(bytes, g.backend())
    }

    fun delete(s: Skill) {
        viewModelScope.launch {
            val ok = SkillLoader(g.backend(), g.store.workspace).delete(s)
            if (!ok) { isError = true; message = str(R.string.skills_delete_failed) }
            refresh()
        }
    }
}

@Composable
fun SkillsScreen(onBack: () -> Unit, vm: SkillsVm = viewModel()) {
    LaunchedEffect(Unit) { vm.refresh() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::addFromUri) }
    var confirm by remember { mutableStateOf<Skill?>(null) }

    Column(Modifier.fillMaxSize()) {
        PaTopBar(stringResource(R.string.skills_title), onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.skills_intro), color = Pa.c.mute, fontSize = 14.sp, lineHeight = 21.sp,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            SectionLabel(stringResource(R.string.skills_add_header))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PaField(
                    stringResource(R.string.skills_url_label), vm.url, { vm.url = it },
                    placeholder = stringResource(R.string.skills_url_hint), mono = true, onDone = vm::addFromLink,
                )
                FilledButton(
                    if (vm.busy) stringResource(R.string.skills_installing) else stringResource(R.string.skills_add_link),
                    vm::addFromLink, Modifier.fillMaxWidth(), enabled = !vm.busy && vm.url.isNotBlank(),
                )
                Text(stringResource(R.string.skills_or), color = Pa.c.mute, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                TonalButton(
                    stringResource(R.string.skills_pick_zip),
                    { picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "text/markdown", "text/plain", "application/octet-stream")) },
                    Modifier.fillMaxWidth(), enabled = !vm.busy, leading = Icons.Outlined.UploadFile,
                )
                vm.message?.let {
                    Text(it, color = if (vm.isError) Pa.c.dan else Pa.c.acc, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
            SectionLabel(stringResource(R.string.skills_installed))
            when {
                vm.loading -> Text(stringResource(R.string.skills_loading), color = Pa.c.mute, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
                vm.skills.isEmpty() -> EmptyState(stringResource(R.string.skills_empty_title), stringResource(R.string.skills_empty_body))
                else -> GroupCard {
                    vm.skills.forEachIndexed { i, s ->
                        GroupRow(
                            title = s.name,
                            supporting = s.description.ifBlank { stringResource(R.string.skills_no_description) },
                            showDivider = i < vm.skills.lastIndex,
                            trailing = { IconBtn(Icons.Outlined.Close, stringResource(R.string.common_delete), { confirm = s }, tint = Pa.c.mute) },
                        )
                    }
                }
            }
        }
    }
    confirm?.let { s ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.skills_delete_title, s.name)) },
            text = { Text(stringResource(R.string.skills_delete_body)) },
            confirmButton = { TextButton({ vm.delete(s); confirm = null }) { Text(stringResource(R.string.common_delete), color = Pa.c.dan) } },
            dismissButton = { TextButton({ confirm = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}
