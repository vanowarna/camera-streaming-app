package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The stream link with its protocol tag and a Copy button (56 dp, Layer2). After a copy, show
 * `copied = true` for about 2 s: the button turns into a green check and "Copied", which
 * TalkBack announces.
 *
 * @param tag short protocol tag, e.g. "RTSP".
 * @param url shown in mono, ellipsized at the end.
 */
@Composable
fun LinkField(
    tag: String,
    url: String,
    copied: Boolean,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = AfterlensColors.Layer2
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(containerColor, AfterlensShapes.Button)
            .padding(start = 14.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = tag,
            style = AfterlensType.Cap.copy(letterSpacing = 0.sp),
            color = AfterlensColors.TextSecondary,
            modifier = Modifier
                .border(
                    AfterlensDimens.Hairline,
                    AfterlensColors.LineStrong,
                    RoundedCornerShape(4.dp)
                )
                .padding(horizontal = 6.dp, vertical = 3.dp)
        )
        Text(
            text = url,
            style = AfterlensType.Data,
            color = AfterlensColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        CopyAction(copied = copied, onCopy = onCopy, primary = true)
    }
}

/**
 * One link inside a [ListGroup] (Connect sheet): what it is for, the mono URL, and a Copy
 * button. Make the first (main) link [primary]; the others get an outline button.
 */
@Composable
fun LinkRow(
    caption: String,
    url: String,
    copied: Boolean,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(caption, style = AfterlensType.Caption, color = AfterlensColors.TextSecondary)
            Text(
                text = url,
                style = AfterlensType.Data,
                color = AfterlensColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CopyAction(copied = copied, onCopy = onCopy, primary = primary)
    }
}

@Composable
private fun CopyAction(copied: Boolean, onCopy: () -> Unit, primary: Boolean) {
    if (copied) {
        Row(
            modifier = Modifier
                .height(40.dp)
                .padding(horizontal = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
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
                stringResource(R.string.ds_copied),
                style = AfterlensType.Callout,
                color = AfterlensColors.Green
            )
        }
    } else if (primary) {
        PrimaryButton(stringResource(R.string.ds_copy), onCopy, size = ButtonSize.Small)
    } else {
        OutlineButton(stringResource(R.string.ds_copy), onCopy, size = ButtonSize.Compact)
    }
}

@Preview(widthDp = 360)
@Composable
private fun LinksPreview() {
    AfterlensTheme {
        Column(
            modifier = Modifier.background(AfterlensColors.Layer1).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LinkField("RTSP", "rtsp://192.168.1.42:8554/live", copied = false, onCopy = {})
            LinkField("RTSP", "rtsp://192.168.1.42:8554/live", copied = true, onCopy = {})
            ListGroup(
                label = "Links",
                labelTrailing = "Wi-Fi · 192.168.1.42",
                containerColor = AfterlensColors.Layer2
            ) {
                item {
                    LinkRow(
                        "VLC, OBS, recorders",
                        "rtsp://192.168.1.42:8554/live",
                        copied = false,
                        onCopy = {},
                        primary = true
                    )
                }
                item {
                    LinkRow("Web browser", "http://192.168.1.42:8080/mjpeg", false, onCopy = {})
                }
            }
        }
    }
}
