package io.github.vanowarna.afterlens.feature.live

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIcons
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ButtonSize
import io.github.vanowarna.afterlens.core.designsystem.IconTile
import io.github.vanowarna.afterlens.core.designsystem.ListGroup
import io.github.vanowarna.afterlens.core.designsystem.OutlineButton
import io.github.vanowarna.afterlens.core.designsystem.SectionLabel
import io.github.vanowarna.afterlens.core.designsystem.SheetScaffold
import io.github.vanowarna.afterlens.core.designsystem.StatusDot
import io.github.vanowarna.afterlens.core.model.BlockedAddress
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import java.util.Date
import kotlinx.coroutines.delay

/** One poll of the Viewers sheet: the viewers, blocked addresses, the time, the upload rate. */
private class ViewersSnapshot(
    val viewers: List<ViewerInfo>,
    val blocked: List<BlockedAddress>,
    val atMillis: Long,
    val rateBps: Long?
)

/**
 * Who is watching (F-15, P9 Viewers board): a half-height sheet, so the picture stays visible,
 * with each viewer's address, protocol, time connected and data sent, a Disconnect button, the
 * total upload, and the addresses blocked after wrong passwords. [loadViewers] and
 * [loadBlocked] are polled every second while the sheet is open.
 */
@Composable
fun ViewersSheet(
    loadViewers: () -> List<ViewerInfo>,
    onDisconnect: (id: String) -> Unit,
    loadBlocked: () -> List<BlockedAddress> = { emptyList() },
    onDismiss: () -> Unit
) {
    LiveSheet(onDismiss = onDismiss) {
        val snapshot by produceState(
            initialValue = ViewersSnapshot(
                viewers = loadViewers(),
                blocked = loadBlocked(),
                atMillis = System.currentTimeMillis(),
                rateBps = null
            )
        ) {
            while (true) {
                delay(POLL_MILLIS)
                val previous = value
                val now = System.currentTimeMillis()
                val viewers = loadViewers()
                value = ViewersSnapshot(
                    viewers = viewers,
                    blocked = loadBlocked(),
                    atMillis = now,
                    rateBps = uploadRateBps(
                        previousBytes = previous.viewers.associate { it.id to it.bytesSent },
                        previousAtMillis = previous.atMillis,
                        current = viewers,
                        nowMillis = now
                    )
                )
            }
        }
        val count = snapshot.viewers.size
        val rate = snapshot.rateBps
        SheetScaffold(
            title = stringResource(R.string.sheet_viewers_title),
            onClose = null,
            modifier = Modifier
                .fillMaxHeight(HALF_HEIGHT)
                .testTag(LiveScreenTags.VIEWERS_SHEET),
            headerTrailing = {
                Text(
                    count.toString(),
                    style = AfterlensType.Data.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    color = AfterlensColors.TextSecondary
                )
                if (rate != null && count > 0) {
                    Text(
                        stringResource(R.string.sheet_viewers_total, formatRate(rate)),
                        style = AfterlensType.Data.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = AfterlensColors.TextSecondary
                    )
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (snapshot.viewers.isEmpty()) {
                    Text(
                        stringResource(R.string.sheet_viewers_none),
                        style = AfterlensType.Callout,
                        color = AfterlensColors.TextSecondary
                    )
                } else {
                    ViewersGroup(snapshot.viewers, snapshot.atMillis, onDisconnect)
                }
                val blocked = snapshot.blocked.filter { it.blockedUntilMillis > snapshot.atMillis }
                if (blocked.isNotEmpty()) BlockedList(blocked)
            }
            Text(
                stringResource(R.string.sheet_viewers_tip),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextTertiary
            )
        }
    }
}

@Composable
private fun ViewersGroup(
    viewers: List<ViewerInfo>,
    nowMillis: Long,
    onDisconnect: (id: String) -> Unit
) {
    ListGroup(containerColor = AfterlensColors.Layer2) {
        viewers.forEach { viewer ->
            item { ViewerRow(viewer, nowMillis, onDisconnect = { onDisconnect(viewer.id) }) }
        }
    }
}

@Composable
private fun ViewerRow(viewer: ViewerInfo, nowMillis: Long, onDisconnect: () -> Unit) {
    val disconnectLabel = stringResource(R.string.sheet_viewers_disconnect_label, viewer.address)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)
            .testTag(LiveScreenTags.VIEWER_ROW),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(if (isWebViewer(viewer)) AfterlensIcons.Globe else AfterlensIcons.Monitor)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                viewer.address,
                style = AfterlensType.Data.copy(fontSize = 14.sp),
                color = AfterlensColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                viewerMeta(viewer, nowMillis),
                style = AfterlensType.Data.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = AfterlensColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlineButton(
            text = stringResource(R.string.sheet_viewers_disconnect),
            onClick = onDisconnect,
            size = ButtonSize.Compact,
            modifier = Modifier
                .semantics { contentDescription = disconnectLabel }
                .testTag(LiveScreenTags.VIEWER_DISCONNECT)
        )
    }
}

@Composable
private fun BlockedList(blocked: List<BlockedAddress>) {
    val context = LocalContext.current
    // The phone's own 12/24-hour setting.
    val timeFormat = remember(context) { DateFormat.getTimeFormat(context) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(stringResource(R.string.sheet_viewers_blocked))
        blocked.forEach { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AfterlensColors.Layer2, AfterlensShapes.Group)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Amber square: needs attention (shape, not only colour).
                StatusDot(AfterlensColors.Amber, square = true, size = 8.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        entry.address,
                        style = AfterlensType.Data.copy(fontSize = 14.sp),
                        color = AfterlensColors.TextPrimary
                    )
                    Text(
                        pluralStringResource(
                            R.plurals.sheet_viewers_blocked_detail,
                            LOCKOUT_FAILURES,
                            LOCKOUT_FAILURES,
                            timeFormat.format(Date(entry.blockedUntilMillis))
                        ),
                        style = AfterlensType.Caption,
                        color = AfterlensColors.TextSecondary
                    )
                }
            }
        }
    }
}

private const val POLL_MILLIS = 1_000L

/** Share of the screen the sheet takes, so the live picture stays visible above it. */
private const val HALF_HEIGHT = 0.6f

/** Wrong logins before a lockout: the default of `AuthThrottle` in :core:security (doc 07 §3). */
private const val LOCKOUT_FAILURES = 10
