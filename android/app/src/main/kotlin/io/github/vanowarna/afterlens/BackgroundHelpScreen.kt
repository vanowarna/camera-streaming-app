package io.github.vanowarna.afterlens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType

/**
 * Battery and OEM guidance (P4-T04, doc 08 §6): what to change so the phone does not stop a
 * screen-off stream. Each step shows whether it is already done.
 */
@Composable
fun BackgroundHelpScreen(onRequestNotifications: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    // Re-read the settings whenever the user comes back from a system screen.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val batteryExempt = remember(refresh) { isIgnoringBatteryOptimizations(context) }
    val notificationsOn = remember(refresh) { notificationsAllowed(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AfterlensColors.BgBase)
            .safeDrawingPadding()
            .padding(AfterlensDimens.ScreenMargin)
            .verticalScroll(rememberScrollState())
            .testTag("background_help")
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.bg_back), color = AfterlensColors.TextSecondary)
        }
        Text(
            stringResource(R.string.bg_title),
            style = AfterlensType.Title,
            color = AfterlensColors.TextPrimary
        )
        Spacer(Modifier.height(AfterlensDimens.Space8))
        Body(stringResource(R.string.bg_intro))

        Step(
            title = stringResource(R.string.bg_battery_title),
            status = stringResource(
                if (batteryExempt) R.string.bg_battery_off else R.string.bg_battery_on
            ),
            done = batteryExempt,
            action = stringResource(R.string.bg_battery_action),
            onAction = { requestBatteryExemption(context) }
        )
        Step(
            title = stringResource(R.string.bg_notifications_title),
            status = stringResource(
                if (notificationsOn) R.string.bg_notifications_on else R.string.bg_notifications_off
            ),
            done = notificationsOn,
            action = stringResource(R.string.bg_notifications_action),
            onAction = onRequestNotifications
        )
        if (isXiaomiFamily()) {
            Step(
                title = stringResource(R.string.bg_xiaomi_title),
                status = stringResource(R.string.bg_xiaomi_steps),
                done = false,
                action = stringResource(R.string.bg_xiaomi_autostart),
                onAction = { openXiaomiAutostart(context) }
            )
        } else {
            Step(
                title = stringResource(R.string.bg_other_title),
                status = stringResource(R.string.bg_other_steps),
                done = false,
                action = stringResource(R.string.bg_open_app_settings),
                onAction = { openAppDetails(context) }
            )
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = AfterlensType.Body, color = AfterlensColors.TextSecondary)
}

@Composable
private fun Step(
    title: String,
    status: String,
    done: Boolean,
    action: String,
    onAction: () -> Unit
) {
    Spacer(Modifier.height(AfterlensDimens.Space24))
    Text(title, style = AfterlensType.Label, color = AfterlensColors.TextPrimary)
    Spacer(Modifier.height(AfterlensDimens.Space4))
    Text(
        status,
        style = AfterlensType.Body,
        color = if (done) AfterlensColors.StatusGreen else AfterlensColors.TextSecondary
    )
    if (!done) {
        Spacer(Modifier.height(AfterlensDimens.Space8))
        OutlinedButton(onClick = onAction) {
            Text(action, color = AfterlensColors.TextPrimary)
        }
    }
}

fun isIgnoringBatteryOptimizations(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true

fun notificationsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

private fun isXiaomiFamily(): Boolean =
    Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")

// A camera streaming app needs to run for hours with the screen off: this is the documented
// use case for the direct exemption request (doc 08 §6).
@SuppressLint("BatteryLife")
private fun requestBatteryExemption(context: Context) {
    val direct = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.fromParts("package", context.packageName, null)
    )
    if (!context.tryStart(direct)) {
        context.tryStart(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

private fun openXiaomiAutostart(context: Context) {
    val autostart = Intent().setComponent(
        ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity"
        )
    )
    if (!context.tryStart(autostart)) openAppDetails(context)
}

fun openAppDetails(context: Context) {
    context.tryStart(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
    )
}

private fun Context.tryStart(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: RuntimeException) {
    // ActivityNotFoundException or SecurityException: this phone has no such screen.
    false
}
