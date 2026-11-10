package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Colour tokens of the "Monitor" design (doc 15 §3). Use these, never raw hex values, in
 * feature code.
 *
 * Rules: signal red is used for one thing only, the stream being live. Primary actions are
 * white. Green appears only as small status dots. Elevation is tone (Base, Layer1, Layer2),
 * never shadow.
 */
object AfterlensColors {
    /** True black around and behind the camera picture (letterbox). */
    val VideoBlack = Color(0xFF000000)

    /** App background. */
    val Base = Color(0xFF0A0A0B)

    /** Sheets and grouped lists. */
    val Layer1 = Color(0xFF141416)

    /** Inputs, selected rows, keys, secondary buttons, deck buttons. */
    val Layer2 = Color(0xFF1D1D20)

    /** 1 dp separators and outlines. */
    val Hairline = Color(0xFF27272B)

    /** Stronger outlines: outline buttons, tags, focused borders. */
    val LineStrong = Color(0xFF34343A)

    /** Inactive control parts: sheet grabber, disabled switch thumb, record ring while busy. */
    val ControlInactive = Color(0xFF3F3F46)

    /** Text and the fill of primary actions. */
    val TextPrimary = Color(0xFFFAFAFA)

    /** Long-form body copy and sparklines that sit one step below [TextPrimary]. */
    val TextBody = Color(0xFFD4D4D8)

    /** Labels and captions. */
    val TextSecondary = Color(0xFFA1A1AA)

    /** Hints and inactive values. */
    val TextTertiary = Color(0xFF7C7C85)

    /** Disabled text and minor ruler ticks. */
    val TextDisabled = Color(0xFF52525B)

    /** Text and icons placed on a white (primary) fill. */
    val OnPrimary = Base

    /** LIVE only: tally, record disc, frame line, critical notice bar. */
    val SignalRed = Color(0xFFFF3B30)

    /** Destructive text ("New password", "STOPPED"); readable red on dark surfaces. */
    val SignalRedText = Color(0xFFFF8A82)

    /** The record disc while the stream is starting. */
    val SignalRedDim = Color(0xFF5A1A16)

    /** Tally square on the dimmed (screen-saver) live screen. */
    val SignalRedNight = Color(0xFFB3241C)

    /** Readout text on the dimmed (screen-saver) live screen. */
    val TextNight = Color(0xFF8E8E96)

    /** Warnings: phone warm, reconnecting. */
    val Amber = Color(0xFFFFB020)

    /** Background of amber chips (the RECONNECTING tally). */
    val AmberSurface = Color(0xFF3D2A08)

    /** Healthy: 6 dp dots only, never body text. */
    val Green = Color(0xFF30D158)

    /** Chrome over video: Base at 72 % (chips, quality line, histogram). */
    val ChromeScrim = Base.copy(alpha = 0.72f)

    /** Denser chrome over video: Base at 78 % (signal strip). */
    val ChromeScrimStrong = Base.copy(alpha = 0.78f)

    /** Dividers inside chrome that sits over video. */
    val ChromeDivider = Color.White.copy(alpha = 0.10f)

    /** Rule-of-thirds grid lines over the preview. */
    val GridLine = Color.White.copy(alpha = 0.18f)

    // ---- v1 names, kept so screens compile until they are rebuilt in P9. ----

    @Deprecated("Use Base", ReplaceWith("AfterlensColors.Base"))
    val BgBase = Base

    @Deprecated("Use Layer1", ReplaceWith("AfterlensColors.Layer1"))
    val BgSurface = Layer1

    @Deprecated("Use Layer2", ReplaceWith("AfterlensColors.Layer2"))
    val BgSurfaceRaised = Layer2

    @Deprecated("Use Hairline", ReplaceWith("AfterlensColors.Hairline"))
    val LineHairline = Hairline

    @Deprecated(
        "Use SignalRed (LIVE only) or SignalRedText",
        ReplaceWith("AfterlensColors.SignalRed")
    )
    val AccentRed = SignalRed

    @Deprecated("Use SignalRedDim", ReplaceWith("AfterlensColors.SignalRedDim"))
    val AccentRedDim = SignalRedDim

    @Deprecated("Use Amber", ReplaceWith("AfterlensColors.Amber"))
    val StatusAmber = Amber

    @Deprecated("Use Green", ReplaceWith("AfterlensColors.Green"))
    val StatusGreen = Green
}

/** Spacing (4 dp grid), radius and size tokens (doc 15 §3). */
object AfterlensDimens {
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space20 = 20.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val Space48 = 48.dp

    /** Left and right margin of every screen. */
    val ScreenMargin = 16.dp

    /** Width of separators and outlines. */
    val Hairline = 1.dp

    /** Chips, keys, tally, small tags. */
    val RadiusChip = 6.dp

    /** Small buttons (40 dp and 36 dp high). */
    val RadiusSmallButton = 8.dp

    /** Regular buttons and the link field. */
    val RadiusButton = 10.dp

    /** Groups, cards, notices and deck buttons. */
    val RadiusGroup = 12.dp

    /** Top corners of a bottom sheet. */
    val RadiusSheet = 22.dp

    /** Minimum touch target. */
    val MinTouchTarget = 48.dp

    /** The record (start/stop) button. */
    val RecordButton = 76.dp

    /** The square of a deck button (Connect, Flip, Dim). */
    val DeckButton = 52.dp

    /** Height of the tally chip. */
    val TallyHeight = 28.dp

    /** Thickness of the tally line under the top bar and of notice side bars. */
    val SignalLine = 3.dp

    /** Standard icon size inside 48 dp targets and deck buttons. */
    val IconSize = 22.dp

    /** Small icon size inside buttons and chips. */
    val IconSizeSmall = 16.dp

    @Deprecated("Not on the 4 dp grid; use Space4", ReplaceWith("AfterlensDimens.Space4"))
    val Space2 = 2.dp

    @Deprecated("Use RadiusChip", ReplaceWith("AfterlensDimens.RadiusChip"))
    val RadiusSmall = RadiusChip

    @Deprecated(
        "Use RadiusSmallButton or RadiusButton",
        ReplaceWith("AfterlensDimens.RadiusButton")
    )
    val RadiusMedium = RadiusButton

    @Deprecated("Use RadiusGroup or RadiusSheet", ReplaceWith("AfterlensDimens.RadiusGroup"))
    val RadiusLarge = RadiusGroup
}

/** Ready-made shapes for the radius tokens. */
object AfterlensShapes {
    val Chip = RoundedCornerShape(AfterlensDimens.RadiusChip)
    val SmallButton = RoundedCornerShape(AfterlensDimens.RadiusSmallButton)
    val Button = RoundedCornerShape(AfterlensDimens.RadiusButton)
    val Group = RoundedCornerShape(AfterlensDimens.RadiusGroup)
    val SheetTop = RoundedCornerShape(
        topStart = AfterlensDimens.RadiusSheet,
        topEnd = AfterlensDimens.RadiusSheet
    )
}

/**
 * Motion tokens. Presses take [PRESS_MILLIS], sheets [SHEET_MILLIS], both with [Standard]
 * easing. When the user turned animations off ([rememberReduceMotion]), skip movement and
 * cross-fade instead. The tally never blinks.
 */
object AfterlensMotion {
    const val PRESS_MILLIS = 120
    const val SHEET_MILLIS = 220
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}
