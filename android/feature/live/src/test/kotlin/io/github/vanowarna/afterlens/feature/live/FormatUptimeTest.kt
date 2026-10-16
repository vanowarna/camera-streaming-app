package io.github.vanowarna.afterlens.feature.live

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUptimeTest {

    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("0:00", formatUptime(0))
        assertEquals("0:42", formatUptime(42_900))
        assertEquals("12:05", formatUptime(725_000))
    }

    @Test
    fun addsHoursAfterOneHour() {
        assertEquals("1:02:09", formatUptime(3_729_000))
    }

    @Test
    fun clampsNegativeValues() {
        assertEquals("0:00", formatUptime(-5_000))
    }
}
