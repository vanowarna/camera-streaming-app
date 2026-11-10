package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.model.BlockedAddress
import io.github.vanowarna.afterlens.core.model.CameraControlCapabilities
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.ServerConfig
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import io.github.vanowarna.afterlens.core.stream.SendRate
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.ThermalLevel
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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

    /** P9 Monitor layout. */
    const val SETTINGS = "live_settings"
    const val PRO = "live_pro"
    const val DIM = "live_dim"
    const val DIM_OVERLAY = "live_dim_overlay"
    const val NOTICE = "live_notice"
    const val WIFI = "live_wifi"
    const val SIGNAL = "live_signal"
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
    val histogram: IntArray? = null,
    /** Why the system ended the last stream ("low memory"), or null (P4-T05 problem card). */
    val unexpectedStop: String? = null,
    /** The phone's thermal status while live; null when unknown (Android 9 and older). */
    val thermal: ThermalLevel? = null,
    /** Battery temperature in °C while live, for the TEMP readout; null when unknown. */
    val temperatureCelsius: Int? = null,
    /** False when the phone has no Wi-Fi, hotspot or Ethernet address ("No Wi-Fi" card). */
    val onLocalNetwork: Boolean = true,
    /** The browser (MJPEG and snapshot) port from Settings, for the Connect sheet links. */
    val httpPort: Int = ServerConfig.DEFAULT_HTTP_PORT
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

    /** The Dim button (P9): dim the screen now while live. */
    fun dim() = Unit

    /** "Fix battery setting" on the "Android stopped the stream" card: the background help. */
    fun openBatteryHelp() = Unit

    /** "Wi-Fi settings" on the "No Wi-Fi" card. */
    fun openWifiSettings() = Unit
}

/**
 * The home screen (doc 15 v2 boards 03–06 and 14): top bar with tally and camera name, the
 * picture with its chrome, the link while live, problem cards, the control deck and a hint.
 * Landscape puts the controls in a rail on the right; while dimmed a black screen with the timer
 * covers everything.
 *
 * @param preview draws the live camera preview; the app module provides it because the preview
 *   surface belongs to the streaming engine.
 */
@Composable
fun LiveScreen(
    state: LiveUiState,
    actions: LiveActions,
    modifier: Modifier = Modifier,
    preview: @Composable (Modifier) -> Unit = {}
) {
    val stream = state.stream
    val live = stream as? StreamState.Live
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
            httpPort = state.httpPort,
            cameraName = state.cameraName
        )
    }
    // The Pro panel only exists while the camera is live; it closes when the stream ends.
    val canShowPro = live?.source == VideoSourceKind.CAMERA && state.proCapabilities.hasAny
    LaunchedEffect(canShowPro) { if (!canShowPro) showPro = false }
    val proOpen = showPro && canShowPro

    val ticking = live != null || stream is StreamState.Recovering
    val now = rememberNow(ticking)
    val rates = rememberSendRates(live?.startedAtMillis, actions)
    val chrome = LiveChrome(
        state = state,
        actions = actions,
        nowMillis = now,
        sendRates = rates,
        canShowPro = canShowPro,
        proOpen = proOpen,
        preview = preview,
        onPro = { showPro = !showPro },
        onCloseProPanel = { showPro = false },
        onConnect = { showConnect = true },
        onVideo = { showVideo = true },
        onViewers = { showViewers = true }
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.VideoBlack)
            .testTag(LiveScreenTags.ROOT)
    ) {
        if (maxWidth > maxHeight) LandscapeLayout(chrome) else PortraitLayout(chrome)
        if (live != null && state.dimmed) {
            val dimmedSince = remember { System.currentTimeMillis() }
            DimOverlay(
                live = live,
                nowMillis = now,
                dimmedSinceMillis = dimmedSince,
                onWake = actions::wake
            )
        }
    }
}

/** Everything the two layouts need, gathered once per composition. */
internal class LiveChrome(
    val state: LiveUiState,
    val actions: LiveActions,
    val nowMillis: Long,
    val sendRates: List<Float>,
    val canShowPro: Boolean,
    val proOpen: Boolean,
    val preview: @Composable (Modifier) -> Unit,
    val onPro: () -> Unit,
    val onCloseProPanel: () -> Unit,
    val onConnect: () -> Unit,
    val onVideo: () -> Unit,
    val onViewers: () -> Unit
) {
    val stream: StreamState get() = state.stream
    val live: StreamState.Live? get() = state.stream as? StreamState.Live
    val problems: List<LiveProblem> = liveProblems(state)

    /** Idle or stopped by an error: the settings and quality can change. */
    val standby: Boolean
        get() = stream is StreamState.Idle || stream is StreamState.Error
}

/** The wall clock, updated every second while [ticking]. */
@Composable
private fun rememberNow(ticking: Boolean): Long {
    val now by produceState(System.currentTimeMillis(), ticking) {
        value = System.currentTimeMillis()
        if (!ticking) return@produceState
        // Off the composition's dispatcher: an endless loop there keeps UI tests from idling.
        withContext(Dispatchers.Default) {
            while (true) {
                delay(CLOCK_TICK_MILLIS - System.currentTimeMillis() % CLOCK_TICK_MILLIS)
                value = System.currentTimeMillis()
            }
        }
    }
    return now
}

/** Recent upload rates in Mb/s for the signal strip, sampled every second while live. */
@Composable
private fun rememberSendRates(liveSince: Long?, actions: LiveActions): List<Float> {
    val rates by produceState(emptyList<Float>(), liveSince) {
        value = emptyList()
        if (liveSince == null) return@produceState
        val meter = SendRate()
        withContext(Dispatchers.Default) {
            while (true) {
                meter.add(
                    System.currentTimeMillis(),
                    actions.viewers().associate { it.id to it.bytesSent }
                )
                value = meter.samples
                delay(CLOCK_TICK_MILLIS)
            }
        }
    }
    return rates
}

private const val CLOCK_TICK_MILLIS = 1_000L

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

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun LiveScreenStandbyPreview() {
    AfterlensTheme {
        LiveScreen(
            state = LiveUiState(
                cameraAccess = CameraAccess.GRANTED,
                canFlip = true,
                settings = VideoSettings(QualityPreset.STANDARD.video),
                login = LoginInfo("afterlens", "k7mq-x2pd-9fhw-3tna"),
                cameraName = "Kitchen"
            ),
            actions = NoActions
        )
    }
}
