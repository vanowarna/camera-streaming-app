package io.github.vanowarna.afterlens.core.stream

/**
 * The upload rate in the Live screen's signal strip (P9 "MB/S" and its sparkline): megabits per
 * second sent to all viewers together, worked out from each viewer's "bytes sent so far" counter.
 * Feed it a reading about once a second with [add]; it keeps the last [historySize] rates.
 */
class SendRate(private val historySize: Int = DEFAULT_HISTORY) {
    private var lastBytes: Map<String, Long> = emptyMap()
    private var lastAtMillis: Long? = null
    private val history = ArrayDeque<Float>()

    /** Recent rates in Mb/s, oldest first. */
    val samples: List<Float> get() = history.toList()

    /** The newest rate in Mb/s, or null before the second reading. */
    val current: Float? get() = history.lastOrNull()

    /**
     * Adds a reading taken at [nowMillis]: [bytesById] holds the bytes sent so far per viewer id.
     * A viewer that joined since the last reading counts from zero; one that left adds nothing.
     */
    fun add(nowMillis: Long, bytesById: Map<String, Long>) {
        val previousAt = lastAtMillis
        val previous = lastBytes
        lastBytes = bytesById
        lastAtMillis = nowMillis
        if (previousAt == null || nowMillis <= previousAt) return
        val sent = bytesById.entries.sumOf { (id, bytes) ->
            (bytes - (previous[id] ?: 0L)).coerceAtLeast(0L)
        }
        val seconds = (nowMillis - previousAt) / MILLIS_PER_SECOND
        history.addLast((sent * BITS_PER_BYTE / seconds / BITS_PER_MEGABIT).toFloat())
        while (history.size > historySize) history.removeFirst()
    }

    /** Forgets everything (a new stream). */
    fun reset() {
        lastBytes = emptyMap()
        lastAtMillis = null
        history.clear()
    }

    companion object {
        /** About half a minute at one reading per second. */
        const val DEFAULT_HISTORY = 30
        private const val MILLIS_PER_SECOND = 1_000.0
        private const val BITS_PER_BYTE = 8.0
        private const val BITS_PER_MEGABIT = 1_000_000.0
    }
}
