package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.VideoConfig
import java.util.Locale

/**
 * Short technical labels shared by the notification, the tile and the dimmed screen (P9):
 * "01:24:07" and "1080p30". Words around them ("2 watching") come from resources.
 */
object LiveSummary {
    private const val SECONDS_PER_HOUR = 3_600L
    private const val SECONDS_PER_MINUTE = 60L

    /** "00:00:42", "01:24:07", "26:03:10": always hours, minutes and seconds. */
    fun timer(elapsedMillis: Long): String {
        val total = (elapsedMillis / 1_000).coerceAtLeast(0)
        return String.format(
            Locale.US,
            "%02d:%02d:%02d",
            total / SECONDS_PER_HOUR,
            (total % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE,
            total % SECONDS_PER_MINUTE
        )
    }

    /** "1080p30" (the short side, so a portrait stream reads the same). */
    fun videoLabel(video: VideoConfig): String = "${minOf(video.width, video.height)}p${video.fps}"
}

/**
 * Limits how often the ongoing notification is re-posted (P9): Android rate-limits apps that
 * update notifications too often, and the live state changes every second (frame rate). A new
 * text is posted at once when the kind of state changes (Starting → Live), otherwise at most
 * every [minIntervalMillis].
 */
class NotificationThrottle(private val minIntervalMillis: Long = DEFAULT_INTERVAL_MILLIS) {
    private var lastKey: Any? = null
    private var lastText: String? = null
    private var lastAtMillis = Long.MIN_VALUE

    /** True if [text] for a state of kind [key] should be posted at [nowMillis]; then remembers it. */
    fun shouldPost(key: Any, text: String, nowMillis: Long): Boolean {
        val post = when {
            key != lastKey -> true
            text == lastText -> false
            else -> nowMillis - lastAtMillis >= minIntervalMillis
        }
        if (post) {
            lastKey = key
            lastText = text
            lastAtMillis = nowMillis
        }
        return post
    }

    companion object {
        const val DEFAULT_INTERVAL_MILLIS = 5_000L
    }
}
