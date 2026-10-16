package io.github.vanowarna.afterlens.core.security

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RtspRequestReaderTest {

    private fun reader(text: String) = RtspRequestReader(
        ByteArrayInputStream(text.toByteArray()),
        maxLineBytes = 64,
        maxHeaderLines = 5,
        maxBodyBytes = 16
    )

    @Test
    fun readsRequestsOneByOne() {
        val r = reader(
            "OPTIONS rtsp://h/live RTSP/1.0\r\nCSeq: 1\r\n\r\n" +
                "\r\nDESCRIBE rtsp://h/live RTSP/1.0\r\nCSeq: 2\r\n\r\n"
        )
        assertEquals("OPTIONS rtsp://h/live RTSP/1.0\nCSeq: 1\n\n", r.readRequest())
        assertEquals("DESCRIBE rtsp://h/live RTSP/1.0\nCSeq: 2\n\n", r.readRequest())
        assertNull(r.readRequest())
    }

    @Test
    fun readsASmallBody() {
        val r = reader("SET_PARAMETER x RTSP/1.0\r\nContent-Length: 4\r\n\r\nabcd")
        assertEquals("SET_PARAMETER x RTSP/1.0\nContent-Length: 4\n\nabcd", r.readRequest())
    }

    @Test(expected = RequestTooLargeException::class)
    fun rejectsLongLines() {
        reader("DESCRIBE " + "a".repeat(100) + "\r\n\r\n").readRequest()
    }

    @Test(expected = RequestTooLargeException::class)
    fun rejectsTooManyHeaders() {
        reader("DESCRIBE x RTSP/1.0\r\n" + "X-A: 1\r\n".repeat(10) + "\r\n").readRequest()
    }

    @Test(expected = RequestTooLargeException::class)
    fun rejectsHugeBodiesWithoutAllocating() {
        reader("ANNOUNCE x RTSP/1.0\r\nContent-Length: 2000000000\r\n\r\n").readRequest()
    }

    @Test(expected = java.io.IOException::class)
    fun truncatedRequestIsAnError() {
        reader("DESCRIBE x RTSP/1.0\r\nCSeq: 2\r\n").readRequest()
    }
}
