package io.github.vanowarna.afterlens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vanowarna.afterlens.core.common.RingBufferSink
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.model.BlockedAddress
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.DeviceCapabilities
import io.github.vanowarna.afterlens.core.model.HealthCheck
import io.github.vanowarna.afterlens.core.model.NetworkSettings
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.model.StreamRotation
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.model.VideoConfig
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import io.github.vanowarna.afterlens.core.stream.AudioAtStart
import io.github.vanowarna.afterlens.core.stream.AudioPolicy
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import io.github.vanowarna.afterlens.core.stream.isActive
import io.github.vanowarna.afterlens.feature.diagnostics.DiagnosticsLogLine
import io.github.vanowarna.afterlens.feature.diagnostics.DiagnosticsScreen
import io.github.vanowarna.afterlens.feature.live.CameraAccess
import io.github.vanowarna.afterlens.feature.live.LiveActions
import io.github.vanowarna.afterlens.feature.live.LiveScreen
import io.github.vanowarna.afterlens.feature.live.LiveUiState
import io.github.vanowarna.afterlens.feature.live.LoginInfo
import io.github.vanowarna.afterlens.feature.live.VideoOptions
import io.github.vanowarna.afterlens.feature.live.VideoSettings

private enum class Screen { LIVE, SETTINGS, DIAGNOSTICS, BACKGROUND_HELP, ABOUT }

/** Test-pattern settings: 720p15 works on every phone and in the emulator. */
val TestPatternConfig = StreamConfig(video = QualityPreset.LOW.video)

/** Frame rate assumed for the Pro shutter limit when no video setting is known. */
private const val DEFAULT_PRO_FPS = 30

/** Root composable with simple state-based navigation (no navigation library yet, ADR-0003). */
@Composable
fun AfterlensApp(container: AppContainer) {
    var screen by rememberSaveable { mutableStateOf(Screen.LIVE) }
    // Where Back goes from Diagnostics, Background help and About: Settings when opened from
    // there, else Live. Settings itself always goes back to Live.
    var returnTo by rememberSaveable { mutableStateOf(Screen.LIVE) }
    val navigate = { target: Screen ->
        returnTo = if (screen == Screen.SETTINGS) Screen.SETTINGS else Screen.LIVE
        screen = target
    }
    val controller = container.streamController
    val state by controller.state.collectAsStateWithLifecycle()
    // The screen follows the phone's rotation until START, then stays put while streaming so the
    // stream and the screen keep the same orientation (owner feedback, P6).
    val activity = LocalContext.current.findActivity()
    val streaming = state.isActive
    LaunchedEffect(streaming) {
        activity?.requestedOrientation = if (streaming) {
            ActivityInfo.SCREEN_ORIENTATION_LOCKED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    // P9: the dimmed Live screen also lowers this window's brightness (only on the Live screen).
    val dimmed by container.idleDimmer.dimmed.collectAsStateWithLifecycle()
    val dimNow = dimmed && screen == Screen.LIVE
    LaunchedEffect(dimNow) {
        activity?.window?.let { ScreenBrightness.apply(it, dimNow) }
    }
    // P9: a start from the tile or "Go live when the app opens" happens on the Live screen.
    val startPending by container.startRequests.pending.collectAsStateWithLifecycle()
    LaunchedEffect(startPending) {
        if (startPending) screen = Screen.LIVE
    }
    when (screen) {
        Screen.LIVE -> LiveRoute(
            container = container,
            stream = state,
            onOpenDiagnostics = { navigate(Screen.DIAGNOSTICS) },
            onOpenBackgroundHelp = { navigate(Screen.BACKGROUND_HELP) },
            onOpenSettings = { screen = Screen.SETTINGS }
        )

        Screen.SETTINGS -> {
            BackHandler { screen = Screen.LIVE }
            SettingsRoute(
                container = container,
                onBack = { screen = Screen.LIVE },
                onOpen = { target -> navigate(target) }
            )
        }

        Screen.ABOUT -> {
            BackHandler { screen = returnTo }
            AboutScreen(versionName = BuildConfig.VERSION_NAME, onBack = { screen = returnTo })
        }

        Screen.BACKGROUND_HELP -> {
            BackHandler { screen = returnTo }
            val context = LocalContext.current
            val notificationLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted -> if (!granted) openAppDetails(context) }
            BackgroundHelpScreen(
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openAppDetails(context)
                    }
                },
                onBack = { screen = returnTo }
            )
        }

        Screen.DIAGNOSTICS -> {
            BackHandler { screen = returnTo }
            DiagnosticsRoute(container, state, onBack = { screen = returnTo })
        }
    }
}

@Composable
private fun SettingsRoute(container: AppContainer, onBack: () -> Unit, onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val settings = container.appSettings
    val cameraName by settings.cameraName.collectAsStateWithLifecycle()
    val savedName by settings.savedCameraName.collectAsStateWithLifecycle()
    val goLiveOnOpen by settings.goLiveOnOpen.collectAsStateWithLifecycle()
    val dimWhenLive by settings.dimWhenLive.collectAsStateWithLifecycle()
    val network by settings.network.collectAsStateWithLifecycle()
    // Re-read the battery setting when the user comes back from Background help or Android.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val batteryRestricted = remember(refresh) { !isIgnoringBatteryOptimizations(context) }
    val stepsLeft = remember(refresh) { backgroundStepsLeft(context) }
    val state = SettingsUiState(
        cameraName = cameraName,
        savedCameraName = savedName,
        defaultCameraName = settings.defaultCameraName,
        goLiveOnOpen = goLiveOnOpen,
        dimWhenLive = dimWhenLive,
        network = network,
        batteryRestricted = batteryRestricted,
        backgroundStepsLeft = stepsLeft,
        xiaomiFamily = isXiaomiFamily(),
        versionName = BuildConfig.VERSION_NAME
    )
    val actions = remember(settings) {
        object : SettingsActions {
            override fun back() = onBack()
            override fun setCameraName(name: String) = settings.setCameraName(name)
            override fun setGoLiveOnOpen(on: Boolean) = settings.setGoLiveOnOpen(on)
            override fun setDimWhenLive(on: Boolean) = settings.setDimWhenLive(on)
            override fun updateNetwork(next: NetworkSettings) = settings.updateNetwork(next)

            override fun openBackgroundHelp() = onOpen(Screen.BACKGROUND_HELP)
            override fun openDiagnostics() = onOpen(Screen.DIAGNOSTICS)
            override fun openAbout() = onOpen(Screen.ABOUT)
        }
    }
    SettingsScreen(state = state, actions = actions)
}

@Composable
private fun DiagnosticsRoute(container: AppContainer, state: StreamState, onBack: () -> Unit) {
    val context = LocalContext.current
    val controller = container.streamController
    var checks by remember { mutableStateOf<List<HealthCheck>?>(null) }
    var log by remember { mutableStateOf(emptyList<DiagnosticsLogLine>()) }
    // The checks and the log are read again every time the screen comes back (P9).
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    LaunchedEffect(refresh) {
        log = container.recentLogLines().map {
            DiagnosticsLogLine(it, warning = RingBufferSink.isWarning(it))
        }
        checks = container.healthChecker.run()
    }
    DiagnosticsScreen(
        checks = checks,
        log = log,
        logLimit = AppContainer.DIAGNOSTICS_LOG_LINES,
        state = state,
        testPatternAvailable = BuildConfig.DEBUG,
        onStartTestPattern = {
            controller.start(TestPatternConfig, VideoSourceKind.SYNTHETIC)
        },
        onStop = controller::stop,
        onBack = onBack,
        onShareReport = { DiagnosticsReport.share(context) },
        onCopyLog = { copyLog(context, log) }
    )
}

/** Copies the shown log lines (already redacted) to the clipboard. */
private fun copyLog(context: Context, log: List<DiagnosticsLogLine>) {
    val clip = ClipData.newPlainText(
        context.getString(R.string.clip_label_log),
        log.joinToString("\n") { it.text }
    )
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
    // Android 13+ confirms a copy by itself.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, R.string.log_copied, Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun LiveRoute(
    container: AppContainer,
    stream: StreamState,
    onOpenDiagnostics: () -> Unit,
    onOpenBackgroundHelp: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val settings = container.cameraSettings
    val capabilities = container.capabilities
    val selection by settings.selection.collectAsStateWithLifecycle()
    val credentials by container.credentialStore.credentials.collectAsStateWithLifecycle()
    val proControls by settings.controls.collectAsStateWithLifecycle()
    val cameraName by container.appSettings.cameraName.collectAsStateWithLifecycle()
    val dimmed by container.idleDimmer.dimmed.collectAsStateWithLifecycle()
    val histogram by container.histogramMonitor.histogram.collectAsStateWithLifecycle()

    var cameraAccess by remember { mutableStateOf(cameraAccess(context, settings)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        cameraAccess = cameraAccess(context, settings)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        settings.askedForCamera = true
        cameraAccess = cameraAccess(context, settings)
    }
    // Android 13+: asked once, on the first START, so the Live notification can show.
    // Streaming works either way.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    // F-09: asked when the user turns audio on, or at START if audio is on but not allowed.
    // After an answer at START, the stream starts with sound only if it was allowed.
    val startAfterMicAnswer = rememberSaveable { mutableStateOf(false) }
    val microphoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        settings.askedForMicrophone = true
        if (!granted) showNoMicrophone(context)
        if (startAfterMicAnswer.value) {
            startAfterMicAnswer.value = false
            startCameraStream(context, container, audio = granted)
        }
    }
    var unexpectedStop by remember { mutableStateOf(container.unexpectedStopReason) }

    // While live, the stream decides which camera is in use (it can flip mid-stream).
    val live = stream as? StreamState.Live
    val facing = live?.config?.camera ?: selection.facing
    val video = effectiveVideo(capabilities, selection.video, facing)
    val other = facing.flipped()
    val canFlip = capabilities.camera(other) != null &&
        (live == null || video == null || capabilities.supports(video, other))
    // Encoder queries are slow-ish; the Live screen recomposes every second while streaming.
    val codec = video?.codec ?: VideoCodec.H264
    val options = remember(capabilities, facing, codec) {
        videoOptions(capabilities, facing, codec)
    }

    val uiState = LiveUiState(
        stream = stream,
        cameraAccess = cameraAccess,
        hasCamera = capabilities.cameras.isNotEmpty(),
        facing = facing,
        canFlip = canFlip,
        settings = video?.let {
            VideoSettings(
                it,
                stabilization = selection.stabilization,
                audio = selection.audio,
                osd = selection.osd
            )
        },
        options = options,
        // Shown clamped to the camera in use; the engine clamps the same way when applying.
        proControls = proControls.clampTo(
            capabilities.controls(facing),
            live?.config?.video?.fps ?: video?.fps ?: DEFAULT_PRO_FPS
        ),
        proCapabilities = capabilities.controls(facing),
        login = LoginInfo(credentials.username, credentials.password),
        cameraName = cameraName,
        dimmed = dimmed,
        histogram = histogram
    )

    val actions = remember(
        container,
        permissionLauncher,
        notificationLauncher,
        microphoneLauncher
    ) {
        object : LiveActions {
            override fun start() {
                val current = settings.selection.value
                if (effectiveVideo(capabilities, current.video, current.facing) == null) return
                val audio = AudioPolicy.atStart(
                    wanted = current.audio,
                    granted = microphoneGranted(context),
                    canAsk = canAskForMicrophone(context, settings)
                )
                if (audio == AudioAtStart.ASK) {
                    // One system dialog at a time: the notification question waits for the next
                    // START. The stream starts once the user has answered.
                    startAfterMicAnswer.value = true
                    microphoneLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    return
                }
                if (!notificationsAllowed(context) && !settings.askedForNotifications &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    settings.askedForNotifications = true
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (audio == AudioAtStart.WITHOUT_AUDIO) showNoMicrophone(context)
                startCameraStream(context, container, audio = audio == AudioAtStart.ON)
            }

            override fun stop() = container.streamController.stop()

            override fun flip() {
                val running = container.streamController.state.value is StreamState.Live
                settings.update { it.copy(facing = it.facing.flipped()) }
                if (running) container.streamController.switchCamera()
            }

            override fun applyProControls(settings: CameraControlSettings) {
                // Saved first, so the values survive restarts and relaunches (F-08).
                container.cameraSettings.updateControls(settings)
                container.streamController.applyControls(settings)
            }

            override fun applyVideoSettings(settings: VideoSettings) {
                val turnedAudioOn =
                    settings.audio && !container.cameraSettings.selection.value.audio
                container.cameraSettings.update {
                    it.copy(
                        video = settings.video,
                        stabilization = settings.stabilization,
                        audio = settings.audio,
                        osd = settings.osd
                    )
                }
                // A live stream shows the new text at once (F-13); otherwise the next START does.
                container.streamController.applyOsd(settings.osd)
                if (turnedAudioOn && !microphoneGranted(context)) {
                    if (canAskForMicrophone(context, container.cameraSettings)) {
                        microphoneLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        showNoMicrophone(context)
                    }
                }
            }

            override fun requestCameraAccess() {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }

            override fun openAppSettings() = openAppDetails(context)

            override fun regenerateLogin() {
                container.credentialStore.regenerate()
            }

            override fun viewers(): List<ViewerInfo> = container.engine.viewers()

            override fun disconnectViewer(id: String) = container.engine.disconnectViewer(id)

            override fun blockedAddresses(): List<BlockedAddress> = container.blockedAddresses()

            override fun setProPanelOpen(open: Boolean) =
                container.histogramMonitor.setPanelOpen(open)

            override fun wake() = container.idleDimmer.onUserActivity()

            override fun openSettings() = onOpenSettings()
        }
    }

    // P9: the Quick Settings tile or "Go live when the app opens" presses START once this screen
    // is resumed (Android lets only a visible app start the camera service). ON_RESUME also
    // follows every onNewIntent, so a tile tap while the app is open works too.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (!container.startRequests.consume()) return@LifecycleEventEffect
        val idle = container.streamController.state.value.let {
            it is StreamState.Idle || it is StreamState.Error
        }
        if (idle && cameraAccess(context, settings) == CameraAccess.GRANTED) actions.start()
    }

    LiveScreen(
        state = uiState,
        actions = actions,
        preview = { modifier -> CameraPreview(container.engine, modifier) },
        notice = {
            unexpectedStop?.let { reason ->
                UnexpectedStopBanner(
                    reason = reason,
                    onOpenTips = onOpenBackgroundHelp,
                    onDismiss = {
                        unexpectedStop = null
                        container.unexpectedStopReason = null
                    }
                )
            }
        },
        extraContent = {
            Row {
                TextButton(
                    onClick = onOpenBackgroundHelp,
                    modifier = Modifier.testTag("open_background_help")
                ) {
                    Text(
                        stringResource(R.string.open_background_help),
                        color = AfterlensColors.TextSecondary
                    )
                }
                TextButton(
                    onClick = onOpenDiagnostics,
                    modifier = Modifier.testTag("open_diagnostics")
                ) {
                    Text(
                        stringResource(R.string.open_diagnostics),
                        color = AfterlensColors.TextSecondary
                    )
                }
            }
        }
    )
}

@Composable
private fun UnexpectedStopBanner(reason: String, onOpenTips: () -> Unit, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                AfterlensDimens.Hairline,
                AfterlensColors.StatusAmber,
                RoundedCornerShape(AfterlensDimens.RadiusMedium)
            )
            .padding(AfterlensDimens.Space12)
            .testTag("unexpected_stop")
    ) {
        Text(
            stringResource(R.string.unexpected_stop_title),
            style = AfterlensType.Label,
            color = AfterlensColors.StatusAmber
        )
        Text(
            stringResource(R.string.unexpected_stop_body, reason),
            style = AfterlensType.Body,
            color = AfterlensColors.TextSecondary
        )
        Row {
            TextButton(onClick = onOpenTips) {
                Text(
                    stringResource(R.string.open_background_help),
                    color = AfterlensColors.TextPrimary
                )
            }
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(R.string.unexpected_stop_dismiss),
                    color = AfterlensColors.TextSecondary
                )
            }
        }
    }
    Spacer(Modifier.height(AfterlensDimens.Space12))
}

/**
 * The video settings to use on [facing]: the saved ones if this camera can do them, otherwise the
 * best preset it supports (for example after flipping to a front camera without 4K).
 */
private fun effectiveVideo(
    capabilities: DeviceCapabilities,
    saved: VideoConfig,
    facing: CameraFacing
): VideoConfig? = if (capabilities.supports(saved, facing)) {
    saved
} else {
    // Keep H.265 if this camera can use it; otherwise fall back to H.264.
    capabilities.bestPreset(QualityPreset.STANDARD, facing, saved.codec)?.videoFor(saved.codec)
        ?: capabilities.bestPreset(QualityPreset.STANDARD, facing)?.video
}

/**
 * Starts a camera stream with the saved settings (START button). Enters the foreground first,
 * while the app is on screen (Android requires it for a camera service); the service then follows
 * the stream state. [audio] = stream sound (the microphone permission is granted).
 */
private fun startCameraStream(context: Context, container: AppContainer, audio: Boolean) {
    val current = container.cameraSettings.selection.value
    val chosen = effectiveVideo(container.capabilities, current.video, current.facing) ?: return
    StreamingService.start(context, audio)
    container.streamController.start(
        StreamConfig(
            video = chosen,
            camera = current.facing,
            rotationDegrees = displayRotationDegrees(context),
            stabilization = current.stabilization,
            audioEnabled = audio,
            osd = current.osd,
            // P9: the ports and viewer limit from Settings, read at every START.
            server = container.appSettings.network.value.toServerConfig()
        ),
        VideoSourceKind.CAMERA
    )
}

private fun microphoneGranted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

/** False after "Don't ask again" (or two denials): only the system settings can grant it then. */
private fun canAskForMicrophone(context: Context, settings: CameraSettings): Boolean {
    val activity = context.findActivity() ?: return false
    return !settings.askedForMicrophone ||
        activity.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
}

/** "No microphone permission: streaming without sound" (F-09). */
private fun showNoMicrophone(context: Context) {
    Toast.makeText(context, R.string.audio_permission_denied, Toast.LENGTH_LONG).show()
}

/** The settings-sheet choices for [facing] with [codec]; other codecs on demand. */
private fun videoOptions(
    capabilities: DeviceCapabilities,
    facing: CameraFacing,
    codec: VideoCodec
): VideoOptions = VideoOptions(
    presets = capabilities.presetsFor(facing, codec),
    resolutions = capabilities.resolutionsFor(facing, codec),
    fpsFor = { capabilities.fpsFor(facing, it, codec) },
    codec = codec,
    codecs = capabilities.codecsFor(facing),
    optionsFor = { videoOptions(capabilities, facing, it) }
)

/** The camera rotation matching how the phone is held right now (see StreamRotation). */
internal fun displayRotationDegrees(context: Context): Int {
    val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.findActivity()?.display?.rotation
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(android.view.WindowManager::class.java)?.defaultDisplay?.rotation
    } ?: android.view.Surface.ROTATION_0
    return StreamRotation.forDisplayRotation(rotation)
}

private fun cameraAccess(context: Context, settings: CameraSettings): CameraAccess {
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    if (granted) return CameraAccess.GRANTED
    val activity = context.findActivity() ?: return CameraAccess.ASK
    // After a denial, Android stops showing the dialog once the user picks "Don't ask again"
    // (or denies twice); then only the system settings can grant it.
    val canAsk = !settings.askedForCamera ||
        activity.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
    return if (canAsk) CameraAccess.ASK else CameraAccess.BLOCKED
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
