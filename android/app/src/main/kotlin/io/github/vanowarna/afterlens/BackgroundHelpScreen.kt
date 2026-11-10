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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ButtonSize
import io.github.vanowarna.afterlens.core.designsystem.ListGroup
import io.github.vanowarna.afterlens.core.designsystem.PrimaryButton
import io.github.vanowarna.afterlens.core.designsystem.SecondaryButton
import io.github.vanowarna.afterlens.core.designsystem.StatusDot

/** Whether a background-help step is done, still to do, or something we cannot read. */
private enum class StepState { DONE, TO_DO, CHECK }

/**
 * Battery and OEM guidance (P4-T04, doc 08 §6; P9 "Monitor" look): what to change so the phone
 * does not stop a screen-off stream. Each step shows whether it is already done; the first step
 * still to do gets the one primary button.
 */
@Composable
fun BackgroundHelpScreen(onRequestNotifications: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    // Re-read the settings whenever the user comes back from a system screen.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val batteryExempt = remember(refresh) { isIgnoringBatteryOptimizations(context) }
    val notificationsOn = remember(refresh) { notificationsAllowed(context) }
    val primary = when {
        !batteryExempt -> 0
        !notificationsOn -> 1
        else -> 2
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AfterlensColors.Base)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AfterlensDimens.ScreenMargin)
            .padding(bottom = AfterlensDimens.Space24)
            .testTag("background_help"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        ScreenHeader(
            title = stringResource(R.string.bg_title),
            backLabel = stringResource(R.string.bg_back),
            onBack = onBack
        )
        Text(
            stringResource(R.string.bg_intro),
            style = AfterlensType.Body,
            color = AfterlensColors.TextSecondary
        )

        ListGroup(label = stringResource(R.string.bg_steps)) {
            item {
                Step(
                    title = stringResource(R.string.bg_battery_title),
                    body = stringResource(
                        if (batteryExempt) R.string.bg_battery_off else R.string.bg_battery_on
                    ),
                    state = if (batteryExempt) StepState.DONE else StepState.TO_DO,
                    action = stringResource(R.string.bg_battery_action),
                    primary = primary == 0,
                    onAction = { requestBatteryExemption(context) }
                )
            }
            item {
                Step(
                    title = stringResource(R.string.bg_notifications_title),
                    body = stringResource(
                        if (notificationsOn) {
                            R.string.bg_notifications_on
                        } else {
                            R.string.bg_notifications_off
                        }
                    ),
                    state = if (notificationsOn) StepState.DONE else StepState.TO_DO,
                    action = stringResource(R.string.bg_notifications_action),
                    primary = primary == 1,
                    onAction = onRequestNotifications
                )
            }
            item {
                if (isXiaomiFamily()) {
                    Step(
                        title = stringResource(R.string.bg_xiaomi_title),
                        body = stringResource(R.string.bg_xiaomi_steps),
                        state = StepState.CHECK,
                        action = stringResource(R.string.bg_xiaomi_autostart),
                        primary = primary == 2,
                        onAction = { openXiaomiAutostart(context) }
                    )
                } else {
                    Step(
                        title = stringResource(R.string.bg_other_title),
                        body = stringResource(R.string.bg_other_steps),
                        state = StepState.CHECK,
                        action = stringResource(R.string.bg_open_app_settings),
                        primary = primary == 2,
                        onAction = { openAppDetails(context) }
                    )
                }
            }
        }
    }
}

@Composable
private fun Step(
    title: String,
    body: String,
    state: StepState,
    action: String,
    primary: Boolean,
    onAction: () -> Unit
) {
    val word = stringResource(
        when (state) {
            StepState.DONE -> R.string.bg_done
            StepState.TO_DO -> R.string.bg_to_do
            StepState.CHECK -> R.string.bg_check
        }
    )
    val spoken = stringResource(R.string.bg_step_spoken, title, word)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = spoken
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (state) {
                StepState.DONE -> StatusDot(AfterlensColors.Green, size = 7.dp)

                StepState.TO_DO -> StatusDot(AfterlensColors.Amber, square = true, size = 7.dp)

                StepState.CHECK ->
                    StatusDot(AfterlensColors.TextTertiary, square = true, size = 7.dp)
            }
            Text(
                title,
                style = AfterlensType.Body,
                color = AfterlensColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                word,
                style = AfterlensType.Caption,
                color = when (state) {
                    StepState.DONE -> AfterlensColors.Green
                    StepState.TO_DO -> AfterlensColors.Amber
                    StepState.CHECK -> AfterlensColors.TextTertiary
                }
            )
        }
        Text(body, style = AfterlensType.Callout, color = AfterlensColors.TextSecondary)
        if (state != StepState.DONE) {
            if (primary) {
                PrimaryButton(text = action, onClick = onAction, size = ButtonSize.Small)
            } else {
                SecondaryButton(text = action, onClick = onAction, size = ButtonSize.Small)
            }
        }
    }
}

/**
 * Background-help steps still to do: battery optimization and notifications when they are off,
 * plus the Xiaomi autostart step on those phones (Android cannot tell us whether it is done).
 */
internal fun backgroundStepsLeft(context: Context): Int = listOf(
    !isIgnoringBatteryOptimizations(context),
    !notificationsAllowed(context),
    isXiaomiFamily()
).count { it }

fun isIgnoringBatteryOptimizations(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true

fun notificationsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

internal fun isXiaomiFamily(): Boolean =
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
