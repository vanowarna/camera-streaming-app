package io.github.vanowarna.afterlens.core.security

import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.BlockedAddress

/**
 * Slows down password guessing (doc 07 §3, F-04): after [maxFailures] wrong logins from one
 * address within a sliding window of [windowMillis], that address is refused for [blockMillis].
 * The defaults are doc 07's: 10 failures in 60 s → 5-minute block.
 *
 * One instance is shared by every server (RTSP and HTTP), so guesses on one count for both. The
 * block is logged with the address only, never the password. Thread-safe.
 */
class AuthThrottle(
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxFailures: Int = 10,
    private val windowMillis: Long = 60_000,
    private val blockMillis: Long = 300_000,
    private val maxTrackedAddresses: Int = 256
) {
    /** Times of the recent wrong logins (oldest first) and the end of the current block. */
    private class Entry(val failures: ArrayDeque<Long> = ArrayDeque(), var blockedUntil: Long = 0)

    private val entries = LinkedHashMap<String, Entry>()

    /** True if [address] may try to log in now. */
    @Synchronized
    fun isAllowed(address: String): Boolean {
        val entry = entries[address] ?: return true
        return clock() >= entry.blockedUntil
    }

    @Synchronized
    fun onFailure(address: String) {
        val now = clock()
        val entry = entries.getOrPut(address) {
            if (entries.size >= maxTrackedAddresses) entries.remove(entries.keys.first())
            Entry()
        }
        // A blocked address is refused before its password is checked; don't extend the block.
        if (now < entry.blockedUntil) return
        while (entry.failures.isNotEmpty() && now - entry.failures.first() >= windowMillis) {
            entry.failures.removeFirst()
        }
        entry.failures.addLast(now)
        if (entry.failures.size >= maxFailures) {
            entry.blockedUntil = now + blockMillis
            entry.failures.clear()
            Logger.w(
                TAG,
                "Blocked $address for ${blockMillis / 60_000} min after $maxFailures wrong logins"
            )
        }
    }

    @Synchronized
    fun onSuccess(address: String) {
        entries.remove(address)
    }

    /**
     * The addresses refused right now, with the time each block ends (soonest first), for the
     * Viewers sheet. Read-only: a copy, so it never changes the throttle's state.
     */
    @Synchronized
    fun blockedAddresses(): List<BlockedAddress> {
        val now = clock()
        return entries
            .filter { (_, entry) -> now < entry.blockedUntil }
            .map { (address, entry) -> BlockedAddress(address, entry.blockedUntil) }
            .sortedBy { it.blockedUntilMillis }
    }

    private companion object {
        const val TAG = "AuthThrottle"
    }
}
