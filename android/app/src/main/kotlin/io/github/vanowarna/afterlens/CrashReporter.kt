package io.github.vanowarna.afterlens

import android.content.Context
import io.github.vanowarna.afterlens.core.common.Redactor
import io.github.vanowarna.afterlens.core.common.RingBufferSink
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Saves a redacted crash report (stack trace and the last log lines) before the app dies
 * (P6-T04). The next Diagnostics report includes it; nothing leaves the phone unless the user
 * shares it.
 */
object CrashReporter {
    private const val FILE = "last-crash.txt"

    fun install(context: Context, logs: RingBufferSink) {
        val file = File(context.filesDir, FILE)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }
                val text = buildString {
                    appendLine("Crash in thread ${thread.name} at ${System.currentTimeMillis()}")
                    appendLine(Redactor.redact(trace.toString()))
                    appendLine("--- last log lines ---")
                    logs.snapshot().takeLast(LOG_LINES).forEach(::appendLine)
                }
                file.writeText(text)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The saved report of the last crash, or null. */
    fun lastCrash(context: Context): String? =
        File(context.filesDir, FILE).takeIf { it.exists() }?.readText()

    fun clear(context: Context) {
        File(context.filesDir, FILE).delete()
    }

    private const val LOG_LINES = 100
}
