package io.github.vanowarna.afterlens.core.common

import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Keeps the last [capacity] log lines in memory for the Diagnostics report (P6-T03). Messages
 * arrive already redacted by [Logger]; exception text is redacted here too.
 */
class RingBufferSink(
    private val capacity: Int = 500,
    private val clock: () -> Long = System::currentTimeMillis
) : LogSink {
    private val lines = ArrayDeque<String>(capacity)
    private val time = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Synchronized
    override fun write(level: LogLevel, tag: String, message: String, throwable: Throwable?) {
        val error = throwable?.let { " | ${Redactor.redact(it.toString())}" }.orEmpty()
        add("${time.format(Date(clock()))} ${level.name.first()} $tag: $message$error")
    }

    @Synchronized
    private fun add(line: String) {
        if (lines.size == capacity) lines.removeFirst()
        lines.addLast(line)
    }

    /** Oldest first. */
    @Synchronized
    fun snapshot(): List<String> = lines.toList()

    /** The newest [count] lines (fewer if the buffer holds fewer), oldest first. */
    @Synchronized
    fun last(count: Int): List<String> = lines.toList().takeLast(count.coerceAtLeast(0))

    companion object {
        /** The level letters of [LogLevel.WARN] and [LogLevel.ERROR] in a buffered line. */
        private val WARNING_LEVELS = setOf("W", "E")

        /**
         * True for a buffered line ("11-10 14:08:20.123 W AuthThrottle: ...") logged at WARN or
         * ERROR, so the Diagnostics log can show it in amber. Other text is never a warning.
         */
        fun isWarning(line: String): Boolean =
            line.split(' ', limit = 4).getOrNull(2) in WARNING_LEVELS
    }
}
