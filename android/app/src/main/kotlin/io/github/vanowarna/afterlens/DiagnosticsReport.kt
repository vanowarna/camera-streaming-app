package io.github.vanowarna.afterlens

import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.vanowarna.afterlens.core.common.Redactor
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.stream.StreamState

/**
 * A plain-text report for bug reports (P6-T03): app and phone details, camera capabilities,
 * stream state, the last crash and recent logs. Passwords are redacted; the user sees the text
 * in the share sheet before sending it anywhere.
 */
object DiagnosticsReport {

    fun build(context: Context): String {
        val app = context.applicationContext as AfterlensApplication
        val container = app.container
        val caps = container.capabilities
        val state = container.streamController.state.value
        return Redactor.redact(
            buildString {
                appendLine("Afterlens ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                appendLine("Phone: ${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                appendLine("Battery optimization off: ${isIgnoringBatteryOptimizations(context)}")
                appendLine("Notifications allowed: ${notificationsAllowed(context)}")
                appendLine()
                appendLine("Cameras:")
                caps.cameras.forEach { camera ->
                    val sizes = caps.resolutionsFor(camera.facing).joinToString { it.label }
                    appendLine("  ${camera.facing}: max ${camera.maxFps} fps; sizes $sizes")
                    if (caps.h265Available) {
                        val h265 = caps.resolutionsFor(camera.facing, VideoCodec.H265)
                        appendLine("    H.265 sizes ${h265.joinToString { it.label }}")
                    }
                }
                appendLine("Video encoders: ${caps.encoderCodecs.joinToString()}")
                appendLine()
                appendLine("Stream state: ${describe(state)}")
                container.unexpectedStopReason?.let { appendLine("Last stream stopped by: $it") }
                CrashReporter.lastCrash(context)?.let {
                    appendLine()
                    appendLine("=== Last crash ===")
                    appendLine(it)
                }
                appendLine()
                appendLine("=== Recent log ===")
                app.recentLogs.snapshot().forEach(::appendLine)
            }
        )
    }

    /** Opens the Android share sheet with the report. */
    fun share(context: Context) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Afterlens diagnostics")
            .putExtra(Intent.EXTRA_TEXT, build(context))
        context.startActivity(
            Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun describe(state: StreamState): String = when (state) {
        is StreamState.Live -> {
            val v = state.config.video
            "Live ${v.width}x${v.height}@${v.fps} ${v.bitrateBps} bps, " +
                "${state.clients.size} viewer(s), ${state.fps} fps now, " +
                "${state.recoveries} restart(s)"
        }

        is StreamState.Recovering -> "Recovering (attempt ${state.attempt}): ${state.error}"

        is StreamState.Error -> "Error: ${state.error}"

        else -> state::class.simpleName.orEmpty()
    }
}
