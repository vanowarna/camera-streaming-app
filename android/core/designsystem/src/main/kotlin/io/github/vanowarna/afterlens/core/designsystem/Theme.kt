package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Doc 15 asks for Inter and JetBrains Mono; they are bundled in Phase 9. Until then the
// platform fallbacks (Roboto / Roboto Mono) from doc 15 §3 are used.
private val SansFamily = FontFamily.Default
private val MonoFamily = FontFamily.Monospace

private val AfterlensColorScheme = darkColorScheme(
    primary = AfterlensColors.TextPrimary,
    onPrimary = AfterlensColors.BgBase,
    secondary = AfterlensColors.TextSecondary,
    onSecondary = AfterlensColors.BgBase,
    tertiary = AfterlensColors.AccentRed,
    onTertiary = AfterlensColors.TextPrimary,
    background = AfterlensColors.BgBase,
    onBackground = AfterlensColors.TextPrimary,
    surface = AfterlensColors.BgSurface,
    onSurface = AfterlensColors.TextPrimary,
    surfaceVariant = AfterlensColors.BgSurfaceRaised,
    onSurfaceVariant = AfterlensColors.TextSecondary,
    outline = AfterlensColors.LineHairline,
    outlineVariant = AfterlensColors.LineStrong,
    error = AfterlensColors.AccentRed,
    onError = AfterlensColors.TextPrimary
)

/** Type scale from doc 15 §3. Readouts use tabular (monospaced) digits. */
object AfterlensType {
    val Display =
        TextStyle(
            fontFamily = SansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 28.sp,
            lineHeight = 34.sp
        )
    val Title =
        TextStyle(
            fontFamily = SansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp
        )
    val Body =
        TextStyle(
            fontFamily = SansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        )
    val Label = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.04.em
    )
    val ReadoutLarge = TextStyle(
        fontFamily = MonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        fontFeatureSettings = "tnum"
    )
    val ReadoutSmall = TextStyle(
        fontFamily = MonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )
    val Caption =
        TextStyle(
            fontFamily = SansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = 14.sp
        )
}

private val AfterlensTypography = Typography(
    displaySmall = AfterlensType.Display,
    titleLarge = AfterlensType.Title,
    bodyLarge = AfterlensType.Body,
    bodyMedium = AfterlensType.Body,
    labelMedium = AfterlensType.Label,
    labelSmall = AfterlensType.Caption
)

/** Afterlens is dark-only (doc 15 decisions). */
@Composable
fun AfterlensTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AfterlensColorScheme,
        typography = AfterlensTypography,
        content = content
    )
}
