package io.github.vanowarna.afterlens

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.Resolution
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import java.util.Locale

/** The single activity (doc 08, D-31). Screens are Compose destinations inside [AfterlensApp]. */
class MainActivity : ComponentActivity() {

    private val container get() = (application as AfterlensApplication).container
    private val controller get() = container.streamController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Only on a real launch: not after a rotation or a process restart (saved state), and not
        // when Android replays the launch intent from Recents.
        val freshLaunch = savedInstanceState == null &&
            ((intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0
        if (freshLaunch) {
            handleStartIntent(intent, appOpened = true)
        }
        handleDebugIntent(intent)
        setContent {
            AfterlensTheme {
                AfterlensApp(container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleStartIntent(intent, appOpened = false)
        handleDebugIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        container.histogramMonitor.setVisible(true)
    }

    override fun onResume() {
        super.onResume()
        // Coming back to the app always shows the screen at full brightness first.
        container.idleDimmer.onUserActivity()
    }

    override fun onStop() {
        container.histogramMonitor.setVisible(false)
        super.onStop()
    }

    /** Every touch or key anywhere in the app wakes the dimmed Live screen (P9). */
    override fun onUserInteraction() {
        super.onUserInteraction()
        container.idleDimmer.onUserActivity()
    }

    /**
     * P9: [EXTRA_START_STREAM] (the Quick Settings tile) or, on a fresh launch, the "Go live when
     * the app opens" setting asks the Live screen to press START once it is on screen (it checks
     * the camera permission and that nothing is streaming yet).
     */
    private fun handleStartIntent(intent: Intent?, appOpened: Boolean) {
        // The extra carries StartRequests.token, so only the app's own tile can start a stream.
        val token = intent?.getStringExtra(EXTRA_START_STREAM)
        if (token != null) intent.removeExtra(EXTRA_START_STREAM)
        val fromTile = container.startRequests.isValidToken(token)
        if (token != null &&
            !fromTile
        ) {
            Logger.w(TAG, "Ignored a start request from outside the app")
        }
        if (fromTile || (appOpened && container.appSettings.goLiveOnOpen.value)) {
            Logger.i(TAG, if (fromTile) "Start requested by the tile" else "Going live on open")
            container.startRequests.request()
        }
    }

    /**
     * Debug builds only, for CI (tools/conformance/emulator-smoke.sh):
     * `--ez debug_start_test_pattern true` streams the test pattern and
     * `--ez debug_start_camera true` streams the back camera at 720p15, and
     * `--es debug_password <pw>` sets a known RTSP password first, and
     * `--ez debug_inject_failure true` fakes a stream failure to test the watchdog.
     * `--es debug_codec h265` makes either start use H.265 (default h264). If no H.265 encoder
     * takes the size, it logs "No H.265 encoder" and does not start; the test pattern first
     * tries 720p, then [SMALL_H265_PATTERN] (the emulator's software encoder may be limited).
     * `--ez debug_osd true` adds the on-screen text ([DEBUG_OSD], top left) to either start.
     */
    private fun handleDebugIntent(intent: Intent?) {
        if (!BuildConfig.DEBUG || intent == null) return
        intent.getStringExtra(EXTRA_PASSWORD)?.let { container.credentialStore.setForDebug(it) }
        if (intent.getBooleanExtra(EXTRA_INJECT_FAILURE, false)) {
            container.engine.injectFailure()
            return
        }
        val codec = debugCodec(intent.getStringExtra(EXTRA_CODEC)) ?: return
        val osd = if (intent.getBooleanExtra(EXTRA_OSD, false)) DEBUG_OSD else OsdSettings()
        when {
            intent.getBooleanExtra(EXTRA_START_TEST_PATTERN, false) -> {
                val low = QualityPreset.LOW.videoFor(codec)
                val small =
                    low.copy(width = SMALL_H265_PATTERN.width, height = SMALL_H265_PATTERN.height)
                val video = if (codec == VideoCodec.H264) {
                    low
                } else {
                    listOf(low, small).firstOrNull { container.capabilities.encoderAccepts(it) }
                }
                if (video == null) {
                    Logger.w(TAG, "No H.265 encoder for the test pattern; not starting")
                    return
                }
                controller.start(
                    TestPatternConfig.copy(video = video, osd = osd),
                    VideoSourceKind.SYNTHETIC
                )
            }

            intent.getBooleanExtra(EXTRA_START_CAMERA, false) -> {
                val video = QualityPreset.LOW.videoFor(codec)
                if (codec == VideoCodec.H265 && !container.capabilities.encoderAccepts(video)) {
                    Logger.w(TAG, "No H.265 encoder for the camera at 720p15; not starting")
                    return
                }
                // Same as the START button: enter the foreground first (camera service).
                StreamingService.start(this)
                controller.start(
                    StreamConfig(
                        video = video,
                        rotationDegrees = displayRotationDegrees(this),
                        osd = osd
                    ),
                    VideoSourceKind.CAMERA
                )
            }
        }
    }

    /** The codec named by `debug_codec`; H.264 if absent, null (and a log line) if unknown. */
    private fun debugCodec(name: String?): VideoCodec? = when (name?.lowercase(Locale.US)) {
        null, "h264" -> VideoCodec.H264

        "h265", "hevc" -> VideoCodec.H265

        else -> {
            Logger.w(TAG, "Unknown debug_codec '$name' (use h264 or h265)")
            null
        }
    }

    companion object {
        /** Release builds too: start the camera stream once the Live screen shows (tile, P9). */
        const val EXTRA_START_STREAM = "io.github.vanowarna.afterlens.extra.START_STREAM"

        private const val EXTRA_START_TEST_PATTERN = "debug_start_test_pattern"
        private const val EXTRA_START_CAMERA = "debug_start_camera"
        private const val EXTRA_PASSWORD = "debug_password"
        private const val EXTRA_INJECT_FAILURE = "debug_inject_failure"
        private const val EXTRA_CODEC = "debug_codec"
        private const val EXTRA_OSD = "debug_osd"
        private const val TAG = "MainActivity"

        /** 16:9, within the 512×512 limit some software HEVC encoders have [VERIFY]. */
        private val SMALL_H265_PATTERN = Resolution(512, 288)

        /** CI checks the top-left corner of the test pattern (a plain grey bar without it). */
        private val DEBUG_OSD = OsdSettings(enabled = true, name = "Afterlens CI")
    }
}
