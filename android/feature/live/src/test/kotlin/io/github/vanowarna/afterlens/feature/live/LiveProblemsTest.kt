package io.github.vanowarna.afterlens.feature.live

import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.stream.StreamError
import io.github.vanowarna.afterlens.core.stream.StreamErrorCode
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.ThermalLevel
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveProblemsTest {
    private val ready = LiveUiState(cameraAccess = CameraAccess.GRANTED)

    private fun live(endpoints: List<String> = listOf("rtsp://192.168.1.42:8554/live")) =
        StreamState.Live(
            config = StreamConfig(video = QualityPreset.STANDARD.video),
            source = VideoSourceKind.CAMERA,
            endpoints = endpoints,
            clients = emptyList(),
            startedAtMillis = 0
        )

    @Test
    fun noProblemWhenReady() {
        assertEquals(emptyList<LiveProblem>(), liveProblems(ready))
    }

    @Test
    fun noCameraHidesEverythingElse() {
        val state = ready.copy(hasCamera = false, cameraAccess = CameraAccess.ASK)
        assertEquals(listOf(LiveProblem.NO_CAMERA), liveProblems(state))
    }

    @Test
    fun cameraPermissionAskOrBlocked() {
        assertEquals(
            listOf(LiveProblem.CAMERA_PERMISSION),
            liveProblems(ready.copy(cameraAccess = CameraAccess.ASK))
        )
        assertEquals(
            listOf(LiveProblem.CAMERA_BLOCKED),
            liveProblems(ready.copy(cameraAccess = CameraAccess.BLOCKED))
        )
    }

    @Test
    fun startErrorsMapToTheirFix() {
        fun problemFor(code: StreamErrorCode) =
            liveProblems(ready.copy(stream = StreamState.Error(StreamError(code))))
        assertEquals(listOf(LiveProblem.CAMERA_BUSY), problemFor(StreamErrorCode.CAM_UNAVAILABLE))
        assertEquals(listOf(LiveProblem.NO_WIFI), problemFor(StreamErrorCode.NET_NO_INTERFACE))
        assertEquals(listOf(LiveProblem.PORT_IN_USE), problemFor(StreamErrorCode.NET_PORT_IN_USE))
        assertEquals(
            listOf(LiveProblem.QUALITY_UNSUPPORTED),
            problemFor(StreamErrorCode.ENC_UNSUPPORTED_CONFIG)
        )
        assertEquals(listOf(LiveProblem.MIC_BUSY), problemFor(StreamErrorCode.MIC_UNAVAILABLE))
        assertEquals(listOf(LiveProblem.STREAM_FAILED), problemFor(StreamErrorCode.UNKNOWN))
    }

    @Test
    fun noWifiIsShownOnceEvenWhenTheErrorSaysSoToo() {
        val state = ready.copy(
            stream = StreamState.Error(StreamError(StreamErrorCode.NET_NO_INTERFACE)),
            onLocalNetwork = false
        )
        assertEquals(listOf(LiveProblem.NO_WIFI), liveProblems(state))
    }

    @Test
    fun liveWithoutAnAddressMeansNoWifi() {
        assertEquals(
            listOf(LiveProblem.NO_WIFI),
            liveProblems(ready.copy(stream = live(endpoints = emptyList())))
        )
    }

    @Test
    fun theSystemStopIsShownOnlyWhileNotStreaming() {
        val killed = ready.copy(unexpectedStop = "low memory")
        assertEquals(listOf(LiveProblem.STOPPED_BY_ANDROID), liveProblems(killed))
        assertEquals(emptyList<LiveProblem>(), liveProblems(killed.copy(stream = live())))
    }

    @Test
    fun heatFollowsTheThermalLadderWhileLive() {
        val streaming = ready.copy(stream = live())
        assertEquals(
            emptyList<LiveProblem>(),
            liveProblems(streaming.copy(thermal = ThermalLevel.LIGHT))
        )
        assertEquals(
            listOf(LiveProblem.PHONE_WARM),
            liveProblems(streaming.copy(thermal = ThermalLevel.MODERATE))
        )
        assertEquals(
            listOf(LiveProblem.PHONE_HOT),
            liveProblems(streaming.copy(thermal = ThermalLevel.SEVERE))
        )
        assertEquals(
            emptyList<LiveProblem>(),
            liveProblems(ready.copy(thermal = ThermalLevel.SEVERE))
        )
    }
}
