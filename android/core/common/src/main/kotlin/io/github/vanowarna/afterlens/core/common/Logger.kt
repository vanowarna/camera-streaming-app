package io.github.vanowarna.afterlens.core.common

/** Log levels, lowest to highest. */
enum class LogLevel { VERBOSE, DEBUG, INFO, WARN, ERROR }

/** Where log lines go (Logcat, ring buffer, file). Implementations live in platform modules. */
fun interface LogSink {
    fun write(level: LogLevel, tag: String, message: String, throwable: Throwable?)
}

/**
 * The project-wide logging facade (doc 11 §5).
 *
 * Every message passes through [Redactor] before it reaches a sink, so credentials never end up
 * in Logcat, files or diagnostics exports (doc 07, threat T11).
 */
object Logger {
    @Volatile
    private var sinks: List<LogSink> = emptyList()

    @Volatile
    var minLevel: LogLevel = LogLevel.DEBUG

    fun install(vararg newSinks: LogSink) {
        sinks = newSinks.toList()
    }

    fun v(tag: String, message: String) = log(LogLevel.VERBOSE, tag, message)
    fun d(tag: String, message: String) = log(LogLevel.DEBUG, tag, message)
    fun i(tag: String, message: String) = log(LogLevel.INFO, tag, message)
    fun w(tag: String, message: String, throwable: Throwable? = null) =
        log(LogLevel.WARN, tag, message, throwable)
    fun e(tag: String, message: String, throwable: Throwable? = null) =
        log(LogLevel.ERROR, tag, message, throwable)

    fun log(level: LogLevel, tag: String, message: String, throwable: Throwable? = null) {
        if (level < minLevel) return
        val safe = Redactor.redact(message)
        sinks.forEach { it.write(level, tag, safe, throwable) }
    }
}
