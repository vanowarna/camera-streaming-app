package io.github.vanowarna.afterlens

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind

/** The single activity (doc 08, D-31). Screens are Compose destinations inside [AfterlensApp]. */
class MainActivity : ComponentActivity() {

    private val container get() = (application as AfterlensApplication).container
    private val controller get() = container.streamController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleDebugIntent(intent)
        setContent {
            AfterlensTheme {
                AfterlensApp(container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDebugIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        // Until the foreground service arrives (Phase 4), Android cuts the camera off as soon as
        // the app leaves the screen. Stop cleanly instead of leaving viewers with a frozen picture.
        // A rotation also passes through onStop, but must not end the stream.
        val state = controller.state.value
        val cameraRunning = (state as? StreamState.Live)?.source == VideoSourceKind.CAMERA ||
            (state as? StreamState.Starting)?.source == VideoSourceKind.CAMERA
        if (cameraRunning && !isChangingConfigurations) controller.stop()
    }

    /**
     * Debug builds only, for CI (tools/conformance/emulator-smoke.sh):
     * `--ez debug_start_test_pattern true` streams the test pattern and
     * `--ez debug_start_camera true` streams the back camera at 720p15.
     */
    private fun handleDebugIntent(intent: Intent?) {
        if (!BuildConfig.DEBUG || intent == null) return
        when {
            intent.getBooleanExtra(EXTRA_START_TEST_PATTERN, false) ->
                controller.start(TestPatternConfig, VideoSourceKind.SYNTHETIC)

            intent.getBooleanExtra(EXTRA_START_CAMERA, false) ->
                controller.start(
                    StreamConfig(video = QualityPreset.LOW.video),
                    VideoSourceKind.CAMERA
                )
        }
    }

    private companion object {
        const val EXTRA_START_TEST_PATTERN = "debug_start_test_pattern"
        const val EXTRA_START_CAMERA = "debug_start_camera"
    }
}
