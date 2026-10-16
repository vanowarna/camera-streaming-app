package io.github.vanowarna.afterlens.core.security

import java.io.IOException
import java.io.InputStream

/** A request broke a size limit; the server closes the connection. */
class RequestTooLargeException(message: String) : IOException(message)

/**
 * Reads one RTSP request (request line, headers, optional body) with hard size limits, so a
 * hostile client on the network can't make the phone allocate unbounded memory (doc 07 §6,
 * P5-T05). The original server read lines and bodies of any size.
 *
 * Returns null when the client closed the connection before sending anything.
 */
class RtspRequestReader(
    private val input: InputStream,
    private val maxLineBytes: Int = 4_096,
    private val maxHeaderLines: Int = 64,
    private val maxBodyBytes: Int = 8_192
) {
    fun readRequest(): String? {
        val text = StringBuilder()
        var lines = 0
        while (true) {
            val line = readLine() ?: return if (lines == 0) null else throw IOException("Truncated")
            // Clients may send blank keep-alive lines between requests: skip those.
            if (lines == 0 && line.isEmpty()) continue
            lines++
            if (lines >
                maxHeaderLines
            ) {
                throw RequestTooLargeException("More than $maxHeaderLines lines")
            }
            text.append(line).append('\n')
            if (line.isEmpty()) break
        }
        val contentLength = CONTENT_LENGTH.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0
        if (contentLength > maxBodyBytes) {
            throw RequestTooLargeException("Body of $contentLength bytes")
        }
        if (contentLength > 0) text.append(String(readExactly(contentLength.toInt())))
        return text.toString()
    }

    /** One line without its CR LF, or null at end of stream. */
    private fun readLine(): String? {
        val bytes = java.io.ByteArrayOutputStream()
        var value = input.read()
        if (value == -1) return null
        while (value != -1 && value != '\n'.code) {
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
        return String(raw, 0, end, Charsets.UTF_8)
    }

    private fun readExactly(size: Int): ByteArray {
        val data = ByteArray(size)
        var read = 0
        while (read < size) {
            val n = input.read(data, read, size - read)
            if (n == -1) throw IOException("End of stream in body")
            read += n
        }
        return data
    }

    private companion object {
        val CONTENT_LENGTH = Regex("(?im)^Content-Length:\\s*(\\d+)\\s*$")
    }
}
