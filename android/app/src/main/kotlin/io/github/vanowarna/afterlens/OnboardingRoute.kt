package io.github.vanowarna.afterlens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.vanowarna.afterlens.feature.live.CameraAccess
import io.github.vanowarna.afterlens.feature.live.OnboardingPermissions
import io.github.vanowarna.afterlens.feature.live.PermissionsScreen
import io.github.vanowarna.afterlens.feature.live.WelcomeScreen

/** The two first-run screens. */
internal enum class OnboardingStep { WELCOME, PERMISSIONS }

/**
 * Remembers whether the first run (Welcome and Permissions, P9) is done. Users who already
 * allowed the camera (they used an earlier version) never see it.
 */
internal class OnboardingPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    val done: Boolean get() = prefs.getBoolean(KEY_DONE, false)

    fun markDone() {
        prefs.edit().putBoolean(KEY_DONE, true).apply()
    }

    /** True on a first run; marks it done at once if the camera is already allowed. */
    fun shouldShow(context: Context): Boolean {
        if (done) return false
        if (granted(context, Manifest.permission.CAMERA)) {
            markDone()
            return false
        }
        return true
    }

    private companion object {
        const val FILE = "onboarding"
        const val KEY_DONE = "done"
    }
}

/**
 * Welcome → Permissions, then the Live screen. The permission rows ask Android directly and
 * show the answer at once; "No battery limits" opens the existing Background help screen.
 */
@Composable
internal fun OnboardingRoute(
    container: AppContainer,
    step: OnboardingStep,
    onStep: (OnboardingStep) -> Unit,
    onOpenBackgroundHelp: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val settings = container.cameraSettings
    // Re-read every answer when the user comes back from a dialog or a system screen.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        settings.askedForCamera = true
        refresh++
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // START does not ask again: the user has answered here.
        settings.askedForNotifications = true
        refresh++
    }
    val permissions = remember(refresh) {
        val camera = cameraAccess(context, settings)
        OnboardingPermissions(
            cameraGranted = camera == CameraAccess.GRANTED,
            cameraBlocked = camera == CameraAccess.BLOCKED,
            notificationsGranted = notificationsAllowed(context),
            batteryUnrestricted = isIgnoringBatteryOptimizations(context),
            microphoneGranted = granted(context, Manifest.permission.RECORD_AUDIO),
            xiaomiFamily = isXiaomiFamily()
        )
    }
    when (step) {
        OnboardingStep.WELCOME -> WelcomeScreen(
            onGetStarted = { onStep(OnboardingStep.PERMISSIONS) }
        )

        OnboardingStep.PERMISSIONS -> {
            BackHandler { onStep(OnboardingStep.WELCOME) }
            PermissionsScreen(
                permissions = permissions,
                onAllowCamera = {
                    if (permissions.cameraBlocked) {
                        openAppDetails(context)
                    } else {
                        cameraLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onAllowNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !settings.askedForNotifications
                    ) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        // Older Android, or already refused once: only the settings can change it.
                        openAppDetails(context)
                    }
                },
                onOpenBattery = onOpenBackgroundHelp,
                onContinue = onDone,
                onSkip = onDone,
                onBack = { onStep(OnboardingStep.WELCOME) }
            )
        }
    }
}

private fun granted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
