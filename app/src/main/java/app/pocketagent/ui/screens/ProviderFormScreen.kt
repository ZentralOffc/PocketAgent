package app.pocketagent.ui.screens

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.R
import app.pocketagent.llm.ApiFormat
import app.pocketagent.ui.components.FilledButton
import app.pocketagent.ui.components.GroupCard
import app.pocketagent.ui.components.GroupRow
import app.pocketagent.ui.components.PaField
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.ProviderLogo
import app.pocketagent.ui.components.Segmented
import app.pocketagent.ui.components.TextAction
import app.pocketagent.ui.components.TonalButton
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa

private val Formats = listOf(ApiFormat.OpenAI, ApiFormat.Gemini, ApiFormat.Anthropic)

/**
 * New built-in provider (presetId), new custom provider (presetId = "custom"), or edit (editId).
 * [onSaved] fires after a successful save or removal.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProviderFormScreen(presetId: String?, editId: String?, onBack: () -> Unit, onSaved: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val vm: ProviderFormVm = viewModel(key = "pf-${editId ?: presetId ?: "new"}") { ProviderFormVm(app, presetId, editId) }
    var confirmRemove by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        PaTopBar(
            title = if (vm.isEdit) stringResource(R.string.provider_form_edit)
            else if (vm.isBuiltIn) vm.name else stringResource(R.string.provider_form_new),
            subtitle = if (vm.isEdit && vm.isBuiltIn) null else null,
            onBack = onBack,
            actions = {
                if (vm.isBuiltIn) ProviderLogo(presetId ?: editId ?: "", vm.name, 32.dp, Modifier.padding(end = 12.dp))
            },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (vm.isBuiltIn) {
                GroupCard(Modifier.padding(horizontal = 0.dp)) {
                    GroupRow(
                        stringResource(R.string.provider_field_url), supporting = vm.baseUrl,
                        supportingMono = true, showDivider = false,
                    )
                }
            } else {
                PaField(
                    stringResource(R.string.provider_field_name), vm.name, { vm.name = it },
                    placeholder = stringResource(R.string.provider_field_name_ph),
                )
                PaField(
                    stringResource(R.string.provider_field_url), vm.baseUrl, { vm.baseUrl = it },
                    placeholder = stringResource(R.string.provider_field_url_ph), mono = true,
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                )
                Column {
                    Text(
                        stringResource(R.string.provider_field_format), color = Pa.c.mute, fontSize = 13.sp,
                        fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp),
                    )
                    Segmented(
                        listOf(
                            stringResource(R.string.provider_format_openai),
                            stringResource(R.string.provider_format_gemini),
                            stringResource(R.string.provider_format_anthropic),
                        ),
                        selected = Formats.indexOf(vm.format).coerceAtLeast(0),
                        onSelect = { vm.format = Formats[it] },
                    )
                }
            }

            Column {
                PaField(
                    stringResource(R.string.provider_field_key), vm.key, { vm.key = it },
                    placeholder = stringResource(R.string.provider_field_key_ph), secret = true, mono = true,
                )
                Text(
                    stringResource(if (vm.hasStoredKey) R.string.provider_key_stored else R.string.provider_key_private),
                    color = Pa.c.mute, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }

            // ---- models ----
            Text(stringResource(R.string.provider_models), color = Pa.c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (vm.picked.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    vm.picked.toList().forEach { m ->
                        val desc = stringResource(R.string.provider_models_remove, m)
                        Row(
                            Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(Pa.c.tint)
                                .clickable(role = Role.Button, onClickLabel = desc) { vm.picked.remove(m) }
                                .padding(start = 14.dp, end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(m, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 13.sp)
                            Spacer(Modifier.size(6.dp))
                            Icon(Icons.Outlined.Close, contentDescription = desc, tint = Pa.c.mute, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            TonalButton(
                if (vm.busy) stringResource(R.string.provider_models_fetching) else stringResource(R.string.provider_models_fetch),
                onClick = { vm.fetchModels() }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth(),
            )
            if (vm.available.isNotEmpty()) {
                Text(stringResource(R.string.provider_models_available), color = Pa.c.mute, fontSize = 13.sp)
                // The manual field below doubles as a filter so long lists stay usable.
                val shown = vm.available.filter { it !in vm.picked && it.contains(vm.manual.trim(), ignoreCase = true) }.take(30)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shown.forEach { m ->
                        Box(
                            Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(Pa.c.panel)
                                .border1()
                                .clickable(role = Role.Button) { vm.toggleAvailable(m) }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) { Text(m, color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 13.sp) }
                    }
                }
            }
            PaField(
                stringResource(R.string.provider_models_manual), vm.manual, { vm.manual = it },
                placeholder = stringResource(R.string.provider_models_manual_ph), mono = true,
                onDone = { vm.addManual() },
                trailing = { TextAction(stringResource(R.string.provider_models_add), { vm.addManual() }) },
            )

            vm.status?.let {
                Text(it, color = if (vm.statusIsError) Pa.c.dan else Pa.c.acc, fontSize = 14.sp, lineHeight = 20.sp)
            }

            FilledButton(stringResource(R.string.provider_save), { if (vm.save()) onSaved() }, Modifier.fillMaxWidth())
            if (vm.isEdit) {
                FilledButton(stringResource(R.string.provider_remove), { confirmRemove = true }, Modifier.fillMaxWidth(), danger = true)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            containerColor = Pa.c.panel,
            title = { Text(stringResource(R.string.provider_remove_title), color = Pa.c.ink) },
            text = { Text(stringResource(R.string.provider_remove_body), color = Pa.c.mute) },
            confirmButton = {
                TextAction(stringResource(R.string.provider_remove), { confirmRemove = false; vm.remove(); onSaved() }, color = Pa.c.dan)
            },
            dismissButton = { TextAction(stringResource(R.string.common_cancel), { confirmRemove = false }, color = Pa.c.ink) },
        )
    }
}

private fun Modifier.border1(): Modifier = this.then(
    Modifier.then(Modifier) // placeholder replaced below
)
