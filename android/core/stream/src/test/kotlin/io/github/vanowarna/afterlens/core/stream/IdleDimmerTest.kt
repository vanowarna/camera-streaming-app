package io.github.vanowarna.afterlens.core.stream

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IdleDimmerTest {

    private fun TestScope.dimmer(): IdleDimmer = IdleDimmer(backgroundScope, timeoutMillis = 30_000)

    private fun TestScope.wait(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun dimsAfterThirtySecondsWithoutATouchWhileLive() = runTest {
        val dimmer = dimmer()
        dimmer.setEnabled(true)
        dimmer.setLive(true)
        wait(29_999)
        assertFalse(dimmer.dimmed.value)
        wait(1)
        assertTrue(dimmer.dimmed.value)
    }

    @Test
    fun aTouchWakesAndRestartsTheTimer() = runTest {
        val dimmer = dimmer()
        dimmer.setEnabled(true)
        dimmer.setLive(true)
        wait(30_000)
        assertTrue(dimmer.dimmed.value)

        dimmer.onUserActivity()
        assertFalse(dimmer.dimmed.value)
        wait(20_000)
        dimmer.onUserActivity()
        wait(20_000)
        assertFalse("the second touch restarted the count", dimmer.dimmed.value)
        wait(10_000)
        assertTrue(dimmer.dimmed.value)
    }

    @Test
    fun neverDimsWhenOffOrNotLive() = runTest {
        val off = dimmer()
        off.setLive(true)
        wait(120_000)
        assertFalse(off.dimmed.value)

        val idle = dimmer()
        idle.setEnabled(true)
        wait(120_000)
        assertFalse(idle.dimmed.value)
    }

    @Test
    fun stoppingTheStreamOrTheSettingWakesTheScreen() = runTest {
        val dimmer = dimmer()
        dimmer.setEnabled(true)
        dimmer.setLive(true)
        wait(30_000)
        assertTrue(dimmer.dimmed.value)
        dimmer.setLive(false)
        assertFalse(dimmer.dimmed.value)
        wait(60_000)
        assertFalse(dimmer.dimmed.value)

        dimmer.setLive(true)
        wait(30_000)
        assertTrue(dimmer.dimmed.value)
        dimmer.setEnabled(false)
        assertFalse(dimmer.dimmed.value)
        wait(60_000)
        assertFalse(dimmer.dimmed.value)
    }

    @Test
    fun theDimButtonDimsAtOnceWhileLiveEvenWithTheSettingOff() = runTest {
        val dimmer = dimmer()
        dimmer.dimNow()
        assertFalse("not live: nothing to dim", dimmer.dimmed.value)

        dimmer.setLive(true)
        dimmer.dimNow()
        assertTrue(dimmer.dimmed.value)
        wait(120_000)
        assertTrue("stays dimmed until a touch", dimmer.dimmed.value)
        dimmer.onUserActivity()
        assertFalse(dimmer.dimmed.value)
        wait(120_000)
        assertFalse("the setting is off, so no timer dims it again", dimmer.dimmed.value)
    }
}
