package io.github.vanowarna.afterlens.core.security

import io.github.vanowarna.afterlens.core.model.BlockedAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockedAddressesTest {
    @Test
    fun listsOnlyBlockedAddressesWithTheirUnblockTime() {
        var now = 1_000L
        val throttle = AuthThrottle(clock = { now }, maxFailures = 2, blockMillis = 60_000)
        throttle.onFailure("10.0.0.5")
        assertTrue("one failure is not a block", throttle.blockedAddresses().isEmpty())

        throttle.onFailure("10.0.0.5")
        now = 5_000
        repeat(2) { throttle.onFailure("10.0.0.7") }

        assertEquals(
            listOf(BlockedAddress("10.0.0.5", 61_000), BlockedAddress("10.0.0.7", 65_000)),
            throttle.blockedAddresses()
        )
    }

    @Test
    fun expiredBlocksAreNotListed() {
        var now = 0L
        val throttle = AuthThrottle(clock = { now }, maxFailures = 1, blockMillis = 1_000)
        throttle.onFailure("a")
        assertEquals(1, throttle.blockedAddresses().size)
        now = 1_000
        assertTrue(throttle.blockedAddresses().isEmpty())
        assertTrue(throttle.isAllowed("a"))
    }

    @Test
    fun readingTheListDoesNotChangeTheThrottle() {
        val throttle = AuthThrottle(clock = { 0L }, maxFailures = 3)
        repeat(2) { throttle.onFailure("a") }
        repeat(5) { throttle.blockedAddresses() }
        assertTrue(throttle.isAllowed("a"))
        throttle.onFailure("a")
        assertEquals(listOf("a"), throttle.blockedAddresses().map { it.address })
    }
}
