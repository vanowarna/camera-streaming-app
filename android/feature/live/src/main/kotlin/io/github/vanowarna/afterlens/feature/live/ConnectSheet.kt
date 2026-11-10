package io.github.vanowarna.afterlens.feature.live

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import io.github.vanowarna.afterlens.core.designsystem.AfterlensSwitch
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ButtonSize
import io.github.vanowarna.afterlens.core.designsystem.CompactSegmentedControl
import io.github.vanowarna.afterlens.core.designsystem.DestructiveTextButton
import io.github.vanowarna.afterlens.core.designsystem.LinkRow
import io.github.vanowarna.afterlens.core.designsystem.ListGroup
import io.github.vanowarna.afterlens.core.designsystem.Notice
import io.github.vanowarna.afterlens.core.designsystem.NoticeKind
import io.github.vanowarna.afterlens.core.designsystem.QuietTextButton
import io.github.vanowarna.afterlens.core.designsystem.SheetScaffold
import io.github.vanowarna.afterlens.core.designsystem.StatusDot
import io.github.vanowarna.afterlens.core.model.MdnsNames
import io.github.vanowarna.afterlens.core.model.ServerConfig
import io.github.vanowarna.afterlens.core.stream.Endpoints
import kotlinx.coroutines.delay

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

/** The host of an `rtsp://host:port/path` URL ("192.168.1.42"), or the URL itself. */
internal fun hostOf(url: String): String = url.substringAfter("://")
    .substringBefore('/')
    .substringAfterLast('@')
    .let { authority ->
        if (authority.startsWith('[')) {
            authority.substringBefore(']') + "]"
        } else {
            authority.substringBefore(':')
        }
    }
    .ifEmpty { url }

/**
 * How to connect a viewer (P9 Connect board, F-04/F-06/F-10/F-11): a QR code (with or without
 * the password), the RTSP, MJPEG and snapshot links per address, the Digest login, the mDNS
 * name and "New password". Screenshots are blocked while it is open (FLAG_SECURE) and copied
 * secrets are marked sensitive, so the clipboard preview hides them.
 *
 * @param endpoints the RTSP URLs while live (one per network); empty when not streaming
 * @param canRegenerate a new password is only allowed while not streaming
 * @param cameraName the camera name from Settings, for the "Discoverable as" line
 */
@Composable
fun ConnectSheet(
    endpoints: List<String>,
    login: LoginInfo,
    canRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onDismiss: () -> Unit,
    httpPort: Int = ServerConfig.DEFAULT_HTTP_PORT,
    cameraName: String = ""
) {
    LiveSheet(onDismiss = onDismiss, secure = true) { close ->
        val context = LocalContext.current
        var includePassword by rememberSaveable { mutableStateOf(true) }
        var addressIndex by rememberSaveable { mutableIntStateOf(0) }
        var copied by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(copied) {
            if (copied != null) {
                delay(COPIED_MILLIS)
                copied = null
            }
        }
        val onCopy: (key: String, text: String, sensitive: Boolean) -> Unit =
            { key, text, sensitive ->
                copy(context, text, sensitive)
                copied = key
            }

        SheetScaffold(
            title = stringResource(R.string.sheet_connect_title),
            onClose = { close(onDismiss) },
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .testTag(LiveScreenTags.CONNECT_SHEET)
        ) {
            if (endpoints.isEmpty()) {
                Notice(
                    kind = NoticeKind.INFO,
                    title = stringResource(R.string.sheet_connect_not_live_title),
                    body = stringResource(R.string.sheet_connect_not_live_body)
                )
            } else {
                val url = endpoints[addressIndex.coerceIn(endpoints.indices)]
                QrBlock(
                    url = url,
                    login = login,
                    includePassword = includePassword,
                    onIncludePassword = { includePassword = it }
                )
                if (endpoints.size > 1) {
                    AddressPicker(
                        hosts = endpoints.map(::hostOf),
                        selected = addressIndex.coerceIn(endpoints.indices),
                        onSelect = { addressIndex = it }
                    )
                }
                LinksGroup(
                    url = url,
                    login = login,
                    httpPort = httpPort,
                    trailing = if (endpoints.size > 1) {
                        hostOf(url)
                    } else {
                        stringResource(R.string.sheet_connect_links_wifi, hostOf(url))
                    },
                    copied = copied,
                    onCopy = onCopy
                )
            }
            LoginGroup(login = login, copied = copied, onCopy = onCopy)
            Footer(
                live = endpoints.isNotEmpty(),
                cameraName = cameraName,
                canRegenerate = canRegenerate,
                onRegenerate = onRegenerate
            )
        }
    }
}

@Composable
private fun QrBlock(
    url: String,
    login: LoginInfo,
    includePassword: Boolean,
    onIncludePassword: (Boolean) -> Unit
) {
    val qrText = if (includePassword) urlWithLogin(url, login) else url
    val qrLabel = stringResource(
        if (includePassword) {
            R.string.sheet_connect_qr_with_login
        } else {
            R.string.sheet_connect_qr_without_login
        }
    )
    Row(
        modifier = Modifier.fillMaxWidth().height(QrCard),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // White card, 10 dp quiet zone: scanners need the contrast even in the dark theme.
        QrCode(
            text = qrText,
            modifier = Modifier
                .clip(AfterlensShapes.Button)
                .semantics { contentDescription = qrLabel },
            size = QrCard - QrPadding * 2,
            padding = QrPadding
        )
        Column(
            modifier = Modifier.weight(1f).padding(top = 2.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.sheet_connect_scan_title),
                style = AfterlensType.Body.copy(
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp
                ),
                color = AfterlensColors.TextPrimary
            )
            Text(
                stringResource(
                    if (includePassword) {
                        R.string.sheet_connect_scan_with_login
                    } else {
                        R.string.sheet_connect_scan_without_login
                    }
                ),
                style = AfterlensType.Callout,
                color = AfterlensColors.TextSecondary
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = includePassword,
                        role = Role.Switch,
                        onValueChange = onIncludePassword
                    ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.sheet_connect_include_password),
                    style = AfterlensType.Callout,
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                AfterlensSwitch(checked = includePassword, onCheckedChange = null)
            }
        }
    }
}

/** Shown only with more than one address (Wi-Fi and hotspot, Ethernet, …). */
@Composable
private fun AddressPicker(hosts: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.sheet_connect_address),
            style = AfterlensType.Callout,
            color = AfterlensColors.TextSecondary
        )
        Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            CompactSegmentedControl(
                options = hosts,
                selectedIndex = selected,
                onSelect = onSelect,
                containerColor = AfterlensColors.Layer2
            )
        }
    }
}

@Composable
private fun LinksGroup(
    url: String,
    login: LoginInfo,
    httpPort: Int,
    trailing: String,
    copied: String?,
    onCopy: (key: String, text: String, sensitive: Boolean) -> Unit
) {
    val mjpeg = Endpoints.httpUrlFor(url, httpPort, "mjpeg")
    val snapshot = Endpoints.httpUrlFor(url, httpPort, "snapshot.jpg")
    val rtspCaption = stringResource(R.string.sheet_connect_rtsp)
    val mjpegCaption = stringResource(R.string.sheet_connect_mjpeg)
    val snapshotCaption = stringResource(R.string.sheet_connect_snapshot)
    ListGroup(
        label = stringResource(R.string.sheet_connect_links),
        labelTrailing = trailing,
        containerColor = AfterlensColors.Layer2
    ) {
        item {
            // The RTSP link is copied with the login inside (as before P9), so it is sensitive.
            LinkRow(
                caption = rtspCaption,
                url = url,
                copied = copied == KEY_RTSP,
                onCopy = { onCopy(KEY_RTSP, urlWithLogin(url, login), true) },
                modifier = Modifier.testTag(LiveScreenTags.ENDPOINT),
                primary = true
            )
        }
        // MJPEG and snapshot (F-10, F-11): same login, typed into the viewer, not the URL.
        if (mjpeg != null) {
            item {
                LinkRow(
                    caption = mjpegCaption,
                    url = mjpeg,
                    copied = copied == KEY_MJPEG,
                    onCopy = { onCopy(KEY_MJPEG, mjpeg, false) }
                )
            }
        }
        if (snapshot != null) {
            item {
                LinkRow(
                    caption = snapshotCaption,
                    url = snapshot,
                    copied = copied == KEY_SNAPSHOT,
                    onCopy = { onCopy(KEY_SNAPSHOT, snapshot, false) }
                )
            }
        }
    }
}

@Composable
private fun LoginGroup(
    login: LoginInfo,
    copied: String?,
    onCopy: (key: String, text: String, sensitive: Boolean) -> Unit
) {
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val userLabel = stringResource(R.string.sheet_connect_user)
    val passwordLabel = stringResource(R.string.sheet_connect_password)
    val hiddenLabel = stringResource(R.string.sheet_connect_password_hidden)
    val showLabel = stringResource(
        if (showPassword) R.string.sheet_connect_hide else R.string.sheet_connect_show
    )
    val copyLabel = stringResource(R.string.sheet_connect_copy)
    val copyPasswordLabel = stringResource(R.string.sheet_connect_copy_password)
    val copiedLabel = stringResource(R.string.sheet_connect_copied)
    ListGroup(
        label = stringResource(R.string.sheet_connect_login),
        containerColor = AfterlensColors.Layer2
    ) {
        item {
            LoginRow(label = userLabel) {
                Text(
                    login.username,
                    style = LoginValueStyle,
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            LoginRow(label = passwordLabel) {
                Text(
                    // A fixed count of dots, so the hidden password does not reveal its length.
                    if (showPassword) login.password else HIDDEN_PASSWORD,
                    style = if (showPassword) {
                        LoginValueStyle
                    } else {
                        LoginValueStyle.copy(letterSpacing = 1.7.sp)
                    },
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (showPassword) {
                                Modifier
                            } else {
                                Modifier.semantics { contentDescription = hiddenLabel }
                            }
                        )
                )
                TextAction(text = showLabel, onClick = { showPassword = !showPassword })
                if (copied == KEY_PASSWORD) {
                    Text(
                        copiedLabel,
                        style = AfterlensType.Callout,
                        color = AfterlensColors.Green,
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                } else {
                    TextAction(
                        text = copyLabel,
                        onClick = { onCopy(KEY_PASSWORD, login.password, true) },
                        spoken = copyPasswordLabel
                    )
                }
            }
        }
    }
}

@Composable
private fun LoginRow(label: String, value: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 12.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = AfterlensType.Callout,
            color = AfterlensColors.TextSecondary,
            modifier = Modifier.width(LoginLabelWidth)
        )
        value()
    }
}

/** The underlined text button of the login rows ("Show", "Copy"). */
@Composable
private fun TextAction(text: String, onClick: () -> Unit, spoken: String? = null) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(AfterlensShapes.Chip)
            .clickable(role = Role.Button, onClick = onClick)
            .then(
                if (spoken != null) {
                    Modifier.semantics { contentDescription = spoken }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = AfterlensType.Callout.copy(textDecoration = TextDecoration.Underline),
            color = AfterlensColors.TextPrimary
        )
    }
}

@Composable
private fun Footer(
    live: Boolean,
    cameraName: String,
    canRegenerate: Boolean,
    onRegenerate: () -> Unit
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val serviceName = remember(cameraName) {
        MdnsNames.serviceName(cameraName.ifBlank { null }, Build.MODEL)
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Round green = announced now; the grey dot means "only while live".
                StatusDot(if (live) AfterlensColors.Green else AfterlensColors.TextTertiary)
                Text(
                    stringResource(
                        if (live) {
                            R.string.sheet_connect_discoverable
                        } else {
                            R.string.sheet_connect_discoverable_later
                        },
                        serviceName
                    ),
                    style = AfterlensType.Caption,
                    color = AfterlensColors.TextSecondary
                )
            }
            if (!confirming) {
                DestructiveTextButton(
                    text = stringResource(R.string.sheet_connect_new_password),
                    onClick = { confirming = true },
                    size = ButtonSize.Small,
                    enabled = canRegenerate
                )
            }
        }
        if (!canRegenerate) {
            Text(
                stringResource(R.string.sheet_connect_stop_first),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextTertiary
            )
        } else if (confirming) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AfterlensColors.Layer2, AfterlensShapes.Group)
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.sheet_connect_new_password_confirm),
                    style = AfterlensType.Callout,
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp)
                )
                QuietTextButton(
                    text = stringResource(R.string.sheet_connect_cancel),
                    onClick = { confirming = false },
                    size = ButtonSize.Compact
                )
                DestructiveTextButton(
                    text = stringResource(R.string.sheet_connect_new_password_change),
                    onClick = {
                        confirming = false
                        onRegenerate()
                    },
                    size = ButtonSize.Compact
                )
            }
        }
    }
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

private val QrCard = 148.dp
private val QrPadding = 10.dp
private val LoginLabelWidth = 84.dp
private val LoginValueStyle = AfterlensType.Data.copy(fontSize = 14.sp)
private const val HIDDEN_PASSWORD = "••••••••••••"
private const val COPIED_MILLIS = 2_000L
private const val KEY_RTSP = "rtsp"
private const val KEY_MJPEG = "mjpeg"
private const val KEY_SNAPSHOT = "snapshot"
private const val KEY_PASSWORD = "password"
