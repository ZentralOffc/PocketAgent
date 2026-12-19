package app.pocketagent.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Design tokens copied 1:1 from the HTML prototype ("pocket" system). */
@Immutable
class PaColors(
    val bg: Color, val ink: Color, val mute: Color, val line: Color, val panel: Color,
    val tint: Color, val acc: Color, val btn: Color, val btnInk: Color, val vio: Color,
    val dan: Color, val warn: Color, val addBg: Color, val delBg: Color,
    val addInk: Color, val delInk: Color, val scrim: Color,
    val dark: Boolean,
)

val LightPa = PaColors(
    bg = Color(0xFFF4F6F3), ink = Color(0xFF111816), mute = Color(0xFF56615B),
    line = Color(0xFFD3D9D4), panel = Color(0xFFFFFFFF), tint = Color(0xFFE5EFE8),
    acc = Color(0xFF00764A), btn = Color(0xFF111816), btnInk = Color(0xFFF4F6F3),
    vio = Color(0xFF5B3BE0), dan = Color(0xFFB3261E), warn = Color(0xFF8A5700),
    addBg = Color(0xFFDDF1E4), delBg = Color(0xFFF7E0DD),
    addInk = Color(0xFF0B5A36), delInk = Color(0xFF8F1F18),
    scrim = Color(0x73111816),
    dark = false,
)

val DarkPa = PaColors(
    bg = Color(0xFF0B0F0E), ink = Color(0xFFE9EEEA), mute = Color(0xFF9AA59F),
    line = Color(0xFF26302C), panel = Color(0xFF121816), tint = Color(0xFF15241D),
    acc = Color(0xFF3EE59A), btn = Color(0xFFE9EEEA), btnInk = Color(0xFF0B0F0E),
    vio = Color(0xFFB7A2FF), dan = Color(0xFFFF8A80), warn = Color(0xFFF2C26B),
    addBg = Color(0xFF10281D), delBg = Color(0xFF2E1614),
    addInk = Color(0xFF8FE6B8), delInk = Color(0xFFFFB4B0),
    scrim = Color(0x99000000),
    dark = true,
)

val LocalPa = staticCompositionLocalOf { LightPa }

/** Shorthand: `Pa.c.ink`. */
object Pa {
    val c: PaColors
        @Composable @ReadOnlyComposable get() = LocalPa.current
}

/** The logo gradient. Used only on the focal element of a screen. */
val LogoGradient = Brush.linearGradient(
    listOf(Color(0xFF00D68F), Color(0xFF1FB6E8), Color(0xFF6D4AFF)),
)

@Composable
fun PocketAgentTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val pa = if (dark) DarkPa else LightPa
    val scheme = if (dark) {
        darkColorScheme(
            primary = pa.btn, onPrimary = pa.btnInk, background = pa.bg, onBackground = pa.ink,
            surface = pa.panel, onSurface = pa.ink, outline = pa.line, error = pa.dan,
            surfaceVariant = pa.tint, onSurfaceVariant = pa.mute, scrim = pa.scrim,
        )
    } else {
        lightColorScheme(
            primary = pa.btn, onPrimary = pa.btnInk, background = pa.bg, onBackground = pa.ink,
            surface = pa.panel, onSurface = pa.ink, outline = pa.line, error = pa.dan,
            surfaceVariant = pa.tint, onSurfaceVariant = pa.mute, scrim = pa.scrim,
        )
    }
    CompositionLocalProvider(LocalPa provides pa) {
        MaterialTheme(colorScheme = scheme, typography = PaTypography, content = content)
    }
}
