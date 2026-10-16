package io.github.vanowarna.afterlens.core.security

import java.security.SecureRandom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialsAndThrottleTest {

    @Test
    fun generatedPasswordsAreLongUnambiguousAndDifferent() {
        val random = SecureRandom()
        val a = Credentials.generate(random)
        val b = Credentials.generate(random)
        assertEquals("afterlens", a.username)
        assertTrue(a.password.matches(Regex("[a-z2-9]{4}(-[a-z2-9]{4}){3}")))
        assertFalse(a.password.any { it in "01ilo" })
        assertNotEquals(a.password, b.password)
    }

    @Test
    fun toStringHidesThePassword() {
        val text = Credentials("afterlens", "secret-pass").toString()
        assertFalse(text.contains("secret-pass"))
    }

    @Test
    fun blocksAnAddressAfterRepeatedFailures() {
        var now = 0L
        val throttle = AuthThrottle(clock = { now }, maxFailures = 3, blockMillis = 60_000)
        repeat(2) { throttle.onFailure("10.0.0.9") }
        assertTrue(throttle.isAllowed("10.0.0.9"))
        throttle.onFailure("10.0.0.9")
        assertFalse(throttle.isAllowed("10.0.0.9"))
        assertTrue(throttle.isAllowed("10.0.0.10"))

        now += 60_000
        assertTrue(throttle.isAllowed("10.0.0.9"))
    }

    @Test
    fun failuresOutsideTheWindowDoNotAddUp() {
        var now = 0L
        val throttle = AuthThrottle(clock = { now }, maxFailures = 3, windowMillis = 1_000)
        throttle.onFailure("a")
        throttle.onFailure("a")
        now += 2_000
        throttle.onFailure("a")
        assertTrue(throttle.isAllowed("a"))
    }

    @Test
    fun successClearsFailures() {
        val throttle = AuthThrottle(clock = { 0L }, maxFailures = 2)
        throttle.onFailure("a")
        throttle.onSuccess("a")
        throttle.onFailure("a")
        assertTrue(throttle.isAllowed("a"))
    }
}
