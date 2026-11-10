package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Collects the rows of a [ListGroup]; call [item] once per row. */
class ListGroupScope internal constructor() {
    internal val items = mutableListOf<@Composable () -> Unit>()

    /** Adds one row. Hairlines are drawn between rows automatically. */
    fun item(content: @Composable () -> Unit) {
        items += content
    }
}

/**
 * A rounded (12 dp) group of rows on Layer1 with hairlines between them, optionally under an
 * upper-case section label. Rows are added with `item { ListRow(...) }`.
 *
 * ```
 * ListGroup(label = "Network") {
 *     item { ListRow("RTSP port", value = "8554", valueMono = true) }
 *     item { SwitchRow("Dim after 30 s while live", checked, onCheckedChange = { ... }) }
 * }
 * ```
 *
 * @param containerColor Layer1 on the Base background (default); Layer2 inside a sheet.
 */
@Composable
fun ListGroup(
    modifier: Modifier = Modifier,
    label: String? = null,
    labelTrailing: String? = null,
    containerColor: Color = AfterlensColors.Layer1,
    content: ListGroupScope.() -> Unit
) {
    val scope = ListGroupScope().apply(content)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (label != null) SectionLabel(label, trailing = labelTrailing)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(AfterlensShapes.Group)
                .background(containerColor)
        ) {
            scope.items.forEachIndexed { index, row ->
                key(index) { row() }
                if (index < scope.items.lastIndex) HairlineDivider()
            }
        }
    }
}

/** A full-width 1 dp hairline. */
@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(AfterlensDimens.Hairline)
            .background(AfterlensColors.Hairline)
    )
}

/**
 * Upper-case section label ("THIS CAMERA", "LINKS") with an optional mono note at the end
 * ("Wi-Fi · 192.168.1.42"). Pass the text in sentence case; it is upper-cased here.
 */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text.uppercase(),
            style = AfterlensType.Label,
            color = AfterlensColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = AfterlensType.Data.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = AfterlensColors.TextSecondary,
                maxLines = 1
            )
        }
    }
}

/**
 * A list row. Variants by parameters:
 * - value + chevron: `ListRow("Name", value = "Kitchen", showChevron = true, onClick = ...)`
 * - title + subtitle: `ListRow("Battery and autostart", subtitle = "...", subtitleColor = Amber)`
 * - destructive: `ListRow("New password", destructive = true, onClick = ...)`
 * - anything else at the end: pass [trailing] (a button, a [CompactSegmentedControl]).
 *
 * Rows are 52 dp high (64 dp with a subtitle) with 16 dp side padding.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = AfterlensColors.TextSecondary,
    subtitleMono: Boolean = false,
    value: String? = null,
    valueMono: Boolean = false,
    showChevron: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val clickable = if (onClick != null) {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    RowFrame(modifier = modifier.then(clickable), hasSubtitle = subtitle != null) {
        if (leading != null) leading()
        RowTexts(
            title = title,
            titleColor = when {
                !enabled -> AfterlensColors.TextDisabled
                destructive -> AfterlensColors.SignalRedText
                else -> AfterlensColors.TextPrimary
            },
            subtitle = subtitle,
            subtitleColor = if (enabled) subtitleColor else AfterlensColors.TextDisabled,
            subtitleMono = subtitleMono,
            modifier = Modifier.weight(1f)
        )
        if (value != null) {
            Text(
                text = value,
                style = if (valueMono) {
                    AfterlensType.Data.copy(fontSize = 14.sp)
                } else {
                    AfterlensType.Body
                },
                color = AfterlensColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) trailing()
        if (showChevron) {
            Icon(
                AfterlensIcons.ChevronRight,
                contentDescription = null,
                tint = AfterlensColors.TextTertiary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * A row whose whole area toggles an [AfterlensSwitch] (TalkBack reads it as one switch).
 * Use [subtitleMono] for a live preview value ("Kitchen 2026-11-10 14:03:27").
 */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleMono: Boolean = false,
    enabled: Boolean = true
) {
    RowFrame(
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange
        ),
        hasSubtitle = subtitle != null
    ) {
        RowTexts(
            title = title,
            titleColor = if (enabled) AfterlensColors.TextPrimary else AfterlensColors.TextDisabled,
            subtitle = subtitle,
            subtitleColor =
                if (enabled) AfterlensColors.TextSecondary else AfterlensColors.TextDisabled,
            subtitleMono = subtitleMono,
            modifier = Modifier.weight(1f)
        )
        AfterlensSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** A rounded square holding an icon, used at the start of rows (viewers, permissions). */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    containerColor: Color = AfterlensColors.Hairline,
    tint: Color = AfterlensColors.TextPrimary
) {
    Box(
        modifier = modifier
            .size(size)
            .background(containerColor, RoundedCornerShape(if (size > 36.dp) 10.dp else 8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/**
 * A small status dot: green round = healthy, amber square = needs attention (the shape
 * differs so colour is never the only signal).
 */
@Composable
fun StatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    square: Boolean = false,
    size: Dp = 6.dp
) {
    Box(
        modifier
            .size(size)
            .background(color, if (square) RoundedCornerShape(2.dp) else CircleShape)
    )
}

@Composable
private fun RowFrame(
    modifier: Modifier,
    hasSubtitle: Boolean,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (hasSubtitle) 64.dp else 52.dp)
            .padding(horizontal = 16.dp, vertical = if (hasSubtitle) 10.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun RowTexts(
    title: String,
    titleColor: Color,
    subtitle: String?,
    subtitleColor: Color,
    subtitleMono: Boolean,
    modifier: Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = title, style = AfterlensType.Body, color = titleColor)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = if (subtitleMono) {
                    AfterlensType.Data.copy(fontSize = 12.sp)
                } else {
                    AfterlensType.Caption
                },
                color = subtitleColor
            )
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun ListGroupPreview() {
    AfterlensTheme {
        Column(
            modifier = Modifier.background(AfterlensColors.Base).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            var steady by remember { mutableStateOf(true) }
            ListGroup(label = "This camera") {
                item { ListRow("Camera name", value = "Kitchen", showChevron = true, onClick = {}) }
                item {
                    SwitchRow(
                        "Steady picture",
                        checked = steady,
                        onCheckedChange = { steady = it },
                        subtitle = "Smooths shake; crops slightly"
                    )
                }
                item { ListRow("New password", destructive = true, onClick = {}) }
            }
            ListGroup(label = "Network") {
                item { ListRow("RTSP port", value = "8554", valueMono = true) }
                item {
                    ListRow(
                        "Battery and autostart",
                        subtitle = "Xiaomi limits background apps: 2 steps left",
                        subtitleColor = AfterlensColors.Amber,
                        showChevron = true,
                        onClick = {}
                    )
                }
                item {
                    ListRow(
                        "192.168.1.20",
                        subtitle = "RTSP/TCP · 1:12:40 · 3.1 GB",
                        subtitleMono = true,
                        leading = { IconTile(AfterlensIcons.Monitor) },
                        trailing = {
                            OutlineButton("Disconnect", {}, size = ButtonSize.Compact)
                        }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusDot(AfterlensColors.Green)
                StatusDot(AfterlensColors.Amber, square = true)
            }
        }
    }
}
