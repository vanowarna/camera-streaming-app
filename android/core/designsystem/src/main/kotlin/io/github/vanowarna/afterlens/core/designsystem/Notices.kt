package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** How serious a [Notice] is; it sets the colour of the side bar. */
enum class NoticeKind {
    /** Amber bar: the app adapted ("Phone is warm"). */
    WARNING,

    /** Red bar: streaming stopped or cannot work ("Android stopped the stream"). */
    CRITICAL,

    /** White bar: something the user should do ("No Wi-Fi", "Camera is busy"). */
    INFO
}

/** Style of the one fix button inside a [Notice]. */
enum class NoticeActionStyle { PRIMARY, OUTLINE }

/**
 * A problem card: one cause, one fix. 3 dp coloured side bar, a bold title, a plain-words body
 * and at most one action button.
 */
@Composable
fun Notice(
    kind: NoticeKind,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionStyle: NoticeActionStyle = NoticeActionStyle.PRIMARY
) {
    val bar = when (kind) {
        NoticeKind.WARNING -> AfterlensColors.Amber
        NoticeKind.CRITICAL -> AfterlensColors.SignalRed
        NoticeKind.INFO -> AfterlensColors.TextPrimary
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(AfterlensColors.Layer1, AfterlensShapes.Group)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .width(AfterlensDimens.SignalLine)
                .fillMaxHeight()
                .background(bar, RoundedCornerShape(2.dp))
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = AfterlensType.Body.copy(
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = AfterlensColors.TextPrimary
                )
                Text(
                    text = body,
                    style = AfterlensType.Callout,
                    color = AfterlensColors.TextSecondary
                )
            }
            if (actionLabel != null && onAction != null) {
                when (actionStyle) {
                    NoticeActionStyle.PRIMARY ->
                        PrimaryButton(actionLabel, onAction, size = ButtonSize.Compact)

                    NoticeActionStyle.OUTLINE ->
                        OutlineButton(actionLabel, onAction, size = ButtonSize.Compact)
                }
            }
        }
    }
}

/**
 * A short white confirmation ("Link copied") shown centred above the controls for about 2 s.
 * TalkBack announces it. The screen owns showing and hiding it (e.g. AnimatedVisibility with
 * a fade).
 */
@Composable
fun ConfirmationToast(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = AfterlensIcons.Check
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .background(AfterlensColors.TextPrimary, AfterlensShapes.Button)
            .padding(horizontal = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = AfterlensColors.OnPrimary,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = text,
            style = AfterlensType.Callout.copy(fontWeight = FontWeight.Medium),
            color = AfterlensColors.OnPrimary,
            maxLines = 1
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun NoticesPreview() {
    AfterlensTheme {
        Column(
            modifier = Modifier.background(AfterlensColors.Base).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Notice(NoticeKind.WARNING, "Phone is warm", "Lowered to 15 fps to keep streaming.")
            Notice(
                NoticeKind.CRITICAL,
                "Android stopped the stream",
                "Allow unrestricted battery use so it keeps running.",
                actionLabel = "Fix battery setting",
                onAction = {}
            )
            Notice(
                NoticeKind.INFO,
                "Camera is busy",
                "Another app has it. Close that app, then try again.",
                actionLabel = "Try again",
                onAction = {},
                actionStyle = NoticeActionStyle.OUTLINE
            )
            ConfirmationToast("Link copied")
        }
    }
}
