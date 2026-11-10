package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.VideoConfig
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class P9HelpersTest {

    @Test
    fun sixMegabitsIsAbout2Point7GigabytesAnHour() {
        val gb = DataUse.estimatedGigabytesPerHour(6_000_000)
        assertEquals(2.7, gb, 0.0001)
        assertEquals("2.7 GB", DataUse.format(gb))
    }

    @Test
    fun audioAddsItsBitrateOnlyWhenOn() {
        val video = VideoConfig(1920, 1080, 30, 6_000_000, 2)
        val off = DataUse.estimatedGigabytesPerHour(video, audio = false)
        val on = DataUse.estimatedGigabytesPerHour(video, audio = true)
        assertEquals(2.7, off, 0.0001)
        // 64 kb/s for an hour is 28.8 MB.
        assertEquals(0.0288, on - off, 0.0001)
    }

    @Test
    fun formatsSmallAndLargeAmounts() {
        assertEquals("450 MB", DataUse.format(DataUse.estimatedGigabytesPerHour(1_000_000)))
        assertEquals("40 MB", DataUse.format(0.044))
        assertEquals("0 MB", DataUse.format(0.0))
        assertEquals("1.0 GB", DataUse.format(0.998))
        assertEquals("9.9 GB", DataUse.format(9.94))
        assertEquals("10 GB", DataUse.format(9.96))
        assertEquals("23 GB", DataUse.format(DataUse.estimatedGigabytesPerHour(50_000_000)))
        assertEquals("2,7 GB", DataUse.format(2.7, Locale.GERMANY))
    }

    @Test
    fun presetsGiveSensibleEstimates() {
        QualityPreset.entries.forEach {
            val gb = DataUse.estimatedGigabytesPerHour(it.video, audio = false)
            assertTrue("${it.name}: $gb", gb > 0.0 && gb < 25.0)
        }
    }

    @Test
    fun timerAlwaysShowsHoursMinutesSeconds() {
        assertEquals("00:00:00", LiveSummary.timer(-5))
        assertEquals("00:00:42", LiveSummary.timer(42_999))
        assertEquals("01:24:07", LiveSummary.timer((3_600 + 24 * 60 + 7) * 1_000L))
        assertEquals("26:03:10", LiveSummary.timer((26 * 3_600 + 3 * 60 + 10) * 1_000L))
    }

    @Test
    fun videoLabelUsesTheShortSide() {
        assertEquals("1080p30", LiveSummary.videoLabel(VideoConfig(1920, 1080, 30, 6_000_000, 2)))
        assertEquals("720p15", LiveSummary.videoLabel(VideoConfig(720, 1280, 15, 2_000_000, 2)))
    }

    @Test
    fun notificationIsPostedAtMostEveryFiveSecondsUnlessTheStateKindChanges() {
        val throttle = NotificationThrottle()
        assertTrue(throttle.shouldPost("Starting", "Starting", 0))
        assertTrue("kind changed", throttle.shouldPost("Live", "00:00:01", 1_000))
        assertFalse("too soon", throttle.shouldPost("Live", "00:00:02", 2_000))
        assertFalse("too soon", throttle.shouldPost("Live", "00:00:05", 5_999))
        assertTrue(throttle.shouldPost("Live", "00:00:06", 6_000))
        assertFalse("same text", throttle.shouldPost("Live", "00:00:06", 20_000))
        assertTrue("kind changed", throttle.shouldPost("Recovering", "Reconnecting", 20_001))
    }

    @Test
    fun burnInShiftMovesOncePerMinuteAndLoops() {
        assertEquals(0 to 0, BurnInShift.offset(0))
        assertEquals(0 to 0, BurnInShift.offset(59_999))
        assertEquals(1 to 0, BurnInShift.offset(60_000))
        assertEquals(0 to 0, BurnInShift.offset(9 * 60_000L))
        val seen = (0 until 9).map { BurnInShift.offset(it * 60_000L) }.toSet()
        assertEquals(9, seen.size)
    }
}
