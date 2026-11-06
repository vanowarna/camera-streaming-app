package io.github.vanowarna.afterlens.core.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The corner the on-screen text sits in (F-13). */
enum class OsdPosition { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

/**
 * Text burned into the video (F-13, P8): the date and time and/or a camera name, in one corner.
 * Off by default. A blank [name] means "use the phone's name".
 */
data class OsdSettings(
    val enabled: Boolean = false,
    val showTime: Boolean = true,
    val showName: Boolean = true,
    val name: String = "",
    val position: OsdPosition = OsdPosition.TOP_LEFT
) {
    companion object {
        /** Longest camera name shown; longer names are cut. */
        const val MAX_NAME_LENGTH = 32
    }
}

/** Builds the on-screen text. Pure, so it is unit-tested; the engine calls it once a second. */
object OsdText {
    /** ISO-like and 24-hour in every language, so viewers and NVRs read it the same way. */
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
    private const val SEPARATOR = "  "

    /**
     * "Kitchen  2026-11-06 14:03:27" for [nowMillis] in [zone]. [defaultName] replaces a blank
     * name. Returns "" when there is nothing to show.
     */
    fun format(
        settings: OsdSettings,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        defaultName: String = ""
    ): String {
        val name = if (settings.showName) {
            sanitizeName(settings.name.ifBlank { defaultName })
        } else {
            ""
        }
        val time = if (settings.showTime) {
            TIME_FORMAT.format(Instant.ofEpochMilli(nowMillis).atZone(zone))
        } else {
            ""
        }
        return listOf(name, time).filter { it.isNotEmpty() }.joinToString(SEPARATOR)
    }

    /**
     * One line of at most [OsdSettings.MAX_NAME_LENGTH] characters: control characters (new
     * lines, tabs) become spaces, runs of spaces collapse, and a cut never splits an emoji.
     */
    fun sanitizeName(raw: String): String {
        val oneLine = raw.map { if (Character.isISOControl(it)) ' ' else it }
            .joinToString("")
            .replace(WHITESPACE, " ")
            .trim()
        if (oneLine.length <= OsdSettings.MAX_NAME_LENGTH) return oneLine
        var cut = oneLine.take(OsdSettings.MAX_NAME_LENGTH)
        if (cut.last().isHighSurrogate()) cut = cut.dropLast(1)
        return cut.trimEnd()
    }

    private val WHITESPACE = Regex("\\s+")
}

/** Where the text box goes, in RootEncoder sprite units: percent of the frame, from top left. */
data class OsdBox(
    val xPercent: Float,
    val yPercent: Float,
    val widthPercent: Float,
    val heightPercent: Float
)

/**
 * Text size and placement in stream pixels (F-13). Sizes follow the frame's SHORT side, so the
 * text is the same size in portrait and landscape and a full line fits a portrait frame.
 */
object OsdLayout {
    /** Text height: 3.5 % of the short side (38 px at 1080p). */
    const val TEXT_FRACTION = 0.035f

    /** Gap between the box and the frame edge: 2 % of the short side. */
    const val MARGIN_FRACTION = 0.02f
    const val MIN_TEXT_PX = 12

    fun textSizePx(frameWidth: Int, frameHeight: Int): Int =
        max(MIN_TEXT_PX, (min(frameWidth, frameHeight) * TEXT_FRACTION).roundToInt())

    fun marginPx(frameWidth: Int, frameHeight: Int): Int =
        (min(frameWidth, frameHeight) * MARGIN_FRACTION).roundToInt()

    /** The box of [boxWidth] x [boxHeight] pixels in the [position] corner of the frame. */
    fun place(
        position: OsdPosition,
        frameWidth: Int,
        frameHeight: Int,
        boxWidth: Int,
        boxHeight: Int
    ): OsdBox {
        val margin = marginPx(frameWidth, frameHeight)
        val width = boxWidth * 100f / frameWidth
        val height = boxHeight * 100f / frameHeight
        val marginX = margin * 100f / frameWidth
        val marginY = margin * 100f / frameHeight
        val left = position == OsdPosition.TOP_LEFT || position == OsdPosition.BOTTOM_LEFT
        val top = position == OsdPosition.TOP_LEFT || position == OsdPosition.TOP_RIGHT
        return OsdBox(
            xPercent = if (left) marginX else 100f - width - marginX,
            yPercent = if (top) marginY else 100f - height - marginY,
            widthPercent = width,
            heightPercent = height
        )
    }
}
