package app.pocketagent.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketagent.R
import app.pocketagent.graph
import app.pocketagent.ui.components.GroupCard
import app.pocketagent.ui.components.GroupRow
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.SectionLabel
import app.pocketagent.ui.components.Segmented
import app.pocketagent.ui.theme.Pa

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val Themes = listOf("light", "dark", "system")
private val Langs = listOf("system", "en", "in")

@Composable
fun SettingsScreen(
    onEnvironment: () -> Unit,
    onProviders: () -> Unit,
    onGithub: () -> Unit,
    onSkills: () -> Unit,
) {
    val ctx = LocalContext.current
    val g = ctx.graph
    // Re-read on every recomposition: returning from a pushed screen recomposes this one.
    val providerCount = g.store.allProviders(g.vault::has).size
    val host = g.activeHost()?.name ?: "Termux"
    val gh = g.store.githubLogin
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
    }

    Column(Modifier.fillMaxSize()) {
        PaTopBar(stringResource(R.string.settings_title))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SectionLabel(stringResource(R.string.settings_group_connection), Modifier.padding(top = 4.dp))
            GroupCard {
                GroupRow(stringResource(R.string.settings_environment), supporting = host, onClick = onEnvironment)
                GroupRow(
                    stringResource(R.string.settings_providers),
                    supporting = if (providerCount == 0) stringResource(R.string.settings_providers_none)
                    else pluralStringResource(R.plurals.settings_providers_count, providerCount, providerCount),
                    onClick = onProviders,
                )
                GroupRow(
                    stringResource(R.string.settings_github),
                    supporting = gh ?: stringResource(R.string.settings_github_out),
                    onClick = onGithub, showDivider = false,
                )
            }

            SectionLabel(stringResource(R.string.settings_group_agent))
            GroupCard {
                GroupRow(
                    stringResource(R.string.settings_permissions),
                    supporting = stringResource(R.string.settings_soon),
                    enabled = false, onClick = {},
                )
                GroupRow(
                    stringResource(R.string.settings_skills),
                    supporting = stringResource(R.string.settings_skills_hint),
                    onClick = onSkills, showDivider = false,
                )
            }

            SectionLabel(stringResource(R.string.settings_group_appearance))
            GroupCard {
                Column(Modifier.padding(12.dp)) {
                    Segmented(
                        listOf(
                            stringResource(R.string.settings_theme_light),
                            stringResource(R.string.settings_theme_dark),
                            stringResource(R.string.settings_theme_system),
                        ),
                        selected = Themes.indexOf(g.themeMode).coerceAtLeast(0),
                        onSelect = { g.setTheme(Themes[it]) },
                    )
                }
            }

            SectionLabel(stringResource(R.string.settings_group_language))
            GroupCard {
                Column(Modifier.padding(12.dp)) {
                    Segmented(
                        listOf(
                            stringResource(R.string.settings_lang_system),
                            stringResource(R.string.settings_lang_en),
                            stringResource(R.string.settings_lang_in),
                        ),
                        selected = Langs.indexOf(g.store.language).coerceAtLeast(0),
                        onSelect = {
                            if (Langs[it] != g.store.language) {
                                g.store.language = Langs[it]
                                // attachBaseContext reads the new value on recreate.
                                ctx.findActivity()?.recreate()
                            }
                        },
                    )
                }
            }

            SectionLabel(stringResource(R.string.settings_group_about))
            GroupCard {
                GroupRow(
                    stringResource(R.string.settings_license),
                    supporting = stringResource(R.string.settings_license_value),
                )
                GroupRow(
                    stringResource(R.string.settings_creator),
                    supporting = stringResource(R.string.settings_creator_value) + "  zentral.my.id",
                    onClick = {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://zentral.my.id")))
                    },
                )
                GroupRow(
                    stringResource(R.string.settings_version),
                    supporting = version, showDivider = false,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
