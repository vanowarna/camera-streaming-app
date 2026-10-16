package io.github.vanowarna.afterlens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import io.github.vanowarna.afterlens.feature.diagnostics.DiagnosticsScreen
import io.github.vanowarna.afterlens.feature.live.CameraAccess
import io.github.vanowarna.afterlens.feature.live.LiveActions
import io.github.vanowarna.afterlens.feature.live.LiveScreen
import io.github.vanowarna.afterlens.feature.live.LiveUiState

private enum class Screen { LIVE, DIAGNOSTICS }

/** Test-pattern settings: 720p15 works on every phone and in the emulator. */
val TestPatternConfig = StreamConfig(video = QualityPreset.LOW.video)

/** Root composable with simple state-based navigation (no navigation library yet, ADR-0003). */
@Composable
fun AfterlensApp(container: AppContainer) {
    var screen by rememberSaveable { mutableStateOf(Screen.LIVE) }
    val controller = container.streamController
    val state by controller.state.collectAsStateWithLifecycle()
    when (screen) {
        Screen.LIVE -> LiveRoute(
            container = container,
            stream = state,
            onOpenDiagnostics = { screen = Screen.DIAGNOSTICS }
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

@Composable
private fun LiveRoute(container: AppContainer, stream: StreamState, onOpenDiagnostics: () -> Unit) {
    val context = LocalContext.current
    val settings = container.cameraSettings
    val capabilities = container.capabilities
    val selection by settings.selection.collectAsStateWithLifecycle()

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

    // While live, the stream decides which camera is in use (it can flip mid-stream).
    val live = stream as? StreamState.Live
    val facing = live?.config?.camera ?: selection.facing
    val preset = capabilities.bestPreset(selection.preset, facing)
    val other = facing.flipped()
    val canFlip = capabilities.camera(other) != null &&
        (live == null || preset == null || capabilities.supports(preset, other))

    val uiState = LiveUiState(
        stream = stream,
        cameraAccess = cameraAccess,
        hasCamera = capabilities.cameras.isNotEmpty(),
        facing = facing,
        canFlip = canFlip,
        presets = capabilities.presetsFor(facing),
        selectedPreset = preset
    )

    val actions = remember(container, permissionLauncher) {
        object : LiveActions {
            override fun start() {
                val current = settings.selection.value
                val chosen = capabilities.bestPreset(current.preset, current.facing) ?: return
                container.streamController.start(
                    StreamConfig(video = chosen.video, camera = current.facing),
                    VideoSourceKind.CAMERA
                )
            }

            override fun stop() = container.streamController.stop()

            override fun flip() {
                val running = container.streamController.state.value is StreamState.Live
                settings.update { it.copy(facing = it.facing.flipped()) }
                if (running) container.streamController.switchCamera()
            }

            override fun selectPreset(preset: QualityPreset) {
                settings.update { it.copy(preset = preset) }
            }

            override fun requestCameraAccess() {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }

            override fun openAppSettings() {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    LiveScreen(
        state = uiState,
        actions = actions,
        preview = { modifier -> CameraPreview(container.engine, modifier) },
        extraContent = {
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
    )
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
