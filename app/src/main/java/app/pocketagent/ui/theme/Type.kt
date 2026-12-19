package app.pocketagent.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.pocketagent.R

/**
 * Sans = UI text (Schibsted Grotesk, variable weight, OFL).
 * Mono = code, paths, commands and model ids only (IBM Plex Mono, OFL).
 * minSdk 26 supports variable font axes from API 26.
 */
@OptIn(ExperimentalTextApi::class)
private fun sg(w: FontWeight) = Font(
    R.font.schibsted_grotesk, weight = w,
    variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)),
)

val SansFamily: FontFamily = FontFamily(
    sg(FontWeight.Normal), sg(FontWeight.Medium), sg(FontWeight.SemiBold), sg(FontWeight.Bold),
)
val MonoFamily: FontFamily = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
)

val PaTypography = Typography(
    displaySmall = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = SansFamily, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = SansFamily, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = SansFamily, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    labelMedium = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp),
)

val CodeStyle = TextStyle(fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 18.sp)
