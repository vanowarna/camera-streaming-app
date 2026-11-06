package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import io.github.vanowarna.afterlens.core.model.formatDataSize
import kotlinx.coroutines.delay

/** What the Viewers sheet shows: the viewers and the time they were read. */
private class ViewersSnapshot(val viewers: List<ViewerInfo>, val atMillis: Long)

/**
 * Who is watching (F-15, doc 15): IP, protocol, time connected and data sent per viewer, with a
 * Disconnect button. [loadViewers] is polled every second while the sheet is open.
 */
@Composable
fun ViewersSheet(
    loadViewers: () -> List<ViewerInfo>,
    onDisconnect: (id: String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val snapshot by produceState(
            initialValue = ViewersSnapshot(loadViewers(), System.currentTimeMillis())
        ) {
            while (true) {
                delay(POLL_MILLIS)
                value = ViewersSnapshot(loadViewers(), System.currentTimeMillis())
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AfterlensColors.BgBase)
                .safeDrawingPadding()
                .padding(AfterlensDimens.ScreenMargin)
                .verticalScroll(rememberScrollState())
                .testTag(LiveScreenTags.VIEWERS_SHEET)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(bottom = AfterlensDimens.Space8)
            ) {
                Text(
                    stringResource(R.string.viewers_title),
                    style = AfterlensType.Title,
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) {
                    Text(
                        stringResource(R.string.viewers_close),
                        color = AfterlensColors.TextSecondary
                    )
                }
            }
            Text(
                stringResource(R.string.viewers_body),
                style = AfterlensType.Body,
                color = AfterlensColors.TextSecondary
            )
            Spacer(Modifier.height(AfterlensDimens.Space16))
            if (snapshot.viewers.isEmpty()) {
                Text(
                    stringResource(R.string.viewers_none),
                    style = AfterlensType.Body,
                    color = AfterlensColors.TextTertiary
                )
            }
            snapshot.viewers.forEach { viewer ->
                ViewerRow(viewer, snapshot.atMillis, onDisconnect = { onDisconnect(viewer.id) })
                Spacer(Modifier.height(AfterlensDimens.Space8))
            }
        }
    }
}

@Composable
private fun ViewerRow(viewer: ViewerInfo, nowMillis: Long, onDisconnect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                AfterlensDimens.Hairline,
                AfterlensColors.LineHairline,
                RoundedCornerShape(AfterlensDimens.RadiusMedium)
            )
            .padding(AfterlensDimens.Space12)
            .testTag(LiveScreenTags.VIEWER_ROW)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                viewer.address,
                style = AfterlensType.ReadoutSmall,
                color = AfterlensColors.TextPrimary
            )
            Text(
                stringResource(
                    R.string.viewers_details,
                    viewer.protocol,
                    formatUptime(nowMillis - viewer.connectedAtMillis),
                    formatDataSize(viewer.bytesSent)
                ),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextSecondary
            )
        }
        OutlinedButton(
            onClick = onDisconnect,
            modifier = Modifier
                .heightIn(min = AfterlensDimens.MinTouchTarget)
                .testTag(LiveScreenTags.VIEWER_DISCONNECT)
        ) {
            Text(
                stringResource(R.string.viewers_disconnect),
                style = AfterlensType.Label,
                color = AfterlensColors.AccentRed
            )
        }
    }
}

private const val POLL_MILLIS = 1_000L
