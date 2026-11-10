package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIconButton
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIcons
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ButtonSize
import io.github.vanowarna.afterlens.core.designsystem.ChromeChip
import io.github.vanowarna.afterlens.core.designsystem.HairlineDivider
import io.github.vanowarna.afterlens.core.designsystem.IconTile
import io.github.vanowarna.afterlens.core.designsystem.PrimaryButton
import io.github.vanowarna.afterlens.core.designsystem.QuietTextButton
import io.github.vanowarna.afterlens.core.designsystem.SecondaryButton
import io.github.vanowarna.afterlens.core.designsystem.Tally
import io.github.vanowarna.afterlens.core.designsystem.TallyState

/** Test tags for the first-run screens. */
object OnboardingTags {
    const val WELCOME = "onboarding_welcome"
    const val GET_STARTED = "onboarding_get_started"
    const val PERMISSIONS = "onboarding_permissions"
    const val CONTINUE = "onboarding_continue"
    const val SKIP = "onboarding_skip"
}

/** What the Permissions screen shows; the app module reads it from Android. */
data class OnboardingPermissions(
    val cameraGranted: Boolean = false,
    /** Denied for good: the Camera row opens the app settings instead of asking. */
    val cameraBlocked: Boolean = false,
    val notificationsGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val microphoneGranted: Boolean = false,
    /** Xiaomi, Redmi or POCO: the battery row names their setting. */
    val xiaomiFamily: Boolean = false
)

/**
 * Welcome board (first run only): a decorative "live picture" (no stock photo: a black frame
 * with the LIVE chips and the red line), the promise, what each protocol is for, Get started.
 */
@Composable
fun WelcomeScreen(onGetStarted: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.Base)
            .testTag(OnboardingTags.WELCOME)
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            WelcomeHero()
            Column(
                modifier = Modifier
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = AfterlensDimens.Space24)
                    .padding(top = AfterlensDimens.Space32),
                verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space20)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.onboarding_welcome_title),
                        style = AfterlensType.Display.copy(fontSize = 30.sp, lineHeight = 35.sp),
                        color = AfterlensColors.TextPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        stringResource(R.string.onboarding_welcome_body),
                        style = AfterlensType.Body,
                        color = AfterlensColors.TextSecondary
                    )
                }
                Column {
                    HairlineDivider()
                    ProtocolRow("RTSP", stringResource(R.string.onboarding_rtsp))
                    ProtocolRow("MJPEG", stringResource(R.string.onboarding_mjpeg))
                    ProtocolRow("JPEG", stringResource(R.string.onboarding_jpeg))
                }
            }
        }
        Column(
            modifier = Modifier
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    )
                )
                .padding(
                    start = AfterlensDimens.Space24,
                    end = AfterlensDimens.Space24,
                    top = AfterlensDimens.Space20,
                    bottom = AfterlensDimens.Space32
                ),
            verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space20)
        ) {
            PrimaryButton(
                text = stringResource(R.string.onboarding_get_started),
                onClick = onGetStarted,
                size = ButtonSize.Large,
                modifier = Modifier.fillMaxWidth().testTag(OnboardingTags.GET_STARTED)
            )
            Text(
                stringResource(R.string.onboarding_license),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Decorative: a black "picture" with LIVE 00:42:18, 1080p30, the app glyph and the red line. */
@Composable
private fun WelcomeHero() {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 220.dp)
            .height(HeroHeight)
            .background(AfterlensColors.VideoBlack)
            .clearAndSetSemantics {}
    ) {
        Icon(
            AfterlensIcons.Lens,
            contentDescription = null,
            tint = AfterlensColors.ControlInactive,
            modifier = Modifier.align(Alignment.Center).size(96.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                    )
                )
                .padding(AfterlensDimens.Space16),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tally(TallyState.Live("00:42:18"))
            Spacer(Modifier.weight(1f))
            ChromeChip(text = "1080p30", mono = true, compact = true)
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(4.dp)
                .background(AfterlensColors.SignalRed)
        )
    }
}

private val HeroHeight = 360.dp

@Composable
private fun ProtocolRow(tag: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().height(40.dp),
        horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            tag,
            style = AfterlensType.Cap.copy(fontSize = 11.sp, lineHeight = 14.sp),
            color = AfterlensColors.TextTertiary,
            modifier = Modifier.width(64.dp)
        )
        Text(
            text,
            style = AfterlensType.Body.copy(fontSize = 14.sp),
            color = AfterlensColors.TextPrimary
        )
    }
    HairlineDivider()
}

/**
 * Permissions board (first run only, step 2 of 3; the Live screen is step 3): what Afterlens
 * needs, each with a live granted state and one button. Nothing here blocks: Continue and Skip
 * both go to the Live screen, which asks again where it matters.
 */
@Composable
fun PermissionsScreen(
    permissions: OnboardingPermissions,
    onAllowCamera: () -> Unit,
    onAllowNotifications: () -> Unit,
    onOpenBattery: () -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.Base)
            .safeDrawingPadding()
            .padding(start = 20.dp, end = 20.dp, top = AfterlensDimens.Space8, bottom = 32.dp)
            .testTag(OnboardingTags.PERMISSIONS)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(AfterlensDimens.MinTouchTarget),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AfterlensIconButton(
                icon = AfterlensIcons.Back,
                contentDescription = stringResource(R.string.onboarding_back),
                onClick = onBack
            )
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.onboarding_step, 2, 3),
                style = AfterlensType.Data.copy(fontSize = 12.sp),
                color = AfterlensColors.TextSecondary
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 20.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.onboarding_permissions_title),
                    style = AfterlensType.Display.copy(fontSize = 28.sp, lineHeight = 33.sp),
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    stringResource(R.string.onboarding_permissions_body),
                    style = AfterlensType.Body,
                    color = AfterlensColors.TextSecondary
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(AfterlensColors.Layer1, AfterlensShapes.Group)
            ) {
                PermissionRow(
                    icon = AfterlensIcons.Camera,
                    title = stringResource(R.string.onboarding_camera),
                    body = stringResource(R.string.onboarding_camera_body),
                    trailing = {
                        when {
                            permissions.cameraGranted -> Allowed()

                            permissions.cameraBlocked -> SecondaryButton(
                                stringResource(R.string.onboarding_open),
                                onAllowCamera,
                                size = ButtonSize.Compact
                            )

                            else -> PrimaryButton(
                                stringResource(R.string.onboarding_allow),
                                onAllowCamera,
                                size = ButtonSize.Compact
                            )
                        }
                    }
                )
                HairlineDivider()
                PermissionRow(
                    icon = AfterlensIcons.Bell,
                    title = stringResource(R.string.onboarding_notifications),
                    body = stringResource(R.string.onboarding_notifications_body),
                    trailing = {
                        if (permissions.notificationsGranted) {
                            Allowed()
                        } else {
                            PrimaryButton(
                                stringResource(R.string.onboarding_allow),
                                onAllowNotifications,
                                size = ButtonSize.Compact
                            )
                        }
                    }
                )
                HairlineDivider()
                PermissionRow(
                    icon = AfterlensIcons.Battery,
                    title = stringResource(R.string.onboarding_battery),
                    body = stringResource(
                        if (permissions.xiaomiFamily) {
                            R.string.onboarding_battery_body_xiaomi
                        } else {
                            R.string.onboarding_battery_body
                        }
                    ),
                    trailing = {
                        // Xiaomi needs more than the Android exemption, so the row stays open.
                        if (permissions.batteryUnrestricted && !permissions.xiaomiFamily) {
                            Allowed()
                        } else {
                            SecondaryButton(
                                stringResource(R.string.onboarding_open),
                                onOpenBattery,
                                size = ButtonSize.Compact
                            )
                        }
                    }
                )
                HairlineDivider()
                PermissionRow(
                    icon = AfterlensIcons.Mic,
                    title = stringResource(R.string.onboarding_microphone),
                    body = stringResource(R.string.onboarding_microphone_body),
                    muted = !permissions.microphoneGranted,
                    trailing = {
                        if (permissions.microphoneGranted) {
                            Allowed()
                        } else {
                            Text(
                                stringResource(R.string.onboarding_later),
                                style = AfterlensType.Callout,
                                color = AfterlensColors.TextTertiary
                            )
                        }
                    }
                )
            }
        }
        Column(
            modifier = Modifier.padding(top = AfterlensDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryButton(
                text = stringResource(R.string.onboarding_continue),
                onClick = onContinue,
                size = ButtonSize.Large,
                modifier = Modifier.fillMaxWidth().testTag(OnboardingTags.CONTINUE)
            )
            QuietTextButton(
                text = stringResource(R.string.onboarding_skip),
                onClick = onSkip,
                modifier = Modifier.fillMaxWidth().testTag(OnboardingTags.SKIP)
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    body: String,
    trailing: @Composable () -> Unit,
    muted: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(AfterlensDimens.Space16),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(
            icon = icon,
            size = 40.dp,
            containerColor = AfterlensColors.Layer2,
            tint = if (muted) AfterlensColors.TextSecondary else AfterlensColors.TextPrimary
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                style = AfterlensType.Body.copy(fontWeight = FontWeight.SemiBold),
                color = if (muted) AfterlensColors.TextSecondary else AfterlensColors.TextPrimary
            )
            Text(
                body,
                style = AfterlensType.Callout,
                color = if (muted) AfterlensColors.TextTertiary else AfterlensColors.TextSecondary
            )
        }
        trailing()
    }
}

/** Green check and "Allowed". */
@Composable
private fun Allowed() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            AfterlensIcons.Check,
            contentDescription = null,
            tint = AfterlensColors.Green,
            modifier = Modifier.size(14.dp)
        )
        Text(
            stringResource(R.string.onboarding_allowed),
            style = AfterlensType.Callout,
            color = AfterlensColors.Green
        )
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun WelcomePreview() {
    AfterlensTheme { WelcomeScreen(onGetStarted = {}) }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun PermissionsPreview() {
    AfterlensTheme {
        PermissionsScreen(
            permissions = OnboardingPermissions(cameraGranted = true, xiaomiFamily = true),
            onAllowCamera = {},
            onAllowNotifications = {},
            onOpenBattery = {},
            onContinue = {},
            onSkip = {},
            onBack = {}
        )
    }
}
