package io.github.vanowarna.afterlens.core.security

/**
 * Slows down password guessing (doc 07 §3): after [maxFailures] wrong logins from one address
 * within [windowMillis], that address is refused for [blockMillis]. Thread-safe.
 */
class AuthThrottle(
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxFailures: Int = 5,
    private val windowMillis: Long = 60_000,
    private val blockMillis: Long = 60_000,
    private val maxTrackedAddresses: Int = 256
) {
    private class Entry(var windowStart: Long, var failures: Int, var blockedUntil: Long)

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
            Entry(now, 0, 0)
        }
        if (now - entry.windowStart > windowMillis) {
            entry.windowStart = now
            entry.failures = 0
        }
        entry.failures++
        if (entry.failures >= maxFailures) {
            entry.blockedUntil = now + blockMillis
            entry.failures = 0
            entry.windowStart = now
        }
    }

    @Synchronized
    fun onSuccess(address: String) {
        entries.remove(address)
    }
}
