@file:OptIn(ExperimentalTextApi::class)

package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Both fonts are variable (wght axis) and bundled under the SIL OFL 1.1
// (android/core/designsystem/OFL-Geist.txt, NOTICE). Each weight is the same file with a
// different variation setting, so Android picks the right instance on API 26+.
private fun geist(resId: Int, weight: Int) = Font(
    resId = resId,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

/** Geist: every UI word. */
val GeistFamily = FontFamily(
    geist(R.font.geist, 400),
    geist(R.font.geist, 500),
    geist(R.font.geist, 600),
    geist(R.font.geist, 700)
)

/** Geist Mono: every number (tabular by construction), links and codes. */
val GeistMonoFamily = FontFamily(
    geist(R.font.geist_mono, 400),
    geist(R.font.geist_mono, 500)
)

/**
 * The type scale (doc 15 §4). Sizes are sp so they follow the user's font size.
 * Colour is not part of a style; pass it at the call site.
 */
object AfterlensType {
    /** 32/38 semibold: onboarding and screen titles ("Ready to stream"). */
    val Display = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.03).em
    )

    /** 22/28 semibold: sheet titles ("Connect"). */
    val Title = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.02).em
    )

    /** 17/22 semibold: section heads, dial names ("Steady picture"). */
    val Headline = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    )

    /** 15/22 regular: body text and list-row titles. */
    val Body = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    )

    /** 13/18 regular: notice bodies, hints under controls ("Changes apply on the next start."). */
    val Callout = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )

    /** 12/17 regular: row subtitles, footers, deck-button labels. */
    val Caption = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    )

    /** 11/14 medium, +0.08 em: section labels. Pass the text in upper case. */
    val Label = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.08.em
    )

    /** 28/32 mono medium: the big value of a dial, the timer. */
    val Readout = TextStyle(
        fontFamily = GeistMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.02).em
    )

    /** 13/18 mono: links, addresses, "1080p · 30 fps · 6.0 Mb/s". */
    val Data = TextStyle(
        fontFamily = GeistMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )

    /** 10/12 mono, +0.04 em: captions inside the signal strip ("FPS"). Pass upper case. */
    val Cap = TextStyle(
        fontFamily = GeistMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.04.em
    )

    @Deprecated("v1 style; use Readout or Data", ReplaceWith("AfterlensType.Readout"))
    val ReadoutLarge = TextStyle(
        fontFamily = GeistMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 24.sp
    )

    @Deprecated("v1 style; use Data", ReplaceWith("AfterlensType.Data"))
    val ReadoutSmall = TextStyle(
        fontFamily = GeistMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
}
