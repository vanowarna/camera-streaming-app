package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.StreamConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepAliveTrackerTest {

    private val starting = StreamState.Starting(StreamConfig(), VideoSourceKind.CAMERA)
    private val live = StreamState.Live(
        config = StreamConfig(),
        source = VideoSourceKind.CAMERA,
        endpoints = emptyList(),
        clients = emptyList(),
        startedAtMillis = 0
    )

    @Test
    fun earlyIdleWithinGraceKeepsRunning() {
        val tracker = KeepAliveTracker(startedAtMillis = 1_000, startGraceMillis = 5_000)
        assertTrue(tracker.shouldKeepRunning(StreamState.Idle, nowMillis = 1_500))
    }

    @Test
    fun idleAfterGraceWithoutStreamEnds() {
        val tracker = KeepAliveTracker(startedAtMillis = 1_000, startGraceMillis = 5_000)
        assertFalse(tracker.shouldKeepRunning(StreamState.Idle, nowMillis = 6_000))
    }

    @Test
    fun activeStatesKeepRunningPastGrace() {
        val tracker = KeepAliveTracker(startedAtMillis = 0, startGraceMillis = 5_000)
        assertTrue(tracker.shouldKeepRunning(starting, nowMillis = 100))
        assertTrue(tracker.shouldKeepRunning(live, nowMillis = 3_600_000))
    }

    @Test
    fun endsOnceTheStreamStopsOrFails() {
        val tracker = KeepAliveTracker(startedAtMillis = 0, startGraceMillis = 5_000)
        tracker.shouldKeepRunning(live, nowMillis = 100)
        assertFalse(tracker.shouldKeepRunning(StreamState.Stopping, nowMillis = 200))

        val failing = KeepAliveTracker(startedAtMillis = 0, startGraceMillis = 5_000)
        failing.shouldKeepRunning(starting, nowMillis = 100)
        val error = StreamState.Error(StreamError(StreamErrorCode.CAM_UNAVAILABLE))
        assertFalse(failing.shouldKeepRunning(error, nowMillis = 200))
    }
}
