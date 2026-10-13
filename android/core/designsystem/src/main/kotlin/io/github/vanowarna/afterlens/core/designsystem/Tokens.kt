package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Colour tokens from doc 15 §3. Use these, never raw hex values, in feature code. */
object AfterlensColors {
    val BgBase = Color(0xFF0B0B0C)
    val BgSurface = Color(0xFF141416)
    val BgSurfaceRaised = Color(0xFF1C1C1F)
    val LineHairline = Color(0xFF2A2A2E)
    val LineStrong = Color(0xFF3A3A40)
    val TextPrimary = Color(0xFFF2F2F2)
    val TextSecondary = Color(0xFFA0A0A8)
    val TextTertiary = Color(0xFF6B6B73)
    val AccentRed = Color(0xFFE10600)
    val AccentRedDim = Color(0xFF5A0A08)
    val StatusAmber = Color(0xFFE8A317)
    val StatusGreen = Color(0xFF3DBE6A)
}

/** Spacing, radius and size tokens from doc 15 §3. */
object AfterlensDimens {
    val Space2 = 2.dp
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val Space48 = 48.dp
    val ScreenMargin = 16.dp
    val Hairline = 1.dp
    val RadiusSmall = 4.dp
    val RadiusMedium = 8.dp
    val RadiusLarge = 16.dp
    val MinTouchTarget = 48.dp
}
