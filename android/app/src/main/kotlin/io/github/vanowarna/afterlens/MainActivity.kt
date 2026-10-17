package io.github.vanowarna.afterlens

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.StreamConfig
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

    /**
     * Debug builds only, for CI (tools/conformance/emulator-smoke.sh):
     * `--ez debug_start_test_pattern true` streams the test pattern and
     * `--ez debug_start_camera true` streams the back camera at 720p15, and
     * `--es debug_password <pw>` sets a known RTSP password first, and
     * `--ez debug_inject_failure true` fakes a stream failure to test the watchdog.
     */
    private fun handleDebugIntent(intent: Intent?) {
        if (!BuildConfig.DEBUG || intent == null) return
        intent.getStringExtra(EXTRA_PASSWORD)?.let { container.credentialStore.setForDebug(it) }
        if (intent.getBooleanExtra(EXTRA_INJECT_FAILURE, false)) {
            container.engine.injectFailure()
            return
        }
        when {
            intent.getBooleanExtra(EXTRA_START_TEST_PATTERN, false) ->
                controller.start(TestPatternConfig, VideoSourceKind.SYNTHETIC)

            intent.getBooleanExtra(EXTRA_START_CAMERA, false) -> {
                // Same as the START button: enter the foreground first (camera service).
                StreamingService.start(this)
                controller.start(
                    StreamConfig(
                        video = QualityPreset.LOW.video,
                        rotationDegrees = displayRotationDegrees(this)
                    ),
                    VideoSourceKind.CAMERA
                )
            }
        }
    }

    private companion object {
        const val EXTRA_START_TEST_PATTERN = "debug_start_test_pattern"
        const val EXTRA_START_CAMERA = "debug_start_camera"
        const val EXTRA_PASSWORD = "debug_password"
        const val EXTRA_INJECT_FAILURE = "debug_inject_failure"
    }
}
