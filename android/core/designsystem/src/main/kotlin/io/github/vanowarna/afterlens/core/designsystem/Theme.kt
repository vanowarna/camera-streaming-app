package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// Material roles mapped to Monitor tokens so stock Material components already look right:
// primary is WHITE (actions are white), red is not a Material role at all except `error`
// paired with the readable red text colour. Elevation is tone, so every tonal surface
// container maps to one of Base / Layer1 / Layer2.
private val AfterlensColorScheme = darkColorScheme(
    primary = AfterlensColors.TextPrimary,
    onPrimary = AfterlensColors.OnPrimary,
    primaryContainer = AfterlensColors.Layer2,
    onPrimaryContainer = AfterlensColors.TextPrimary,
    inversePrimary = AfterlensColors.Base,
    secondary = AfterlensColors.TextSecondary,
    onSecondary = AfterlensColors.Base,
    secondaryContainer = AfterlensColors.Layer2,
    onSecondaryContainer = AfterlensColors.TextPrimary,
    tertiary = AfterlensColors.TextSecondary,
    onTertiary = AfterlensColors.Base,
    tertiaryContainer = AfterlensColors.Layer2,
    onTertiaryContainer = AfterlensColors.TextPrimary,
    background = AfterlensColors.Base,
    onBackground = AfterlensColors.TextPrimary,
    surface = AfterlensColors.Base,
    onSurface = AfterlensColors.TextPrimary,
    surfaceVariant = AfterlensColors.Layer2,
    onSurfaceVariant = AfterlensColors.TextSecondary,
    surfaceTint = AfterlensColors.Base,
    inverseSurface = AfterlensColors.TextPrimary,
    inverseOnSurface = AfterlensColors.Base,
    error = AfterlensColors.SignalRedText,
    onError = AfterlensColors.Base,
    errorContainer = AfterlensColors.SignalRedDim,
    onErrorContainer = AfterlensColors.TextPrimary,
    outline = AfterlensColors.LineStrong,
    outlineVariant = AfterlensColors.Hairline,
    scrim = AfterlensColors.VideoBlack,
    surfaceBright = AfterlensColors.Layer2,
    surfaceContainer = AfterlensColors.Layer1,
    surfaceContainerHigh = AfterlensColors.Layer2,
    surfaceContainerHighest = AfterlensColors.Layer2,
    surfaceContainerLow = AfterlensColors.Layer1,
    surfaceContainerLowest = AfterlensColors.Base,
    surfaceDim = AfterlensColors.Base
)

private val AfterlensTypography = Typography(
    displayLarge = AfterlensType.Display,
    displayMedium = AfterlensType.Display,
    displaySmall = AfterlensType.Display,
    headlineLarge = AfterlensType.Title,
    headlineMedium = AfterlensType.Title,
    headlineSmall = AfterlensType.Headline,
    titleLarge = AfterlensType.Title,
    titleMedium = AfterlensType.Headline,
    titleSmall = AfterlensType.Body,
    bodyLarge = AfterlensType.Body,
    bodyMedium = AfterlensType.Callout,
    bodySmall = AfterlensType.Caption,
    labelLarge = AfterlensType.Callout,
    labelMedium = AfterlensType.Caption,
    labelSmall = AfterlensType.Label
)

private val AfterlensMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(AfterlensDimens.RadiusChip),
    small = RoundedCornerShape(AfterlensDimens.RadiusSmallButton),
    medium = RoundedCornerShape(AfterlensDimens.RadiusButton),
    large = RoundedCornerShape(AfterlensDimens.RadiusGroup),
    extraLarge = RoundedCornerShape(AfterlensDimens.RadiusSheet)
)

/**
 * The Afterlens theme. Dark only (the app is a monitor: true black around the picture).
 * Wrap every screen and every @Preview in it.
 */
@Composable
fun AfterlensTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AfterlensColorScheme,
        typography = AfterlensTypography,
        shapes = AfterlensMaterialShapes,
        content = content
    )
}
