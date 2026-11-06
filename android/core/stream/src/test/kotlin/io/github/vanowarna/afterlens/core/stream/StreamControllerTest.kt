package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.OsdPosition
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.ServerConfig
import io.github.vanowarna.afterlens.core.model.StreamConfig
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StreamControllerTest {

    private val config = StreamConfig(video = QualityPreset.LOW.video)

    private class FakeEngine(var nextResult: StartResult = StartResult.Started(listOf(URL))) :
        StreamEngine {
        var startCalls = 0
        var stopCalls = 0
        var onEvent: ((EngineEvent) -> Unit)? = null
        var throwOnStart: Exception? = null

        override fun start(
            config: StreamConfig,
            source: VideoSourceKind,
            onEvent: (EngineEvent) -> Unit
        ): StartResult {
            startCalls++
            this.onEvent = onEvent
            throwOnStart?.let { throw it }
            return nextResult
        }

        override fun stop() {
            stopCalls++
        }

        var nextFacing: CameraFacing? = CameraFacing.FRONT
        var switchCalls = 0

        override fun switchCamera(): CameraFacing? {
            switchCalls++
            return nextFacing
        }

        var endpointsNow = listOf(URL)

        override fun currentEndpoints(config: StreamConfig): List<String> = endpointsNow

        val appliedControls = mutableListOf<CameraControlSettings>()

        override fun applyControls(settings: CameraControlSettings) {
            appliedControls += settings
        }

        val appliedOsd = mutableListOf<OsdSettings>()

        override fun applyOsd(settings: OsdSettings) {
            appliedOsd += settings
        }
    }

    private fun TestScope.controller(engine: StreamEngine) = StreamController(
        engine = engine,
        scope = backgroundScope,
        worker = StandardTestDispatcher(testScheduler),
        clock = { 1_000L }
    )

    /** A controller on virtual time, for the watchdog tests. */
    private fun TestScope.timedController(engine: StreamEngine) = StreamController(
        engine = engine,
        scope = backgroundScope,
        worker = StandardTestDispatcher(testScheduler),
        clock = { testScheduler.currentTime },
        recovery = RecoveryPolicy(
            backoffMillis = listOf(1_000, 2_000),
            healthyAfterMillis = 60_000,
            stallAfterMillis = 15_000,
            checkEveryMillis = 5_000
        )
    )

    @Test
    fun startsInIdle() = runTest {
        assertEquals(StreamState.Idle, controller(FakeEngine()).state.value)
    }

    @Test
    fun successfulStartGoesLiveWithEndpoints() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)

        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        val state = controller.state.value as StreamState.Live
        assertEquals(listOf(URL), state.endpoints)
        assertEquals(VideoSourceKind.SYNTHETIC, state.source)
        assertEquals(1_000L, state.startedAtMillis)
        assertEquals(1, engine.startCalls)
    }

    @Test
    fun failedStartGoesToErrorAndReleasesEngine() = runTest {
        val error = StreamError(StreamErrorCode.NET_PORT_IN_USE, "8554")
        val engine = FakeEngine(StartResult.Failed(error))
        val controller = controller(engine)

        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        assertEquals(StreamState.Error(error), controller.state.value)
        assertEquals(1, engine.stopCalls)
    }

    @Test
    fun engineExceptionBecomesUnknownError() = runTest {
        val engine = FakeEngine().apply { throwOnStart = IllegalStateException("boom") }
        val controller = controller(engine)

        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        val state = controller.state.value as StreamState.Error
        assertEquals(StreamErrorCode.UNKNOWN, state.error.code)
    }

    @Test
    fun invalidConfigNeverReachesEngine() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)

        controller.start(
            config.copy(server = ServerConfig(rtspPort = 80)),
            VideoSourceKind.SYNTHETIC
        )
        runCurrent()

        val state = controller.state.value as StreamState.Error
        assertEquals(StreamErrorCode.CONFIG_INVALID, state.error.code)
        assertEquals(0, engine.startCalls)
    }

    @Test
    fun stopFromLiveReturnsToIdle() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        controller.stop()
        runCurrent()

        assertEquals(StreamState.Idle, controller.state.value)
        assertEquals(1, engine.stopCalls)
    }

    @Test
    fun secondStartWhileLiveIsIgnored() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.SYNTHETIC)
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        assertEquals(1, engine.startCalls)
        assertTrue(controller.state.value is StreamState.Live)
    }

    @Test
    fun stopFromErrorClearsError() = runTest {
        val controller =
            controller(FakeEngine(StartResult.Failed(StreamError(StreamErrorCode.UNKNOWN))))
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        controller.stop()
        runCurrent()

        assertEquals(StreamState.Idle, controller.state.value)
    }

    @Test
    fun clientsAreTrackedWhileLive() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        engine.onEvent!!(EngineEvent.ClientConnected("192.168.1.20"))
        engine.onEvent!!(EngineEvent.ClientConnected("192.168.1.21"))
        engine.onEvent!!(EngineEvent.ClientDisconnected("192.168.1.20"))
        runCurrent()

        val live = controller.state.value as StreamState.Live
        assertEquals(listOf("192.168.1.21"), live.clients.map { it.address })
    }

    @Test
    fun unrecoverableFailureWhileLiveGoesToError() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        val error = StreamError(StreamErrorCode.ENC_UNSUPPORTED_CONFIG, "codec gone")
        engine.onEvent!!(EngineEvent.Failed(error))
        runCurrent()

        assertEquals(StreamState.Error(error), controller.state.value)
        assertEquals(1, engine.stopCalls)
    }

    @Test
    fun canRestartAfterError() = runTest {
        val engine = FakeEngine(StartResult.Failed(StreamError(StreamErrorCode.UNKNOWN)))
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        engine.nextResult = StartResult.Started(listOf(URL))
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        assertTrue(controller.state.value is StreamState.Live)
        assertEquals(2, engine.startCalls)
    }

    @Test
    fun switchCameraUpdatesTheLiveConfig() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        controller.switchCamera()
        runCurrent()

        val live = controller.state.value as StreamState.Live
        assertEquals(CameraFacing.FRONT, live.config.camera)
        assertEquals(1, engine.switchCalls)
    }

    @Test
    fun switchCameraIsIgnoredForTheTestPatternAndWhenIdle() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.switchCamera()
        runCurrent()
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()
        controller.switchCamera()
        runCurrent()

        assertEquals(0, engine.switchCalls)
        assertEquals(CameraFacing.BACK, (controller.state.value as StreamState.Live).config.camera)
    }

    @Test
    fun failedSwitchKeepsTheCurrentCamera() = runTest {
        val engine = FakeEngine().apply { nextFacing = null }
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        controller.switchCamera()
        runCurrent()

        assertEquals(CameraFacing.BACK, (controller.state.value as StreamState.Live).config.camera)
    }

    @Test
    fun refreshEndpointsPicksUpANewAddress() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        engine.endpointsNow = listOf("rtsp://192.168.1.77:8554/live")
        controller.refreshEndpoints()
        runCurrent()

        assertEquals(
            listOf("rtsp://192.168.1.77:8554/live"),
            (controller.state.value as StreamState.Live).endpoints
        )
    }

    @Test
    fun fpsReportsUpdateTheLiveState() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        engine.onEvent!!(EngineEvent.Fps(24))
        runCurrent()

        assertEquals(24, (controller.state.value as StreamState.Live).fps)
    }

    @Test
    fun liveFailureIsRestartedAfterBackoff() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        val error = StreamError(StreamErrorCode.CAM_UNAVAILABLE, "Camera disconnected")
        engine.onEvent!!(EngineEvent.Failed(error))
        runCurrent()
        val recovering = controller.state.value as StreamState.Recovering
        assertEquals(1, recovering.attempt)
        assertEquals(error, recovering.error)
        assertEquals(1, engine.stopCalls)

        advanceTimeBy(1_001)
        runCurrent()
        val live = controller.state.value as StreamState.Live
        assertEquals(1, live.recoveries)
        assertEquals(2, engine.startCalls)
    }

    @Test
    fun failedRestartsBackOffAndKeepTrying() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()
        engine.nextResult = StartResult.Failed(StreamError(StreamErrorCode.NET_NO_INTERFACE))
        engine.onEvent!!(EngineEvent.Failed(StreamError(StreamErrorCode.SERVER_FAILED)))
        runCurrent()

        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(2, (controller.state.value as StreamState.Recovering).attempt)

        engine.nextResult = StartResult.Started(listOf(URL))
        advanceTimeBy(1_500)
        runCurrent()
        assertTrue(controller.state.value is StreamState.Recovering)
        advanceTimeBy(600)
        runCurrent()
        assertTrue(controller.state.value is StreamState.Live)
        assertEquals(3, engine.startCalls)
    }

    @Test
    fun stopWhileRecoveringCancelsTheRestart() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()
        engine.onEvent!!(EngineEvent.Failed(StreamError(StreamErrorCode.CAM_UNAVAILABLE)))
        runCurrent()

        controller.stop()
        runCurrent()
        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(StreamState.Idle, controller.state.value)
        assertEquals(1, engine.startCalls)
    }

    @Test
    fun encoderStallTriggersARestart() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        advanceTimeBy(15_001)
        runCurrent()

        val recovering = controller.state.value as StreamState.Recovering
        assertEquals(StreamErrorCode.ENC_STALLED, recovering.error.code)
    }

    @Test
    fun framesKeepTheWatchdogQuiet() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        repeat(6) {
            advanceTimeBy(5_000)
            engine.onEvent!!(EngineEvent.Fps(15))
            runCurrent()
        }

        assertTrue(controller.state.value is StreamState.Live)
        assertEquals(1, engine.startCalls)
    }

    @Test
    fun startFailureFromIdleIsShownNotRetried() = runTest {
        val error = StreamError(StreamErrorCode.CAM_UNAVAILABLE, "in use")
        val engine = FakeEngine(StartResult.Failed(error))
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()
        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(StreamState.Error(error), controller.state.value)
        assertEquals(1, engine.startCalls)
    }

    @Test
    fun lateEventsFromAStoppedRunAreIgnored() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()
        val firstRun = engine.onEvent!!
        firstRun(EngineEvent.Failed(StreamError(StreamErrorCode.CAM_UNAVAILABLE)))
        runCurrent()
        advanceTimeBy(1_001)
        runCurrent()
        assertTrue(controller.state.value is StreamState.Live)

        // The old run reports another failure after the restart: it must not matter.
        firstRun(EngineEvent.Failed(StreamError(StreamErrorCode.SERVER_FAILED)))
        runCurrent()

        assertTrue(controller.state.value is StreamState.Live)
    }

    @Test
    fun reconfigureRestartsTheLiveStreamWithTheNewVideo() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        val cooler = config.video.copy(fps = 10)
        controller.reconfigure(cooler)
        runCurrent()

        val live = controller.state.value as StreamState.Live
        assertEquals(cooler, live.config.video)
        assertEquals(2, engine.startCalls)
        assertEquals(1, engine.stopCalls)
    }

    private val pro = CameraControlSettings(evSteps = 2, torch = true, zoomRatio = 2f)

    @Test
    fun controlsSetBeforeStartAreAppliedWhenTheCameraGoesLive() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)

        controller.applyControls(pro)
        runCurrent()
        assertEquals(emptyList<CameraControlSettings>(), engine.appliedControls)

        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        assertEquals(listOf(pro), engine.appliedControls)
    }

    @Test
    fun controlsReachALiveCameraStreamAtOnce() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        controller.applyControls(pro)
        runCurrent()

        assertEquals(listOf(pro), engine.appliedControls)
    }

    @Test
    fun testPatternIgnoresControls() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        controller.applyControls(pro)
        runCurrent()

        assertEquals(emptyList<CameraControlSettings>(), engine.appliedControls)
    }

    @Test
    fun rapidChangesAreLimitedTo30PerSecondAndTheLatestWins() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        // A slider drag: 100 values in 1 second.
        repeat(100) { step ->
            controller.applyControls(CameraControlSettings(zoomRatio = 1f + step / 100f))
            runCurrent()
            advanceTimeBy(10)
        }
        advanceTimeBy(StreamController.CONTROLS_INTERVAL_MS + 1)
        runCurrent()

        assertTrue(
            "applied ${engine.appliedControls.size} times",
            engine.appliedControls.size in 2..31
        )
        assertEquals(1.99f, engine.appliedControls.last().zoomRatio, 0.0001f)
    }

    @Test
    fun controlsSurviveAWatchdogRestart() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()
        controller.applyControls(pro)
        runCurrent()

        engine.onEvent!!(EngineEvent.Failed(StreamError(StreamErrorCode.CAM_UNAVAILABLE)))
        runCurrent()
        advanceTimeBy(1_001)
        runCurrent()

        assertTrue(controller.state.value is StreamState.Live)
        assertEquals(2, engine.startCalls)
        assertEquals(listOf(pro, pro), engine.appliedControls)
    }

    @Test
    fun controlsSurviveAReconfigureAndACameraFlip() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.applyControls(pro)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        controller.reconfigure(config.video.copy(fps = 10))
        runCurrent()
        controller.switchCamera()
        runCurrent()

        assertEquals(listOf(pro, pro, pro), engine.appliedControls)
    }

    @Test
    fun resetToAutoIsAppliedLikeAnyOtherValue() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        controller.start(config, VideoSourceKind.CAMERA)
        runCurrent()

        controller.applyControls(pro)
        runCurrent()
        advanceTimeBy(StreamController.CONTROLS_INTERVAL_MS + 1)
        runCurrent()
        controller.applyControls(CameraControlSettings.RESET)
        runCurrent()

        assertEquals(listOf(pro, CameraControlSettings.RESET), engine.appliedControls)
    }

    @Test
    fun osdChangeWhileLiveReachesTheEngineAndSurvivesARestart() = runTest {
        val engine = FakeEngine()
        val controller = timedController(engine)
        val osd = OsdSettings(enabled = true, name = "Kitchen", position = OsdPosition.BOTTOM_LEFT)
        controller.start(config, VideoSourceKind.SYNTHETIC)
        runCurrent()

        controller.applyOsd(osd)
        runCurrent()
        // The same value again is not sent twice.
        controller.applyOsd(osd)
        runCurrent()

        assertEquals(listOf(osd), engine.appliedOsd)
        assertEquals(osd, (controller.state.value as StreamState.Live).config.osd)
        // A watchdog restart starts from the live config, so the text stays.
        engine.onEvent?.invoke(
            EngineEvent.Failed(StreamError(StreamErrorCode.SERVER_FAILED, "boom"))
        )
        runCurrent()
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(osd, (controller.state.value as StreamState.Live).config.osd)
    }

    @Test
    fun osdChangeWhenIdleIsIgnored() = runTest {
        val engine = FakeEngine()
        val controller = controller(engine)
        controller.applyOsd(OsdSettings(enabled = true))
        runCurrent()

        assertTrue(engine.appliedOsd.isEmpty())
        assertEquals(StreamState.Idle, controller.state.value)
    }

    private companion object {
        const val URL = "rtsp://192.168.1.50:8554/live"
    }
}
