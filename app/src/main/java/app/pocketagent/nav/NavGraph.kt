package app.pocketagent.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.pocketagent.R
import app.pocketagent.ui.components.Hairline
import app.pocketagent.ui.screens.ChatScreen
import app.pocketagent.ui.screens.ChatsListScreen
import app.pocketagent.ui.screens.EnvironmentScreen
import app.pocketagent.ui.screens.FilesScreen
import app.pocketagent.ui.screens.GithubScreen
import app.pocketagent.ui.screens.PreviewScreen
import app.pocketagent.ui.screens.ProviderFormScreen
import app.pocketagent.ui.screens.ProviderPickerScreen
import app.pocketagent.ui.screens.ProvidersScreen
import app.pocketagent.ui.screens.SettingsScreen
import app.pocketagent.ui.screens.SkillsScreen
import app.pocketagent.ui.screens.TerminalScreen
import app.pocketagent.ui.theme.Pa

object Route {
    // Tabs
    const val Chat = "chat"
    const val Files = "files"
    const val Preview = "preview"
    const val Terminal = "terminal"
    const val Settings = "settings"
    // Pushed screens (no bottom bar)
    const val Chats = "chats"
    const val Environment = "environment"
    const val Providers = "providers"
    const val ProviderPicker = "providerPicker"
    const val ProviderForm = "providerForm?preset={preset}&id={id}"
    const val Github = "github"
    const val Skills = "skills"

    fun providerForm(preset: String? = null, id: String? = null) =
        "providerForm?preset=${preset ?: ""}&id=${id ?: ""}"
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val Tabs = listOf(
    Tab(Route.Chat, R.string.tab_agent, Icons.Outlined.AutoAwesome),
    Tab(Route.Files, R.string.tab_files, Icons.Outlined.FolderOpen),
    Tab(Route.Preview, R.string.tab_preview, Icons.Outlined.Language),
    Tab(Route.Terminal, R.string.tab_terminal, Icons.Outlined.Terminal),
    Tab(Route.Settings, R.string.tab_settings, Icons.Outlined.Settings),
)

private fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun PocketNav() {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    val showBar = Tabs.any { it.route == current }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            NavHost(navController = nav, startDestination = Route.Chat) {
                composable(Route.Chat) {
                    ChatScreen(
                        onOpenChats = { nav.navigate(Route.Chats) },
                        onAddProvider = { nav.navigate(Route.Providers) },
                    )
                }
                composable(Route.Files) { FilesScreen(onAskAgent = { nav.goTab(Route.Chat) }) }
                composable(Route.Preview) { PreviewScreen(onAskAgent = { nav.goTab(Route.Chat) }) }
                composable(Route.Terminal) { TerminalScreen() }
                composable(Route.Settings) {
                    SettingsScreen(
                        onEnvironment = { nav.navigate(Route.Environment) },
                        onProviders = { nav.navigate(Route.Providers) },
                        onGithub = { nav.navigate(Route.Github) },
                        onSkills = { nav.navigate(Route.Skills) },
                    )
                }
                composable(Route.Chats) { ChatsListScreen(onBack = back, onOpened = { nav.popBackStack(Route.Chat, false) }) }
                composable(Route.Environment) { EnvironmentScreen(onBack = back) }
                composable(Route.Providers) {
                    ProvidersScreen(
                        onBack = back,
                        onAdd = { nav.navigate(Route.ProviderPicker) },
                        onEdit = { nav.navigate(Route.providerForm(id = it)) },
                    )
                }
                composable(Route.ProviderPicker) {
                    ProviderPickerScreen(onBack = back, onPick = { nav.navigate(Route.providerForm(preset = it)) })
                }
                composable(
                    Route.ProviderForm,
                    arguments = listOf(
                        navArgument("preset") { type = NavType.StringType; defaultValue = "" },
                        navArgument("id") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) {
                    ProviderFormScreen(
                        presetId = it.arguments?.getString("preset")?.ifBlank { null },
                        editId = it.arguments?.getString("id")?.ifBlank { null },
                        // After saving, return to the providers list.
                        onBack = back,
                        onSaved = { nav.popBackStack(Route.Providers, false) },
                    )
                }
                composable(Route.Github) { GithubScreen(onBack = back) }
                composable(Route.Skills) { SkillsScreen(onBack = back) }
            }
        }
        if (showBar) {
            Hairline()
            Row(Modifier.fillMaxWidth().height(76.dp).background(Pa.c.panel)) {
                Tabs.forEach { t ->
                    val on = current == t.route
                    Column(
                        Modifier.weight(1f).fillMaxSize().clickable(role = Role.Tab) { nav.goTab(t.route) }.padding(top = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.width(56.dp).height(30.dp).clip(RoundedCornerShape(15.dp))
                                .background(if (on) Pa.c.tint else androidx.compose.ui.graphics.Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(t.icon, null, tint = if (on) Pa.c.ink else Pa.c.mute, modifier = Modifier.size(22.dp))
                        }
                        Text(
                            stringResource(t.label), color = if (on) Pa.c.ink else Pa.c.mute, fontSize = 12.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
