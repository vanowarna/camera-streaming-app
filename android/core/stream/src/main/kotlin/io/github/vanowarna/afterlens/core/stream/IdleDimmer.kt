package io.github.vanowarna.afterlens.core.stream

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * "Dim after 30 s while live" (Settings, P9): [dimmed] turns true after [timeoutMillis] without a
 * touch while the stream is live and the setting is on, and false again on the next touch, when
 * the stream ends or when the setting is turned off. The Live screen draws the dimmed layout and
 * the app lowers the window brightness; this class only keeps time.
 *
 * Thread-safe: the setters and [onUserActivity] may come from any thread.
 */
class IdleDimmer(
    private val scope: CoroutineScope,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS
) {
    private val _dimmed = MutableStateFlow(false)
    val dimmed: StateFlow<Boolean> = _dimmed.asStateFlow()

    private var enabled = false
    private var live = false
    private var timer: Job? = null

    /** Bumped on every restart, so a timer that already fired late cannot dim again. */
    private var generation = 0

    /** The Settings switch. */
    @Synchronized
    fun setEnabled(on: Boolean) {
        if (enabled == on) return
        enabled = on
        restart()
    }

    /** True while the stream is live; the timer starts at the moment it goes live. */
    @Synchronized
    fun setLive(isLive: Boolean) {
        if (live == isLive) return
        live = isLive
        restart()
    }

    /** A touch anywhere (or the app coming back to the screen): wake and start counting again. */
    @Synchronized
    fun onUserActivity() {
        restart()
    }

    /**
     * The Live screen's Dim button: dims at once while live, even when the 30 s setting is off.
     * The next touch wakes it as usual.
     */
    @Synchronized
    fun dimNow() {
        if (!live) return
        timer?.cancel()
        timer = null
        generation++
        _dimmed.value = true
    }

    private fun restart() {
        timer?.cancel()
        timer = null
        val mine = ++generation
        _dimmed.value = false
        if (!enabled || !live) return
        timer = scope.launch {
            delay(timeoutMillis)
            fire(mine)
        }
    }

    @Synchronized
    private fun fire(mine: Int) {
        if (mine == generation && enabled && live) _dimmed.value = true
    }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 30_000L
    }
}

/**
 * Burn-in protection for the dimmed screen (LiveDim: "the text moves a little every minute"):
 * the offset, in steps of a few dp, for the text after [dimmedForMillis]. It walks a fixed loop
 * of nine positions around the centre, one step per minute, so no pixel stays lit for long.
 */
object BurnInShift {
    const val STEP_MILLIS = 60_000L

    private val LOOP = listOf(
        0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1
    )

    /** (x, y), each −1, 0 or 1; multiply by the UI's step size. */
    fun offset(dimmedForMillis: Long): Pair<Int, Int> {
        val step = (dimmedForMillis.coerceAtLeast(0) / STEP_MILLIS) % LOOP.size
        return LOOP[step.toInt()]
    }
}
