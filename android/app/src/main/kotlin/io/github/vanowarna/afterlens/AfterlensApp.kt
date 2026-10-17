package io.github.vanowarna.afterlens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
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
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.DeviceCapabilities
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.model.StreamRotation
import io.github.vanowarna.afterlens.core.model.VideoConfig
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import io.github.vanowarna.afterlens.core.stream.isActive
import io.github.vanowarna.afterlens.feature.diagnostics.DiagnosticsScreen
import io.github.vanowarna.afterlens.feature.live.CameraAccess
import io.github.vanowarna.afterlens.feature.live.LiveActions
import io.github.vanowarna.afterlens.feature.live.LiveScreen
import io.github.vanowarna.afterlens.feature.live.LiveUiState
import io.github.vanowarna.afterlens.feature.live.LoginInfo
import io.github.vanowarna.afterlens.feature.live.VideoOptions
import io.github.vanowarna.afterlens.feature.live.VideoSettings

private enum class Screen { LIVE, DIAGNOSTICS, BACKGROUND_HELP }

/** Test-pattern settings: 720p15 works on every phone and in the emulator. */
val TestPatternConfig = StreamConfig(video = QualityPreset.LOW.video)

/** Frame rate assumed for the Pro shutter limit when no video setting is known. */
private const val DEFAULT_PRO_FPS = 30

/** Root composable with simple state-based navigation (no navigation library yet, ADR-0003). */
@Composable
fun AfterlensApp(container: AppContainer) {
    var screen by rememberSaveable { mutableStateOf(Screen.LIVE) }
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
    when (screen) {
        Screen.LIVE -> LiveRoute(
            container = container,
            stream = state,
            onOpenDiagnostics = { screen = Screen.DIAGNOSTICS },
            onOpenBackgroundHelp = { screen = Screen.BACKGROUND_HELP }
        )

        Screen.BACKGROUND_HELP -> {
            BackHandler { screen = Screen.LIVE }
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
                onBack = { screen = Screen.LIVE }
            )
        }

        Screen.DIAGNOSTICS -> {
            BackHandler { screen = Screen.LIVE }
            val context = LocalContext.current
            DiagnosticsScreen(
                state = state,
                testPatternAvailable = BuildConfig.DEBUG,
                onStartTestPattern = {
                    controller.start(TestPatternConfig, VideoSourceKind.SYNTHETIC)
                },
                onStop = controller::stop,
                onBack = { screen = Screen.LIVE },
                onShareReport = { DiagnosticsReport.share(context) }
            )
        }
    }
}

@Composable
private fun LiveRoute(
    container: AppContainer,
    stream: StreamState,
    onOpenDiagnostics: () -> Unit,
    onOpenBackgroundHelp: () -> Unit
) {
    val context = LocalContext.current
    val settings = container.cameraSettings
    val capabilities = container.capabilities
    val selection by settings.selection.collectAsStateWithLifecycle()
    val credentials by container.credentialStore.credentials.collectAsStateWithLifecycle()
    val proControls by settings.controls.collectAsStateWithLifecycle()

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
    var unexpectedStop by remember { mutableStateOf(container.unexpectedStopReason) }

    // While live, the stream decides which camera is in use (it can flip mid-stream).
    val live = stream as? StreamState.Live
    val facing = live?.config?.camera ?: selection.facing
    val video = effectiveVideo(capabilities, selection.video, facing)
    val other = facing.flipped()
    val canFlip = capabilities.camera(other) != null &&
        (live == null || video == null || capabilities.supports(video, other))

    val uiState = LiveUiState(
        stream = stream,
        cameraAccess = cameraAccess,
        hasCamera = capabilities.cameras.isNotEmpty(),
        facing = facing,
        canFlip = canFlip,
        settings = video?.let {
            VideoSettings(it, selection.stabilization)
        },
        options = VideoOptions(
            presets = capabilities.presetsFor(facing),
            resolutions = capabilities.resolutionsFor(facing),
            fpsFor = { capabilities.fpsFor(facing, it) }
        ),
        // Shown clamped to the camera in use; the engine clamps the same way when applying.
        proControls = proControls.clampTo(
            capabilities.controls(facing),
            live?.config?.video?.fps ?: video?.fps ?: DEFAULT_PRO_FPS
        ),
        proCapabilities = capabilities.controls(facing),
        login = LoginInfo(credentials.username, credentials.password)
    )

    val actions = remember(container, permissionLauncher, notificationLauncher) {
        object : LiveActions {
            override fun start() {
                val current = settings.selection.value
                val chosen = effectiveVideo(capabilities, current.video, current.facing) ?: return
                if (!notificationsAllowed(context) && !settings.askedForNotifications &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    settings.askedForNotifications = true
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                // Enter the foreground now, while the app is on screen (Android requires it for
                // a camera service); the service then follows the stream state.
                StreamingService.start(context)
                container.streamController.start(
                    StreamConfig(
                        video = chosen,
                        camera = current.facing,
                        rotationDegrees = displayRotationDegrees(context),
                        stabilization = current.stabilization
                    ),
                    VideoSourceKind.CAMERA
                )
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
                container.cameraSettings.update {
                    it.copy(
                        video = settings.video,
                        stabilization = settings.stabilization
                    )
                }
            }

            override fun requestCameraAccess() {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }

            override fun openAppSettings() = openAppDetails(context)

            override fun regenerateLogin() {
                container.credentialStore.regenerate()
            }
        }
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
    capabilities.bestPreset(QualityPreset.STANDARD, facing)?.video
}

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
