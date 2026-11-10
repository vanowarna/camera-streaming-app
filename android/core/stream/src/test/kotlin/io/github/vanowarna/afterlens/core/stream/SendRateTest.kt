package io.github.vanowarna.afterlens.core.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SendRateTest {

    @Test
    fun firstReadingHasNoRate() {
        val rate = SendRate()
        rate.add(1_000, mapOf("a" to 500_000L))
        assertNull(rate.current)
        assertTrue(rate.samples.isEmpty())
    }

    @Test
    fun sumsEveryViewerInMegabitsPerSecond() {
        val rate = SendRate()
        rate.add(0, mapOf("a" to 0L, "b" to 0L))
        // 750 000 bytes each in one second = 6 Mb/s each, 12 Mb/s together.
        rate.add(1_000, mapOf("a" to 750_000L, "b" to 750_000L))
        assertEquals(12f, rate.current!!, 0.001f)
    }

    @Test
    fun aNewViewerCountsFromZeroAndALeavingOneAddsNothing() {
        val rate = SendRate()
        rate.add(0, mapOf("a" to 1_000_000L))
        rate.add(2_000, mapOf("b" to 250_000L))
        // Only b's 250 000 bytes over 2 s = 1 Mb/s.
        assertEquals(1f, rate.current!!, 0.001f)
    }

    @Test
    fun keepsOnlyTheNewestSamples() {
        val rate = SendRate(historySize = 3)
        repeat(6) { i -> rate.add(i * 1_000L, mapOf("a" to i * 125_000L)) }
        assertEquals(listOf(1f, 1f, 1f), rate.samples)
    }

    @Test
    fun resetForgetsTheHistory() {
        val rate = SendRate()
        rate.add(0, mapOf("a" to 0L))
        rate.add(1_000, mapOf("a" to 125_000L))
        rate.reset()
        rate.add(2_000, mapOf("a" to 250_000L))
        assertNull(rate.current)
    }
}
