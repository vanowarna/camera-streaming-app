package io.github.vanowarna.afterlens

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build

/**
 * Notices when the system killed the app mid-stream (P4-T05, doc 08 §6 step 4).
 *
 * The service marks a session as running and clears the mark on a clean stop. If the mark is
 * still there at the next launch, the stream ended without the user stopping it.
 */
class SessionRecord(private val context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    fun markRunning() {
        prefs.edit().putBoolean(KEY_RUNNING, true).putLong(KEY_SINCE, System.currentTimeMillis())
            .apply()
    }

    fun markStopped() {
        prefs.edit().putBoolean(KEY_RUNNING, false).apply()
    }

    /**
     * Call once at launch, before any stream starts. Returns a short reason if the previous
     * stream was cut off by the system, else null. Clears the mark either way.
     */
    fun takeUnexpectedStop(): String? {
        if (!prefs.getBoolean(KEY_RUNNING, false)) return null
        markStopped()
        return lastExitReason() ?: "unknown"
    }

    private fun lastExitReason(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val info = context.getSystemService(ActivityManager::class.java)
            ?.getHistoricalProcessExitReasons(context.packageName, 0, 1)
            ?.firstOrNull() ?: return null
        return when (info.reason) {
            ApplicationExitInfo.REASON_LOW_MEMORY -> "low memory"

            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> "crash"

            ApplicationExitInfo.REASON_ANR -> "not responding"

            ApplicationExitInfo.REASON_USER_REQUESTED -> "force-stopped"

            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "battery saver"

            ApplicationExitInfo.REASON_SIGNALED,
            ApplicationExitInfo.REASON_OTHER -> "killed by the system"

            else -> "code ${info.reason}"
        }
    }

    private companion object {
        const val KEY_RUNNING = "running"
        const val KEY_SINCE = "since"
    }
}
