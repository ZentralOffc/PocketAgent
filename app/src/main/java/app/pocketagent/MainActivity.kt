package app.pocketagent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.pocketagent.nav.PocketNav
import app.pocketagent.ui.theme.Pa
import app.pocketagent.ui.theme.PocketAgentTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(LocaleHelper.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = when (graph.themeMode) {
                "dark" -> true
                "system" -> isSystemInDarkTheme()
                else -> false
            }
            // Keep status and navigation bar icons readable on whichever theme is active.
            val view = LocalView.current
            SideEffect {
                val c = WindowCompat.getInsetsController(window, view)
                c.isAppearanceLightStatusBars = !dark
                c.isAppearanceLightNavigationBars = !dark
            }
            PocketAgentTheme(dark = dark) {
                Box(Modifier.fillMaxSize().background(Pa.c.bg).safeDrawingPadding()) {
                    PocketNav()
                }
            }
        }
    }
}
