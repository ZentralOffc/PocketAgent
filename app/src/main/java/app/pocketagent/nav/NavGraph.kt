package app.pocketagent.nav

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.pocketagent.ui.screens.AgentsScreen
import app.pocketagent.ui.screens.ChatScreen
import app.pocketagent.ui.screens.GithubScreen
import app.pocketagent.ui.screens.HealthScreen
import app.pocketagent.ui.screens.PreviewScreen
import app.pocketagent.ui.screens.ProviderFormScreen
import app.pocketagent.ui.screens.ProvidersScreen
import app.pocketagent.ui.screens.SettingsScreen
import app.pocketagent.ui.screens.SplashScreen
import app.pocketagent.ui.screens.SshScreen

object Route {
    const val Splash = "splash"
    const val Health = "health"
    const val Chat = "chat"
    const val Settings = "settings"
    const val Providers = "providers"
    const val ProviderForm = "providerForm?id={id}"
    const val Github = "github"
    const val Agents = "agents"
    const val Ssh = "ssh"
    const val Preview = "preview"
}

@Composable
fun PocketNav() {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    // TODO: start at Splash then Health on first launch (needs persisted onboarding flag).
    NavHost(navController = nav, startDestination = Route.Chat) {
        composable(Route.Splash) { SplashScreen(onDone = { nav.navigate(Route.Health) }) }
        composable(Route.Health) {
            HealthScreen(
                onDone = { nav.navigate(Route.Chat) { popUpTo(Route.Health) { inclusive = true } } },
                onSkipToSsh = { nav.navigate(Route.Ssh) },
            )
        }
        composable(Route.Chat) {
            ChatScreen(
                onSettings = { nav.navigate(Route.Settings) },
                onPreview = { nav.navigate(Route.Preview) },
            )
        }
        composable(Route.Settings) {
            SettingsScreen(
                onBack = back,
                onProviders = { nav.navigate(Route.Providers) },
                onAgents = { nav.navigate(Route.Agents) },
                onSsh = { nav.navigate(Route.Ssh) },
                onHealth = { nav.navigate(Route.Health) },
                onGithub = { nav.navigate(Route.Github) },
            )
        }
        composable(Route.Providers) {
            ProvidersScreen(
                onBack = back,
                onAdd = { nav.navigate("providerForm") },
                onEdit = { nav.navigate("providerForm?id=$it") },
            )
        }
        composable(
            Route.ProviderForm,
            arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { ProviderFormScreen(editId = it.arguments?.getString("id"), onBack = back) }
        composable(Route.Github) { GithubScreen(onBack = back) }
        composable(Route.Agents) { AgentsScreen(onBack = back) }
        composable(Route.Ssh) { SshScreen(onBack = back) }
        composable(Route.Preview) { PreviewScreen(onClose = back) }
    }
}
