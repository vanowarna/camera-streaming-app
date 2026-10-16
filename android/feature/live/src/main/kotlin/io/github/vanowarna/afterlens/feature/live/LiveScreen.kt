package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.TallyPill
import io.github.vanowarna.afterlens.core.designsystem.TallyState
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.stream.StreamErrorCode
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import java.util.Locale
import kotlinx.coroutines.delay

/** Test tags used by UI tests. */
object LiveScreenTags {
    const val ROOT = "live_screen"
    const val TALLY = "live_tally"
    const val START_STOP = "live_start_stop"
    const val FLIP = "live_flip"
    const val PERMISSION = "live_permission"
    const val ENDPOINT = "live_endpoint"
    const val PRESET_PREFIX = "live_preset_"
}

/** Whether the app may use the camera. */
enum class CameraAccess {
    GRANTED,

    /** Not granted yet; the system dialog can still be shown. */
    ASK,

    /** Denied for good ("Don't ask again"); only the system settings can change it. */
    BLOCKED
}

/** Everything the Live screen shows. The app module builds it from the stream controller. */
data class LiveUiState(
    val stream: StreamState = StreamState.Idle,
    val cameraAccess: CameraAccess = CameraAccess.ASK,
    val hasCamera: Boolean = true,
    val facing: CameraFacing = CameraFacing.BACK,
    val canFlip: Boolean = false,
    val presets: List<QualityPreset> = emptyList(),
    val selectedPreset: QualityPreset? = null
)

/** User actions on the Live screen. */
interface LiveActions {
    fun start()
    fun stop()
    fun flip()
    fun selectPreset(preset: QualityPreset)
    fun requestCameraAccess()
    fun openAppSettings()
}

/**
 * The primary screen (doc 15, screen 2): camera preview, tally, HUD, stream address,
 * quality presets, flip and START/STOP.
 *
 * @param preview draws the live camera preview; the app module provides it because the preview
 *   surface belongs to the streaming engine.
 * @param notice optional banner under the header (for example "stopped by the phone").
 */
@Composable
fun LiveScreen(
    state: LiveUiState,
    actions: LiveActions,
    modifier: Modifier = Modifier,
    preview: @Composable (Modifier) -> Unit = {},
    notice: @Composable () -> Unit = {},
    extraContent: @Composable () -> Unit = {}
) {
    val stream = state.stream
    val live = stream as? StreamState.Live
    val frame = RoundedCornerShape(AfterlensDimens.RadiusMedium)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.BgBase)
            .safeDrawingPadding()
            .padding(AfterlensDimens.ScreenMargin)
            .testTag(LiveScreenTags.ROOT)
    ) {
        Header(stream)
        Spacer(Modifier.height(AfterlensDimens.Space12))
        notice()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(AfterlensColors.BgSurface, frame)
                .border(
                    AfterlensDimens.Hairline,
                    if (live != null) AfterlensColors.AccentRed else AfterlensColors.LineHairline,
                    frame
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                live?.source == VideoSourceKind.CAMERA -> preview(Modifier.fillMaxSize())
                !state.hasCamera -> Message(stringResource(R.string.live_no_camera))
                state.cameraAccess != CameraAccess.GRANTED -> PermissionPrompt(state, actions)
                else -> StandbyHint(stream)
            }
        }

        if (live != null) {
            Spacer(Modifier.height(AfterlensDimens.Space12))
            Hud(live)
            Spacer(Modifier.height(AfterlensDimens.Space8))
            Endpoints(live.endpoints)
        }

        Spacer(Modifier.height(AfterlensDimens.Space12))
        val canChangePreset = stream is StreamState.Idle || stream is StreamState.Error
        PresetRow(state, enabled = canChangePreset, actions)
        Spacer(Modifier.height(AfterlensDimens.Space12))
        Controls(state, actions)
        extraContent()
    }
}

@Composable
private fun Header(stream: StreamState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.live_wordmark),
            style = AfterlensType.Label,
            color = AfterlensColors.TextPrimary
        )
        val (tally, label) = when (stream) {
            StreamState.Idle,
            StreamState.Stopping -> TallyState.STANDBY to R.string.live_tally_standby

            is StreamState.Starting -> TallyState.RECONNECTING to R.string.live_tally_starting

            is StreamState.Live -> TallyState.LIVE to R.string.live_tally_live

            is StreamState.Error -> TallyState.ERROR to R.string.live_tally_error
        }
        TallyPill(
            state = tally,
            label = stringResource(label),
            modifier = Modifier.testTag(LiveScreenTags.TALLY)
        )
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text = text,
        style = AfterlensType.Body,
        color = AfterlensColors.TextSecondary,
        modifier = Modifier.padding(AfterlensDimens.Space24)
    )
}

@Composable
private fun PermissionPrompt(state: LiveUiState, actions: LiveActions) {
    Column(
        modifier = Modifier.padding(AfterlensDimens.Space24).testTag(LiveScreenTags.PERMISSION),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(R.string.live_permission_title),
            style = AfterlensType.Title,
            color = AfterlensColors.TextPrimary
        )
        Spacer(Modifier.height(AfterlensDimens.Space8))
        val blocked = state.cameraAccess == CameraAccess.BLOCKED
        Text(
            stringResource(
                if (blocked) R.string.live_permission_denied_body else R.string.live_permission_body
            ),
            style = AfterlensType.Body,
            color = AfterlensColors.TextSecondary
        )
        Spacer(Modifier.height(AfterlensDimens.Space16))
        OutlinedButton(
            onClick = if (blocked) actions::openAppSettings else actions::requestCameraAccess
        ) {
            Text(
                stringResource(
                    if (blocked) {
                        R.string.live_permission_open_settings
                    } else {
                        R.string.live_permission_allow
                    }
                ),
                color = AfterlensColors.TextPrimary
            )
        }
    }
}

@Composable
private fun StandbyHint(stream: StreamState) {
    Column(Modifier.padding(AfterlensDimens.Space24)) {
        if (stream is StreamState.Error) {
            Text(
                stringResource(stream.error.code.messageRes()),
                style = AfterlensType.Body,
                color = AfterlensColors.AccentRed
            )
            Spacer(Modifier.height(AfterlensDimens.Space12))
        }
        Text(
            stringResource(R.string.live_standby_title),
            style = AfterlensType.Title,
            color = AfterlensColors.TextPrimary
        )
        Spacer(Modifier.height(AfterlensDimens.Space8))
        Text(
            stringResource(R.string.live_standby_body),
            style = AfterlensType.Body,
            color = AfterlensColors.TextSecondary
        )
        Spacer(Modifier.height(AfterlensDimens.Space8))
        Text(
            stringResource(R.string.live_no_password_warning),
            style = AfterlensType.Caption,
            color = AfterlensColors.StatusAmber
        )
    }
}

@Composable
private fun Hud(live: StreamState.Live) {
    val now by produceState(System.currentTimeMillis(), live.startedAtMillis) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val video = live.config.video
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Readout(R.string.live_hud_uptime, formatUptime(now - live.startedAtMillis))
        Readout(R.string.live_hud_fps, "${live.fps}/${video.fps}")
        Readout(R.string.live_hud_clients, live.clients.size.toString())
        Readout(
            R.string.live_hud_bitrate,
            String.format(Locale.US, "%.1f Mb/s", video.bitrateBps / 1_000_000.0)
        )
    }
}

@Composable
private fun Readout(label: Int, value: String) {
    Column {
        Text(
            stringResource(label),
            style = AfterlensType.Caption,
            color = AfterlensColors.TextTertiary
        )
        Text(value, style = AfterlensType.ReadoutSmall, color = AfterlensColors.TextPrimary)
    }
}

@Composable
private fun Endpoints(endpoints: List<String>) {
    Text(
        stringResource(R.string.live_addresses),
        style = AfterlensType.Caption,
        color = AfterlensColors.TextTertiary
    )
    SelectionContainer {
        Column {
            endpoints.forEach { url ->
                Text(
                    url,
                    style = AfterlensType.ReadoutSmall,
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.testTag(LiveScreenTags.ENDPOINT)
                )
            }
        }
    }
}

@Composable
private fun PresetRow(state: LiveUiState, enabled: Boolean, actions: LiveActions) {
    if (state.presets.isEmpty()) return
    Text(
        stringResource(R.string.live_quality),
        style = AfterlensType.Caption,
        color = AfterlensColors.TextTertiary
    )
    Spacer(Modifier.height(AfterlensDimens.Space4))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)
    ) {
        state.presets.forEach { preset ->
            val selected = preset == state.selectedPreset
            OutlinedButton(
                onClick = { actions.selectPreset(preset) },
                enabled = enabled,
                border = BorderStroke(
                    AfterlensDimens.Hairline,
                    if (selected) AfterlensColors.TextPrimary else AfterlensColors.LineStrong
                ),
                modifier = Modifier.testTag(LiveScreenTags.PRESET_PREFIX + preset.name)
            ) {
                Text(
                    preset.shortLabel(),
                    style = AfterlensType.Label,
                    color = if (selected) {
                        AfterlensColors.TextPrimary
                    } else {
                        AfterlensColors.TextSecondary
                    }
                )
            }
        }
    }
}

@Composable
private fun Controls(state: LiveUiState, actions: LiveActions) {
    val stream = state.stream
    val busy = stream is StreamState.Starting || stream is StreamState.Stopping
    val running = stream is StreamState.Live || busy
    val canStart = state.hasCamera &&
        state.cameraAccess == CameraAccess.GRANTED &&
        state.selectedPreset != null
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = actions::flip,
            enabled = state.canFlip && !busy,
            modifier = Modifier
                .heightIn(min = AfterlensDimens.MinTouchTarget)
                .testTag(LiveScreenTags.FLIP)
        ) {
            Text(
                stringResource(
                    when (state.facing) {
                        CameraFacing.BACK -> R.string.live_camera_back
                        CameraFacing.FRONT -> R.string.live_camera_front
                    }
                ),
                style = AfterlensType.Label,
                color = AfterlensColors.TextSecondary
            )
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = if (running) actions::stop else actions::start,
            enabled = !busy && (running || canStart),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (running) {
                    AfterlensColors.BgSurfaceRaised
                } else {
                    AfterlensColors.AccentRed
                },
                contentColor = AfterlensColors.TextPrimary
            ),
            modifier = Modifier
                .heightIn(min = AfterlensDimens.MinTouchTarget)
                .testTag(LiveScreenTags.START_STOP)
        ) {
            Text(
                stringResource(
                    if (running) R.string.live_stop else R.string.live_start
                ).uppercase(),
                style = AfterlensType.Label
            )
        }
    }
}

private fun QualityPreset.shortLabel(): String {
    val p = if (video.height >= 2160) "4K" else "${video.height}p"
    return "$p${video.fps}"
}

private fun StreamErrorCode.messageRes(): Int = when (this) {
    StreamErrorCode.CAM_UNAVAILABLE -> R.string.live_error_camera

    StreamErrorCode.ENC_UNSUPPORTED_CONFIG -> R.string.live_error_encoder

    StreamErrorCode.NET_PORT_IN_USE -> R.string.live_error_port

    StreamErrorCode.NET_NO_INTERFACE -> R.string.live_error_network

    StreamErrorCode.CONFIG_INVALID,
    StreamErrorCode.SERVER_FAILED,
    StreamErrorCode.UNKNOWN -> R.string.live_error_other
}

/** "0:42", "12:05", "1:02:09". */
internal fun formatUptime(millis: Long): String {
    val total = (millis / 1_000).coerceAtLeast(0)
    val h = total / 3_600
    val m = (total % 3_600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

private object NoActions : LiveActions {
    override fun start() = Unit
    override fun stop() = Unit
    override fun flip() = Unit
    override fun selectPreset(preset: QualityPreset) = Unit
    override fun requestCameraAccess() = Unit
    override fun openAppSettings() = Unit
}

@Preview
@Composable
private fun LiveScreenStandbyPreview() {
    AfterlensTheme {
        LiveScreen(
            state = LiveUiState(
                cameraAccess = CameraAccess.GRANTED,
                canFlip = true,
                presets = QualityPreset.entries,
                selectedPreset = QualityPreset.STANDARD
            ),
            actions = NoActions
        )
    }
}
