package app.pocketagent.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketagent.R
import app.pocketagent.ui.components.GroupCard
import app.pocketagent.ui.components.GroupRow
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.ProviderLogo
import app.pocketagent.ui.theme.Pa

private fun hintFor(id: String): Int = when (id) {
    "gemini" -> R.string.provider_hint_gemini
    "openai" -> R.string.provider_hint_openai
    "deepseek" -> R.string.provider_hint_deepseek
    "openrouter" -> R.string.provider_hint_openrouter
    else -> R.string.provider_hint_custom
}

/** Pick a built-in provider (id) or "custom". Built-ins already added are hidden. */
@Composable
fun ProviderPickerScreen(onBack: () -> Unit, onPick: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val builtIns = remember { availableBuiltIns(app) }
    Column(Modifier.fillMaxSize()) {
        PaTopBar(stringResource(R.string.provider_picker_title), onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                stringResource(R.string.provider_picker_intro), color = Pa.c.mute, fontSize = 14.sp, lineHeight = 21.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            GroupCard(Modifier.padding(top = 8.dp)) {
                builtIns.forEach { p ->
                    GroupRow(
                        p.name, supporting = stringResource(hintFor(p.id)),
                        leading = { ProviderLogo(p.id, p.name, 40.dp) },
                        onClick = { onPick(p.id) },
                    )
                }
                GroupRow(
                    stringResource(R.string.provider_custom_name), supporting = stringResource(R.string.provider_hint_custom),
                    leading = { ProviderLogo("custom", stringResource(R.string.provider_custom_name), 40.dp) },
                    onClick = { onPick("custom") }, showDivider = false,
                )
            }
            if (builtIns.isEmpty()) {
                Text(
                    stringResource(R.string.provider_picker_all_added), color = Pa.c.mute, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        }
    }
}
