package io.github.vanowarna.afterlens.core.security

import io.github.vanowarna.afterlens.core.common.LogSink
import io.github.vanowarna.afterlens.core.common.Logger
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
    fun defaultsBlockTenFailuresInAMinuteForFiveMinutes() {
        var now = 0L
        val throttle = AuthThrottle(clock = { now })
        repeat(9) {
            throttle.onFailure("10.0.0.9")
            now += 5_000
        }
        assertTrue(throttle.isAllowed("10.0.0.9"))
        throttle.onFailure("10.0.0.9") // 10th wrong login, 45 s after the first
        assertFalse(throttle.isAllowed("10.0.0.9"))

        now += 299_999
        assertFalse(throttle.isAllowed("10.0.0.9"))
        now += 1
        assertTrue(throttle.isAllowed("10.0.0.9"))
    }

    @Test
    fun windowSlidesInsteadOfResetting() {
        var now = 0L
        val throttle = AuthThrottle(clock = { now })
        // Five early failures expire one by one; the window never "starts over" at once.
        repeat(5) { throttle.onFailure("a") }
        now = 59_000
        repeat(4) { throttle.onFailure("a") }
        now = 60_000 // the first five are now older than 60 s
        throttle.onFailure("a")
        assertTrue(throttle.isAllowed("a"))
        repeat(5) { throttle.onFailure("a") } // 4 + 1 + 5 = 10 within the last 60 s
        assertFalse(throttle.isAllowed("a"))
    }

    @Test
    fun failuresWhileBlockedDoNotExtendTheBlock() {
        var now = 0L
        val throttle = AuthThrottle(clock = { now }, maxFailures = 2, blockMillis = 1_000)
        repeat(2) { throttle.onFailure("a") }
        now = 900
        throttle.onFailure("a")
        now = 1_000
        assertTrue(throttle.isAllowed("a"))
    }

    @Test
    fun logsTheBlockWithoutThePassword() {
        val lines = mutableListOf<String>()
        Logger.install(LogSink { _, tag, message, _ -> lines += "$tag: $message" })
        try {
            val throttle = AuthThrottle(clock = { 0L })
            repeat(10) { throttle.onFailure("192.168.1.23") }
        } finally {
            Logger.install()
        }
        assertEquals(
            listOf("AuthThrottle: Blocked 192.168.1.23 for 5 min after 10 wrong logins"),
            lines
        )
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
