package io.github.vanowarna.afterlens

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.stream.StreamController
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import io.github.vanowarna.afterlens.feature.diagnostics.DiagnosticsScreen
import io.github.vanowarna.afterlens.feature.live.LiveScreen

private enum class Screen { LIVE, DIAGNOSTICS }

/** Test-pattern settings: 720p15 works on every phone and in the emulator. */
val TestPatternConfig = StreamConfig(video = QualityPreset.LOW.video)

/** Root composable with simple state-based navigation (no navigation library yet, ADR-0003). */
@Composable
fun AfterlensApp(controller: StreamController) {
    var screen by rememberSaveable { mutableStateOf(Screen.LIVE) }
    val state by controller.state.collectAsStateWithLifecycle()
    when (screen) {
        Screen.LIVE -> LiveScreen(
            extraContent = {
                TextButton(
                    onClick = { screen = Screen.DIAGNOSTICS },
                    modifier = Modifier.testTag("open_diagnostics")
                ) {
                    Text(
                        stringResource(R.string.open_diagnostics),
                        color = AfterlensColors.TextSecondary
                    )
                }
            }
        )

        Screen.DIAGNOSTICS -> {
            BackHandler { screen = Screen.LIVE }
            DiagnosticsScreen(
                state = state,
                testPatternAvailable = BuildConfig.DEBUG,
                onStartTestPattern = {
                    controller.start(TestPatternConfig, VideoSourceKind.SYNTHETIC)
                },
                onStop = controller::stop,
                onBack = { screen = Screen.LIVE }
            )
        }
    }
}
