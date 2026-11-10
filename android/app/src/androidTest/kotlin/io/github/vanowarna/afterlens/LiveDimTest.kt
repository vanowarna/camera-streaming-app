package io.github.vanowarna.afterlens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import io.github.vanowarna.afterlens.feature.live.CameraAccess
import io.github.vanowarna.afterlens.feature.live.LiveActions
import io.github.vanowarna.afterlens.feature.live.LiveScreen
import io.github.vanowarna.afterlens.feature.live.LiveScreenTags
import io.github.vanowarna.afterlens.feature.live.LiveUiState
import io.github.vanowarna.afterlens.feature.live.VideoSettings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** P9 LiveDim: the dimmed screen covers the controls and a tap anywhere wakes it. */
@RunWith(AndroidJUnit4::class)
class LiveDimTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class CountingActions : LiveActions {
        var wakes = 0
        var stops = 0
        override fun start() = Unit
        override fun stop() {
            stops++
        }
        override fun flip() = Unit
        override fun applyVideoSettings(settings: VideoSettings) = Unit
        override fun requestCameraAccess() = Unit
        override fun openAppSettings() = Unit
        override fun regenerateLogin() = Unit
        override fun wake() {
            wakes++
        }
    }

    private val live = StreamState.Live(
        config = StreamConfig(video = QualityPreset.LOW.video),
        source = VideoSourceKind.SYNTHETIC,
        endpoints = listOf("rtsp://192.168.1.42:8554/live"),
        clients = emptyList(),
        startedAtMillis = System.currentTimeMillis()
    )

    @Test
    fun aTapOnTheDimmedScreenWakesItAndDoesNotReachTheControls() {
        val actions = CountingActions()
        composeRule.setContent {
            AfterlensTheme {
                LiveScreen(
                    state = LiveUiState(
                        stream = live,
                        cameraAccess = CameraAccess.GRANTED,
                        settings = VideoSettings(QualityPreset.LOW.video),
                        dimmed = true
                    ),
                    actions = actions
                )
            }
        }
        composeRule.onNodeWithTag(LiveScreenTags.DIM_OVERLAY).assertIsDisplayed()
        composeRule.onNodeWithTag(LiveScreenTags.DIM_OVERLAY).performClick()
        assertEquals(1, actions.wakes)
        assertEquals("the record button under the overlay was not pressed", 0, actions.stops)
    }
}
