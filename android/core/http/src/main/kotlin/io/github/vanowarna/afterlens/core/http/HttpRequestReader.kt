package io.github.vanowarna.afterlens.core.http

import io.github.vanowarna.afterlens.core.security.RequestTooLargeException
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** The head of one HTTP request. Header names are stored in lower case. */
data class HttpRequest(
    val method: String,
    /** The request target as sent, e.g. `/snapshot.jpg?t=1`. */
    val target: String,
    val headers: Map<String, String>
) {
    /** [target] without its query string. */
    val path: String get() = target.substringBefore('?')

    fun header(name: String): String? = headers[name.lowercase()]
}

/** The request is not valid HTTP/1.x; the server answers 400 and closes the connection. */
class MalformedRequestException(message: String) : IOException(message)

/**
 * Reads one HTTP/1.x request head (request line and headers) with hard limits, like
 * `RtspRequestReader` does for RTSP (doc 07 T4: request line ≤ 2 KB, head ≤ 8 KB, ≤ 32
 * headers). Bodies are never read: the server only serves GET.
 *
 * Throws [RequestTooLargeException] when a limit is broken and [MalformedRequestException] for
 * text that is not HTTP. Returns null when the client closed the connection before sending
 * anything. The caller enforces the time limit (socket timeout plus the server's deadline).
 */
class HttpRequestReader(
    private val input: InputStream,
    private val maxRequestLineBytes: Int = 2_048,
    private val maxHeadBytes: Int = 8_192,
    private val maxHeaders: Int = 32
) {
    private var headBytes = 0

    fun readRequest(): HttpRequest? {
        var requestLine = readLine(maxRequestLineBytes) ?: return null
        // RFC 9112 §2.2: a server should ignore empty lines before the request line.
        while (requestLine.isEmpty()) {
            requestLine = readLine(maxRequestLineBytes) ?: return null
        }
        val parts = requestLine.split(' ')
        if (parts.size != 3 || parts.any { it.isEmpty() } || !parts[2].startsWith("HTTP/1.")) {
            throw MalformedRequestException("Bad request line")
        }
        val headers = mutableMapOf<String, String>()
        var count = 0
        while (true) {
            val line = readLine(maxHeadBytes) ?: throw IOException("Truncated request")
            if (line.isEmpty()) break
            if (++count >
                maxHeaders
            ) {
                throw RequestTooLargeException("More than $maxHeaders headers")
            }
            val colon = line.indexOf(':')
            // Folded (indented) header lines are obsolete and a classic smuggling trick.
            if (colon <= 0 || line[0].isWhitespace()) {
                throw MalformedRequestException("Bad header line")
            }
            val name = line.substring(0, colon).trim().lowercase()
            // Keep the first value: a repeated Authorization header must not override it.
            headers.putIfAbsent(name, line.substring(colon + 1).trim())
        }
        return HttpRequest(parts[0], parts[1], headers)
    }

    /** One line without its CR LF, or null at the end of the stream before any byte. */
    private fun readLine(maxLineBytes: Int): String? {
        val bytes = ByteArrayOutputStream()
        var value = input.read()
        if (value == -1) return null
        while (value != '\n'.code) {
            if (value == -1) throw IOException("Truncated request")
            headBytes++
            if (headBytes > maxHeadBytes) throw RequestTooLargeException("Head too large")
            if (bytes.size() >= maxLineBytes) throw RequestTooLargeException("Line too long")
            bytes.write(value)
            value = input.read()
        }
        val raw = bytes.toByteArray()
        val end = if (raw.isNotEmpty() &&
            raw.last() == '\r'.code.toByte()
        ) {
            raw.size - 1
        } else {
            raw.size
        }
        return String(raw, 0, end, Charsets.ISO_8859_1)
    }
}
