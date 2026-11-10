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
    fun lastReturnsTheNewestLinesOldestFirst() {
        val sink = RingBufferSink(capacity = 10, clock = { 0L })
        (1..5).forEach { sink.write(LogLevel.INFO, "T", "line $it", null) }
        assertEquals(
            listOf("line 4", "line 5"),
            sink.last(2).map { it.substringAfter("I T: ") }
        )
        assertEquals(5, sink.last(200).size)
        assertTrue(sink.last(0).isEmpty())
    }

    @Test
    fun marksWarningAndErrorLines() {
        val sink = RingBufferSink(capacity = 10, clock = { 0L })
        sink.write(LogLevel.INFO, "T", "fine", null)
        sink.write(LogLevel.WARN, "T", "careful", null)
        sink.write(LogLevel.ERROR, "T", "broken", null)
        sink.write(LogLevel.DEBUG, "T", "W E", null)
        assertEquals(
            listOf(false, true, true, false),
            sink.snapshot().map(RingBufferSink::isWarning)
        )
        assertFalse(RingBufferSink.isWarning(""))
        assertFalse(RingBufferSink.isWarning("W something"))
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
