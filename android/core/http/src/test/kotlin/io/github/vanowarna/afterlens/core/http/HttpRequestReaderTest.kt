package io.github.vanowarna.afterlens.core.http

import io.github.vanowarna.afterlens.core.security.RequestTooLargeException
import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HttpRequestReaderTest {

    private fun read(text: String): HttpRequest? =
        HttpRequestReader(ByteArrayInputStream(text.toByteArray(Charsets.ISO_8859_1))).readRequest()

    @Test
    fun parsesRequestLineHeadersAndQuery() {
        val request = read(
            "\r\nGET /snapshot.jpg?t=1 HTTP/1.1\r\nHost: cam\r\nAuthorization: Digest a=1\r\n" +
                "authorization: Digest second\r\n\r\n"
        )!!
        assertEquals("GET", request.method)
        assertEquals("/snapshot.jpg?t=1", request.target)
        assertEquals("/snapshot.jpg", request.path)
        assertEquals("cam", request.header("HOST"))
        // The first Authorization header wins.
        assertEquals("Digest a=1", request.header("Authorization"))
    }

    @Test
    fun closedBeforeAnyByteIsNull() {
        assertNull(read(""))
    }

    @Test(expected = RequestTooLargeException::class)
    fun rejectsLongRequestLine() {
        read("GET /${"a".repeat(2_100)} HTTP/1.1\r\n\r\n")
    }

    @Test(expected = RequestTooLargeException::class)
    fun rejectsTooManyHeaders() {
        read("GET / HTTP/1.1\r\n" + (1..33).joinToString("") { "X-H$it: v\r\n" } + "\r\n")
    }

    @Test(expected = RequestTooLargeException::class)
    fun rejectsHeadOver8KiB() {
        read(
            "GET / HTTP/1.1\r\n" + (1..5).joinToString("") { "X-H$it: ${"v".repeat(1_900)}\r\n" } +
                "\r\n"
        )
    }

    @Test(expected = MalformedRequestException::class)
    fun rejectsNonHttpRequestLine() {
        read("DESCRIBE rtsp://cam/live RTSP/1.0\r\n\r\n")
    }

    @Test(expected = MalformedRequestException::class)
    fun rejectsFoldedHeaders() {
        read("GET / HTTP/1.1\r\nX-A: 1\r\n  continued\r\n\r\n")
    }
}
