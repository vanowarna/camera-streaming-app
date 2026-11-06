package io.github.vanowarna.afterlens.feature.live

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.model.ServerConfig
import io.github.vanowarna.afterlens.core.stream.Endpoints

/** The RTSP login shown on the Connect sheet. */
data class LoginInfo(val username: String, val password: String)

/**
 * Inserts the login into an `rtsp://host:port/path` URL: `rtsp://user:pass@host:port/path`.
 * VLC and most NVRs accept this form, and the generated passwords need no escaping.
 */
fun urlWithLogin(url: String, login: LoginInfo): String {
    val scheme = "rtsp://"
    if (!url.startsWith(scheme)) return url
    return "$scheme${login.username}:${login.password}@${url.removePrefix(scheme)}"
}

/**
 * How to connect a viewer (P5-T04, doc 15 screen 4): QR code and address per network, the login,
 * copy buttons and "new password". Screenshots are blocked while it is open (FLAG_SECURE).
 */
@Composable
fun ConnectSheet(
    endpoints: List<String>,
    login: LoginInfo,
    canRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onDismiss: () -> Unit,
    httpPort: Int = ServerConfig.DEFAULT_HTTP_PORT
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            securePolicy = SecureFlagPolicy.SecureOn
        )
    ) {
        val context = LocalContext.current
        var showPassword by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AfterlensColors.BgBase)
                .safeDrawingPadding()
                .padding(AfterlensDimens.ScreenMargin)
                .verticalScroll(rememberScrollState())
                .testTag(LiveScreenTags.CONNECT_SHEET)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(bottom = AfterlensDimens.Space8)
            ) {
                Text(
                    stringResource(R.string.connect_title),
                    style = AfterlensType.Title,
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) {
                    Text(
                        stringResource(R.string.connect_close),
                        color = AfterlensColors.TextSecondary
                    )
                }
            }
            Text(
                stringResource(R.string.connect_body),
                style = AfterlensType.Body,
                color = AfterlensColors.TextSecondary
            )

            Spacer(Modifier.height(AfterlensDimens.Space8))
            Text(
                stringResource(R.string.connect_latency_tip),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextTertiary
            )

            if (endpoints.isEmpty()) {
                Spacer(Modifier.height(AfterlensDimens.Space16))
                Text(
                    stringResource(R.string.connect_start_first),
                    style = AfterlensType.Body,
                    color = AfterlensColors.StatusAmber
                )
            }
            endpoints.forEach { url ->
                val full = urlWithLogin(url, login)
                Spacer(Modifier.height(AfterlensDimens.Space24))
                QrCode(full, Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(AfterlensDimens.Space8))
                Text(
                    url,
                    style = AfterlensType.ReadoutSmall,
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.testTag(LiveScreenTags.ENDPOINT)
                )
                OutlinedButton(onClick = { copy(context, full, sensitive = true) }) {
                    Text(
                        stringResource(R.string.connect_copy_link),
                        color = AfterlensColors.TextPrimary
                    )
                }
                // Snapshot and MJPEG (F-10, F-11): same login, typed into the viewer, not the URL.
                listOf(
                    R.string.connect_snapshot to "snapshot.jpg",
                    R.string.connect_mjpeg to "mjpeg"
                ).forEach { (label, file) ->
                    val httpUrl = Endpoints.httpUrlFor(url, httpPort, file) ?: return@forEach
                    Spacer(Modifier.height(AfterlensDimens.Space8))
                    Label(stringResource(label))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            httpUrl,
                            style = AfterlensType.ReadoutSmall,
                            color = AfterlensColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { copy(context, httpUrl, sensitive = false) }) {
                            Text(
                                stringResource(R.string.connect_copy),
                                color = AfterlensColors.TextSecondary
                            )
                        }
                    }
                }
            }
            if (endpoints.isNotEmpty()) {
                Spacer(Modifier.height(AfterlensDimens.Space8))
                Text(
                    stringResource(R.string.connect_home_assistant_hint),
                    style = AfterlensType.Caption,
                    color = AfterlensColors.TextTertiary
                )
            }

            Spacer(Modifier.height(AfterlensDimens.Space24))
            Label(stringResource(R.string.connect_username))
            Value(login.username)
            Spacer(Modifier.height(AfterlensDimens.Space12))
            Label(stringResource(R.string.connect_password))
            Value(if (showPassword) login.password else "•".repeat(login.password.length))
            Row(horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)) {
                TextButton(onClick = { showPassword = !showPassword }) {
                    Text(
                        stringResource(
                            if (showPassword) R.string.connect_hide else R.string.connect_show
                        ),
                        color = AfterlensColors.TextSecondary
                    )
                }
                TextButton(onClick = { copy(context, login.password, sensitive = true) }) {
                    Text(
                        stringResource(R.string.connect_copy),
                        color = AfterlensColors.TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(AfterlensDimens.Space24))
            OutlinedButton(onClick = onRegenerate, enabled = canRegenerate) {
                Text(
                    stringResource(R.string.connect_new_password),
                    color = AfterlensColors.TextPrimary
                )
            }
            Text(
                stringResource(
                    if (canRegenerate) {
                        R.string.connect_new_password_hint
                    } else {
                        R.string.connect_stop_first
                    }
                ),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextTertiary
            )
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = AfterlensType.Caption, color = AfterlensColors.TextTertiary)
}

@Composable
private fun Value(text: String) {
    Text(text, style = AfterlensType.ReadoutLarge, color = AfterlensColors.TextPrimary)
}

/** Copies [text]; [sensitive] hides it from the clipboard preview on Android 13+. */
private fun copy(context: Context, text: String, sensitive: Boolean) {
    val clip = ClipData.newPlainText("Afterlens", text)
    if (sensitive) {
        clip.description.extras = PersistableBundle().apply {
            val key = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClipDescription.EXTRA_IS_SENSITIVE
            } else {
                "android.content.extra.IS_SENSITIVE"
            }
            putBoolean(key, true)
        }
    }
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}
