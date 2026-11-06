package io.github.vanowarna.afterlens.core.model

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class OsdTest {

    private val zone = ZoneId.of("Europe/Berlin")

    /** 2026-11-06 14:03:27 in Berlin (UTC+1 in November). */
    private val now = LocalDateTime.of(2026, 11, 6, 14, 3, 27)
        .toInstant(ZoneOffset.ofHours(1)).toEpochMilli()

    @Test
    fun formatsNameAndLocal24HourTime() {
        val text = OsdText.format(OsdSettings(enabled = true, name = "Kitchen"), now, zone)
        assertEquals("Kitchen  2026-11-06 14:03:27", text)
    }

    @Test
    fun usesTheGivenTimeZone() {
        val text = OsdText.format(
            OsdSettings(enabled = true, showName = false),
            now,
            ZoneId.of("UTC")
        )
        assertEquals("2026-11-06 13:03:27", text)
    }

    @Test
    fun blankNameFallsBackToDeviceName() {
        val text = OsdText.format(
            OsdSettings(enabled = true, name = "  ", showTime = false),
            now,
            zone,
            defaultName = "Pixel 8"
        )
        assertEquals("Pixel 8", text)
    }

    @Test
    fun leavesOutEmptyPieces() {
        assertEquals(
            "2026-11-06 14:03:27",
            OsdText.format(OsdSettings(enabled = true, name = ""), now, zone)
        )
        assertEquals(
            "Garage",
            OsdText.format(OsdSettings(showTime = false, name = "Garage"), now, zone)
        )
        assertEquals(
            "",
            OsdText.format(OsdSettings(showTime = false, showName = false), now, zone)
        )
    }

    @Test
    fun timeHasFixedWidthSoTheBoxDoesNotJump() {
        val early = LocalDateTime.of(2026, 1, 2, 3, 4, 5)
            .toInstant(ZoneOffset.ofHours(1)).toEpochMilli()
        val text = OsdText.format(OsdSettings(showName = false), early, zone)
        assertEquals("2026-01-02 03:04:05", text)
    }

    @Test
    fun nameIsCutTo32Characters() {
        val name = OsdText.sanitizeName("A".repeat(40))
        assertEquals(OsdSettings.MAX_NAME_LENGTH, name.length)
    }

    @Test
    fun nameBecomesOneLine() {
        assertEquals("Front door", OsdText.sanitizeName("  Front\n\tdoor \u0000 "))
    }

    @Test
    fun cutNeverSplitsAnEmoji() {
        // 31 letters, then an emoji (two UTF-16 chars) that would straddle the limit.
        val name = OsdText.sanitizeName("B".repeat(31) + "📷" + "more")
        assertEquals("B".repeat(31), name)
        assertFalse(name.last().isHighSurrogate())
    }

    @Test
    fun textSizeFollowsTheShortSide() {
        assertEquals(38, OsdLayout.textSizePx(1920, 1080))
        // Portrait 1080p: same size as landscape, so a full line still fits the width.
        assertEquals(38, OsdLayout.textSizePx(1080, 1920))
        assertEquals(OsdLayout.MIN_TEXT_PX, OsdLayout.textSizePx(160, 160))
    }

    @Test
    fun placesTheBoxInEachCornerWithAMargin() {
        // 1000x500 frame: margin 10 px = 1 % of the width, 2 % of the height.
        val w = 1000
        val h = 500
        assertEquals(
            OsdBox(1f, 2f, 20f, 10f),
            OsdLayout.place(OsdPosition.TOP_LEFT, w, h, 200, 50)
        )
        assertEquals(
            OsdBox(79f, 2f, 20f, 10f),
            OsdLayout.place(OsdPosition.TOP_RIGHT, w, h, 200, 50)
        )
        assertEquals(
            OsdBox(1f, 88f, 20f, 10f),
            OsdLayout.place(OsdPosition.BOTTOM_LEFT, w, h, 200, 50)
        )
        assertEquals(
            OsdBox(79f, 88f, 20f, 10f),
            OsdLayout.place(OsdPosition.BOTTOM_RIGHT, w, h, 200, 50)
        )
    }

    @Test
    fun portraitBoxKeepsItsPixelShape() {
        // The same 200x50 box in a 1080x1920 frame: percentages differ per axis, pixels do not.
        val box = OsdLayout.place(OsdPosition.TOP_LEFT, 1080, 1920, 200, 50)
        assertEquals(200f, box.widthPercent * 1080 / 100f, 0.01f)
        assertEquals(50f, box.heightPercent * 1920 / 100f, 0.01f)
    }

    @Test
    fun streamConfigHasOsdOffByDefault() {
        assertFalse(StreamConfig().osd.enabled)
    }
}
