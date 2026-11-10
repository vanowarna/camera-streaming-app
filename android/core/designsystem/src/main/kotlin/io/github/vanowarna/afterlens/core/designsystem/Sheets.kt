package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** The 36 × 4 dp handle at the top of a sheet. */
@Composable
fun SheetGrabber(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width = 36.dp, height = 4.dp)
            .background(AfterlensColors.ControlInactive, RoundedCornerShape(2.dp))
    )
}

/**
 * Sheet title row: Title-style heading, optional [trailing] content (a mono count, a hint
 * "Used from the next start"), and a 36 dp close button when [onClose] is set.
 */
@Composable
fun SheetHeader(
    title: String,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = AfterlensType.Title,
            color = AfterlensColors.TextPrimary,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (trailing != null) trailing()
        if (onClose != null) {
            AfterlensIconButton(
                icon = AfterlensIcons.Close,
                contentDescription = stringResource(R.string.ds_close),
                onClick = onClose,
                filled = true
            )
        }
    }
}

/**
 * The look of a bottom sheet: Layer1, 22 dp top corners, grabber, [SheetHeader], then
 * [content] in a column with 16 dp gaps. Put it inside Material's `ModalBottomSheet` with
 * `dragHandle = null` and `containerColor = AfterlensColors.Layer1`, or draw it directly over
 * the picture. While live, keep sheets at half height so the picture stays visible.
 */
@Composable
fun SheetScaffold(
    title: String,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(AfterlensColors.Layer1, AfterlensShapes.SheetTop)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SheetGrabber(Modifier.align(Alignment.CenterHorizontally))
        SheetHeader(title = title, onClose = onClose, trailing = headerTrailing)
        content()
    }
}

/**
 * Icon-only button. [filled] = 36 dp Layer2 square with a 14 dp icon (sheet close);
 * otherwise a 44 dp transparent target with a 22 dp icon (back, settings). Both keep a 48 dp
 * touch area.
 */
@Composable
fun AfterlensIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true
) {
    val shape = if (filled) AfterlensShapes.SmallButton else AfterlensShapes.Button
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(if (filled) 36.dp else 44.dp)
            .clip(shape)
            .background(if (filled) AfterlensColors.Layer2 else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) AfterlensColors.TextPrimary else AfterlensColors.TextDisabled,
            modifier = Modifier.size(if (filled) 14.dp else AfterlensDimens.IconSize)
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun SheetPreview() {
    AfterlensTheme {
        Box(Modifier.background(AfterlensColors.VideoBlack).padding(top = 24.dp)) {
            SheetScaffold(title = "Connect", onClose = {}) {
                Text(
                    "Sheet content",
                    style = AfterlensType.Body,
                    color = AfterlensColors.TextSecondary
                )
                AfterlensIconButton(AfterlensIcons.Back, contentDescription = "Back", onClick = {})
            }
        }
    }
}
