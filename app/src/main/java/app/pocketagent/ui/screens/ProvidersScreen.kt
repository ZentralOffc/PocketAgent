package app.pocketagent.ui.screens

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketagent.R
import app.pocketagent.agent.ModelRef
import app.pocketagent.ui.components.EmptyState
import app.pocketagent.ui.components.FilledButton
import app.pocketagent.ui.components.GroupCard
import app.pocketagent.ui.components.GroupRow
import app.pocketagent.ui.components.PaSwitch
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.ProviderLogo
import app.pocketagent.ui.components.SectionLabel
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvidersScreen(onBack: () -> Unit, onAdd: () -> Unit, onEdit: (String) -> Unit, vm: ProvidersVm = viewModel()) {
    // Coming back from the form: reload.
    LaunchedEffect(Unit) { vm.refresh() }
    var sheetRole by remember { mutableStateOf<Int?>(null) }
    val roleNone = stringResource(R.string.provider_role_none)
    val rolePick = stringResource(R.string.provider_role_pick)

    Column(Modifier.fillMaxSize()) {
        PaTopBar(stringResource(R.string.provider_list_title), onBack = onBack)
        if (vm.rows.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.provider_empty_title),
                body = stringResource(R.string.provider_empty_body),
                actionLabel = stringResource(R.string.provider_add),
                onAction = onAdd,
            )
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                GroupCard(Modifier.padding(top = 4.dp)) {
                    vm.rows.forEachIndexed { i, row ->
                        val p = row.cfg
                        val sub = buildString {
                            append(
                                if (p.models.isEmpty()) stringResource(R.string.provider_no_models)
                                else pluralStringResource(R.plurals.provider_models_count, p.models.size, p.models.size),
                            )
                            if (!row.hasKey) append("  ").append(stringResource(R.string.provider_no_key))
                        }
                        GroupRow(
                            p.name, supporting = sub,
                            leading = { ProviderLogo(p.id, p.name, 36.dp) },
                            onClick = { onEdit(p.id) },
                            trailing = {
                                PaSwitch(p.enabled, { vm.toggle(p.id, it) }, stringResource(R.string.provider_enabled_desc, p.name))
                            },
                            showDivider = i != vm.rows.lastIndex,
                        )
                    }
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    FilledButton(stringResource(R.string.provider_add), onAdd, Modifier.fillMaxWidth())
                }

                SectionLabel(stringResource(R.string.provider_roles_title))
                val none = vm.pickable().isEmpty()
                GroupCard {
                    GroupRow(
                        stringResource(R.string.provider_role_planner),
                        supporting = stringResource(R.string.provider_role_planner_hint),
                        onClick = { sheetRole = 0 }, enabled = !none,
                        trailing = { RoleValue(vm.planner, if (none) roleNone else rolePick) },
                    )
                    GroupRow(
                        stringResource(R.string.provider_role_executor),
                        supporting = stringResource(R.string.provider_role_executor_hint),
                        onClick = { sheetRole = 1 }, enabled = !none,
                        trailing = { RoleValue(vm.executor, if (none) roleNone else rolePick) },
                        showDivider = false,
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    sheetRole?.let { role ->
        ModalBottomSheet(onDismissRequest = { sheetRole = null }, containerColor = Pa.c.panel) {
            val roleName = stringResource(if (role == 0) R.string.provider_role_planner else R.string.provider_role_executor)
            Text(
                stringResource(R.string.provider_role_sheet_title, roleName), color = Pa.c.ink, fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            val options = vm.pickable()
            if (options.isEmpty()) {
                Text(stringResource(R.string.provider_role_sheet_empty), color = Pa.c.mute, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                options.forEach { (p, m) ->
                    GroupRow(
                        m, supporting = p.name, supportingMono = false,
                        leading = { ProviderLogo(p.id, p.name, 32.dp) },
                        trailing = {},
                        onClick = { vm.pick(role, ModelRef(p.id, m)); sheetRole = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.RoleValue(ref: ModelRef?, fallback: String) {
    Text(
        ref?.model ?: fallback, color = if (ref != null) Pa.c.ink else Pa.c.mute,
        fontFamily = if (ref != null) MonoFamily else null, fontSize = 13.sp,
        maxLines = 1, modifier = Modifier.padding(start = 8.dp),
    )
}
