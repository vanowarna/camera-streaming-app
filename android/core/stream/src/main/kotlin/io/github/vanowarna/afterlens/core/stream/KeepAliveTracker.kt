package io.github.vanowarna.afterlens.core.stream

/**
 * Decides when the foreground service (P4) may end, from the stream states it observes.
 *
 * The service starts a moment before the controller leaves Idle (the start command is queued), so
 * an early Idle must not end it. It ends once a stream that was active is over, or if no stream
 * became active within [startGraceMillis].
 */
class KeepAliveTracker(
    private val startedAtMillis: Long,
    private val startGraceMillis: Long = DEFAULT_START_GRACE_MILLIS
) {
    private var seenActive = false

    /** True while the service must keep running for [state] at time [nowMillis]. */
    fun shouldKeepRunning(state: StreamState, nowMillis: Long): Boolean {
        if (state.isActive) {
            seenActive = true
            return true
        }
        if (seenActive) return false
        return nowMillis - startedAtMillis < startGraceMillis
    }

    companion object {
        const val DEFAULT_START_GRACE_MILLIS = 15_000L
    }
}

/** Starting, Live or Recovering: a stream is running or will be restarted. */
val StreamState.isActive: Boolean
    get() = this is StreamState.Starting || this is StreamState.Live ||
        this is StreamState.Recovering
