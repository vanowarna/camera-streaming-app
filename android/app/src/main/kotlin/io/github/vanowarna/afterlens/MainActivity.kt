package io.github.vanowarna.afterlens

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind

/** The single activity (doc 08, D-31). Screens are Compose destinations inside [AfterlensApp]. */
class MainActivity : ComponentActivity() {

    private val controller get() = (application as AfterlensApplication).container.streamController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleDebugIntent(intent)
        setContent {
            AfterlensTheme {
                AfterlensApp(controller)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDebugIntent(intent)
    }

    /**
     * Debug builds only: `adb shell am start ... --ez debug_start_test_pattern true` starts the
     * test-pattern stream, so CI can test RTSP with ffprobe (tools/conformance/emulator-smoke.sh).
     */
    private fun handleDebugIntent(intent: Intent?) {
        if (BuildConfig.DEBUG && intent?.getBooleanExtra(EXTRA_START_TEST_PATTERN, false) == true) {
            controller.start(TestPatternConfig, VideoSourceKind.SYNTHETIC)
        }
    }

    private companion object {
        const val EXTRA_START_TEST_PATTERN = "debug_start_test_pattern"
    }
}
