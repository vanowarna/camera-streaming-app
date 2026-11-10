package io.github.vanowarna.afterlens.core.model

import java.util.Locale

/**
 * One viewer of the live stream, for the clients list (F-15).
 *
 * @param id stable while the viewer stays connected; pass it to the engine to disconnect them.
 * @param address the viewer's IP address.
 * @param protocol [RTSP_TCP], [RTSP_UDP] or [HTTP].
 * @param connectedAtMillis wall-clock time the viewer started watching.
 * @param bytesSent media bytes sent to this viewer so far.
 */
data class ViewerInfo(
    val id: String,
    val address: String,
    val protocol: String,
    val connectedAtMillis: Long,
    val bytesSent: Long
) {
    companion object {
        const val RTSP_TCP = "RTSP/TCP"
        const val RTSP_UDP = "RTSP/UDP"
        const val HTTP = "HTTP"
    }
}

/** "512 B", "12.5 KB", "4.5 MB", "1.50 GB" (1 KB = 1024 bytes). */
fun formatDataSize(bytes: Long): String {
    val value = bytes.coerceAtLeast(0)
    return when {
        value < KIB -> "$value B"

        value < KIB * KIB -> String.format(Locale.US, "%.1f KB", value / KIB.toDouble())

        value < KIB * KIB * KIB ->
            String.format(Locale.US, "%.1f MB", value / (KIB * KIB).toDouble())

        else -> String.format(Locale.US, "%.2f GB", value / (KIB * KIB * KIB).toDouble())
    }
}

private const val KIB = 1024L

/**
 * An address refused after too many wrong logins (doc 07 §3 lockout), for the Viewers sheet.
 * [blockedUntilMillis] is wall-clock time; the address may try again from then.
 */
data class BlockedAddress(val address: String, val blockedUntilMillis: Long)
