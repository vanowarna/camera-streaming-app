package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.Tally
import io.github.vanowarna.afterlens.core.designsystem.TallyState
import io.github.vanowarna.afterlens.core.model.BlockedAddress
import io.github.vanowarna.afterlens.core.model.CameraControlCapabilities
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import io.github.vanowarna.afterlens.core.stream.AudioPolicy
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
    const val VIDEO_SETTINGS = "live_video_settings"
    const val VIDEO_SHEET = "live_video_sheet"
    const val VIDEO_APPLY = "live_video_apply"
    const val VIDEO_AUDIO = "live_video_audio"
    const val AUDIO_LEGAL = "live_audio_legal"
    const val HUD_AUDIO = "live_hud_audio"
    const val WHEEL_RESOLUTION = "wheel_resolution"
    const val WHEEL_FPS = "wheel_fps"
    const val WHEEL_BITRATE = "wheel_bitrate"
    const val WHEEL_KEYFRAME = "wheel_keyframe"
    const val CONNECT = "live_connect"
    const val CONNECT_SHEET = "live_connect_sheet"
    const val VIEWERS = "live_viewers"
    const val VIEWERS_SHEET = "live_viewers_sheet"
    const val VIEWER_ROW = "live_viewer_row"
    const val VIEWER_DISCONNECT = "live_viewer_disconnect"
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
    /** The settings START will use; null if this camera can do nothing (rare). */
    val settings: VideoSettings? = null,
    val options: VideoOptions = VideoOptions(emptyList(), emptyList(), fpsFor = { emptyList() }),
    /** Pro camera values and what the current camera supports (P7, F-08). */
    val proControls: CameraControlSettings = CameraControlSettings.RESET,
    val proCapabilities: CameraControlCapabilities = CameraControlCapabilities.NONE,
    val login: LoginInfo? = null,
    /** The camera name from Settings, for example "Kitchen" (the screen title, P9). */
    val cameraName: String = "",
    /** True after 30 s without a touch while live, if "Dim after 30 s" is on (P9). */
    val dimmed: Boolean = false,
    /**
     * Pro panel histogram (P9): [io.github.vanowarna.afterlens.core.model.LumaHistogram.BINS]
     * counts, darkest first; null when not sampling (panel closed, not live, no frame yet).
     */
    val histogram: IntArray? = null
)

/** User actions on the Live screen. */
interface LiveActions {
    fun start()
    fun stop()
    fun flip()
    fun applyVideoSettings(settings: VideoSettings)

    /** A Pro control changed (or "Reset to auto"); applies to the live stream at once. */
    fun applyProControls(settings: CameraControlSettings) = Unit
    fun requestCameraAccess()
    fun openAppSettings()
    fun regenerateLogin()

    /** Who is watching now (F-15); polled while the Viewers sheet is open. */
    fun viewers(): List<ViewerInfo> = emptyList()

    /** Drops one viewer (F-15 Disconnect). */
    fun disconnectViewer(id: String) = Unit

    /** Addresses locked out after wrong logins, with their unblock time (Viewers sheet, P9). */
    fun blockedAddresses(): List<BlockedAddress> = emptyList()

    /**
     * The Pro panel opened or closed (P9). The histogram is sampled only while it is open: call
     * it with true when the panel shows and with false when it closes (also in onDispose).
     */
    fun setProPanelOpen(open: Boolean) = Unit

    /**
     * Wakes the dimmed screen (P9 "Tap anywhere to wake"). Any touch already wakes it through
     * the activity; call this from the dimmed layout's own click handler to be explicit.
     */
    fun wake() = Unit

    /** Opens the Settings screen (P9: the gear at the top right of the Live screen). */
    fun openSettings() = Unit
}

/**
 * The primary screen (doc 15, screen 2): camera preview, tally, HUD, stream address,
 * video settings (presets and wheels), flip and START/STOP.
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
    var showConnect by rememberSaveable { mutableStateOf(false) }
    var showVideo by rememberSaveable { mutableStateOf(false) }
    var showPro by rememberSaveable { mutableStateOf(false) }
    var showViewers by rememberSaveable { mutableStateOf(false) }
    if (showViewers && live != null) {
        ViewersSheet(
            loadViewers = actions::viewers,
            onDisconnect = actions::disconnectViewer,
            loadBlocked = actions::blockedAddresses,
            onDismiss = { showViewers = false }
        )
    }
    if (showVideo && state.settings != null) {
        VideoSettingsSheet(
            current = state.settings,
            options = state.options,
            cameraName = state.cameraName,
            onApply = {
                actions.applyVideoSettings(it)
                showVideo = false
            },
            onDismiss = { showVideo = false }
        )
    }
    if (showConnect && state.login != null) {
        ConnectSheet(
            endpoints = live?.endpoints.orEmpty(),
            login = state.login,
            canRegenerate = stream is StreamState.Idle || stream is StreamState.Error,
            onRegenerate = actions::regenerateLogin,
            onDismiss = { showConnect = false },
            cameraName = state.cameraName
        )
    }
    val viewport: @Composable (Modifier) -> Unit = { viewportModifier ->
        Box(
            modifier = viewportModifier
                .background(AfterlensColors.BgSurface, frame)
                .border(
                    AfterlensDimens.Hairline,
                    if (live != null) AfterlensColors.AccentRed else AfterlensColors.LineHairline,
                    frame
                ),
            contentAlignment = Alignment.Center
        ) {
            val liveCamera = live?.takeIf { it.source == VideoSourceKind.CAMERA }
            when {
                liveCamera != null -> {
                    preview(Modifier.fillMaxSize())
                    ProLayer(
                        state = state,
                        fps = liveCamera.config.video.fps,
                        open = showPro,
                        onOpen = { showPro = it },
                        onPanelShown = actions::setProPanelOpen,
                        onChange = actions::applyProControls
                    )
                }

                !state.hasCamera -> Message(stringResource(R.string.live_no_camera))

                state.cameraAccess != CameraAccess.GRANTED -> PermissionPrompt(state, actions)

                else -> StandbyHint(stream)
            }
        }
    }
    val details: @Composable () -> Unit = {
        if (live != null) {
            Spacer(Modifier.height(AfterlensDimens.Space12))
            Hud(live, onOpenViewers = { showViewers = true })
            Spacer(Modifier.height(AfterlensDimens.Space8))
            Endpoints(live.endpoints, state.login?.username)
        }
        Spacer(Modifier.height(AfterlensDimens.Space12))
        val canChange = stream is StreamState.Idle || stream is StreamState.Error
        SettingsRow(state, enabled = canChange, onOpen = { showVideo = true })
        Spacer(Modifier.height(AfterlensDimens.Space12))
        Controls(state, actions, onConnect = { showConnect = true })
        extraContent()
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.BgBase)
            .safeDrawingPadding()
            .padding(AfterlensDimens.ScreenMargin)
            .testTag(LiveScreenTags.ROOT)
    ) {
        if (maxWidth > maxHeight) {
            // Landscape: the preview takes the left side at full height; everything else scrolls
            // in a panel on the right, so nothing squeezes the picture.
            Row(Modifier.fillMaxSize()) {
                viewport(Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.width(AfterlensDimens.Space16))
                Column(
                    Modifier
                        .width(LandscapePanelWidth)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    Header(stream)
                    Spacer(Modifier.height(AfterlensDimens.Space12))
                    notice()
                    details()
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Header(stream)
                Spacer(Modifier.height(AfterlensDimens.Space12))
                notice()
                viewport(Modifier.weight(1f).fillMaxWidth())
                details()
            }
        }
    }
}

private val LandscapePanelWidth = 320.dp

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
            StreamState.Stopping -> TallyState.Standby to R.string.live_tally_standby

            is StreamState.Starting -> TallyState.Starting to R.string.live_tally_starting

            is StreamState.Recovering ->
                TallyState.Reconnecting(attempt = stream.attempt) to R.string.live_tally_recovering

            is StreamState.Live -> TallyState.Live() to R.string.live_tally_live

            is StreamState.Error -> TallyState.Stopped to R.string.live_tally_error
        }
        Tally(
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
        if (stream is StreamState.Recovering) {
            Text(
                stringResource(R.string.live_recovering, stream.attempt),
                style = AfterlensType.Body,
                color = AfterlensColors.StatusAmber
            )
            Text(
                stringResource(stream.error.code.messageRes()),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextTertiary
            )
            return@Column
        }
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
    }
}

@Composable
private fun Hud(live: StreamState.Live, onOpenViewers: () -> Unit) {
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
        // Tap to see who is watching and disconnect them (F-15).
        Readout(
            R.string.live_hud_clients,
            stringResource(R.string.live_hud_viewers_open, live.clients.size),
            Modifier
                .clickable(onClick = onOpenViewers)
                .testTag(LiveScreenTags.VIEWERS)
        )
        Readout(
            R.string.live_hud_bitrate,
            String.format(Locale.US, "%.1f Mb/s", video.bitrateBps / 1_000_000.0)
        )
    }
    if (AudioPolicy.usesMicrophone(live.config, live.source)) {
        Text(
            stringResource(R.string.live_hud_audio_on),
            style = AfterlensType.Caption,
            color = AfterlensColors.TextSecondary,
            modifier = Modifier.testTag(LiveScreenTags.HUD_AUDIO)
        )
    }
}

@Composable
private fun Readout(label: Int, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            stringResource(label),
            style = AfterlensType.Caption,
            color = AfterlensColors.TextTertiary
        )
        Text(value, style = AfterlensType.ReadoutSmall, color = AfterlensColors.TextPrimary)
    }
}

@Composable
private fun Endpoints(endpoints: List<String>, username: String?) {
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
    if (username != null) {
        Text(
            stringResource(R.string.live_login_hint, username),
            style = AfterlensType.Caption,
            color = AfterlensColors.TextTertiary
        )
    }
}

@Composable
private fun SettingsRow(state: LiveUiState, enabled: Boolean, onOpen: () -> Unit) {
    val settings = state.settings ?: return
    Text(
        stringResource(R.string.live_quality),
        style = AfterlensType.Caption,
        color = AfterlensColors.TextTertiary
    )
    Spacer(Modifier.height(AfterlensDimens.Space4))
    OutlinedButton(
        onClick = onOpen,
        enabled = enabled,
        border = BorderStroke(AfterlensDimens.Hairline, AfterlensColors.LineStrong),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(LiveScreenTags.VIDEO_SETTINGS)
    ) {
        Text(
            settings.video.summary(),
            style = AfterlensType.Label,
            color = AfterlensColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text("›", style = AfterlensType.Label, color = AfterlensColors.TextSecondary)
    }
}

@Composable
private fun Controls(state: LiveUiState, actions: LiveActions, onConnect: () -> Unit) {
    val stream = state.stream
    val busy = stream is StreamState.Starting || stream is StreamState.Stopping
    val running = stream is StreamState.Live || stream is StreamState.Recovering || busy
    val canStart = state.hasCamera &&
        state.cameraAccess == CameraAccess.GRANTED &&
        state.settings != null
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
        if (state.login != null) {
            OutlinedButton(
                onClick = onConnect,
                modifier = Modifier
                    .heightIn(min = AfterlensDimens.MinTouchTarget)
                    .testTag(LiveScreenTags.CONNECT)
            ) {
                Text(
                    stringResource(R.string.live_connect),
                    style = AfterlensType.Label,
                    color = AfterlensColors.TextPrimary
                )
            }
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

private fun StreamErrorCode.messageRes(): Int = when (this) {
    StreamErrorCode.CAM_UNAVAILABLE -> R.string.live_error_camera

    StreamErrorCode.ENC_UNSUPPORTED_CONFIG -> R.string.live_error_encoder

    StreamErrorCode.NET_PORT_IN_USE -> R.string.live_error_port

    StreamErrorCode.NET_NO_INTERFACE -> R.string.live_error_network

    StreamErrorCode.MIC_UNAVAILABLE -> R.string.live_error_microphone

    StreamErrorCode.ENC_STALLED,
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
    override fun applyVideoSettings(settings: VideoSettings) = Unit
    override fun requestCameraAccess() = Unit
    override fun openAppSettings() = Unit
    override fun regenerateLogin() = Unit
}

@Preview
@Composable
private fun LiveScreenStandbyPreview() {
    AfterlensTheme {
        LiveScreen(
            state = LiveUiState(
                cameraAccess = CameraAccess.GRANTED,
                canFlip = true,
                settings = VideoSettings(QualityPreset.STANDARD.video),
                login = LoginInfo("afterlens", "k7mq-x2pd-9fhw-3tna")
            ),
            actions = NoActions
        )
    }
}
