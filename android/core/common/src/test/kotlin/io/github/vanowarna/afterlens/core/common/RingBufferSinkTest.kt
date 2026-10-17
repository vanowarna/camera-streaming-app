package io.github.vanowarna.afterlens.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingBufferSinkTest {

    @Test
    fun keepsOnlyTheNewestLines() {
        val sink = RingBufferSink(capacity = 3, clock = { 0L })
        (1..5).forEach { sink.write(LogLevel.INFO, "T", "line $it", null) }
        val lines = sink.snapshot()
        assertEquals(3, lines.size)
        assertTrue(lines.first().endsWith("I T: line 3"))
        assertTrue(lines.last().endsWith("I T: line 5"))
    }

    @Test
    fun redactsExceptionText() {
        val sink = RingBufferSink(capacity = 3, clock = { 0L })
        sink.write(
            LogLevel.ERROR,
            "T",
            "failed",
            IllegalStateException("rtsp://afterlens:secret-pass@10.0.0.2/live")
        )
        val line = sink.snapshot().single()
        assertFalse(line.contains("secret-pass"))
        assertTrue(line.contains("afterlens:***@"))
    }
}
