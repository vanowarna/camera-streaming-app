package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One cell of a [SignalStrip].
 *
 * @param caption upper-case mono caption ("FPS", "MB/S", "TEMP").
 * @param value the reading ("30.0"); always mono.
 * @param dot optional status dot before the value (Green healthy, Amber warm).
 * @param sparkline optional recent values drawn as a small line next to the value.
 * @param weight share of the strip's width when it fills the width.
 */
data class SignalCell(
    val caption: String,
    val value: String,
    val dot: Color? = null,
    val sparkline: List<Float>? = null,
    val weight: Float = 1f
)

/**
 * The live readouts over the bottom of the picture: translucent (Base 78 %), 46 dp, cells
 * split by faint dividers. Portrait fills the width (cells share it by [SignalCell.weight]);
 * landscape uses `fillWidth = false` so cells hug their content.
 */
@Composable
fun SignalStrip(cells: List<SignalCell>, modifier: Modifier = Modifier, fillWidth: Boolean = true) {
    Row(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .height(46.dp)
            .clip(AfterlensShapes.SmallButton)
            .background(AfterlensColors.ChromeScrimStrong)
    ) {
        cells.forEachIndexed { index, cell ->
            val cellModifier = if (fillWidth) Modifier.weight(cell.weight) else Modifier
            Row(
                modifier = cellModifier
                    .fillMaxHeight()
                    .semantics(mergeDescendants = true) {}
                    .padding(horizontal = if (fillWidth) 10.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        cell.caption.uppercase(),
                        style = AfterlensType.Cap,
                        color = AfterlensColors.TextSecondary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (cell.dot != null) StatusDot(cell.dot)
                        Text(
                            cell.value,
                            style = AfterlensType.Data,
                            color = AfterlensColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                }
                if (cell.sparkline != null) {
                    Sparkline(cell.sparkline, Modifier.size(width = 52.dp, height = 20.dp))
                }
            }
            if (index < cells.lastIndex) {
                Box(
                    Modifier
                        .width(AfterlensDimens.Hairline)
                        .fillMaxHeight()
                        .background(AfterlensColors.ChromeDivider)
                )
            }
        }
    }
}

/** A small line chart of recent values, scaled between their min and max. Decorative. */
@Composable
fun Sparkline(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = AfterlensColors.TextBody
) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val min = values.min()
        val max = values.max()
        val span = (max - min).takeIf { it > 0f } ?: 1f
        val stroke = 1.4.dp.toPx()
        val usable = size.height - stroke
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * step
            val y = stroke / 2f + usable * (1f - (v - min) / span)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = color, style = Stroke(width = stroke))
    }
}

/**
 * A translucent chip over the picture (Base 72 %, radius 6): "2 watching", the quality line
 * "1080p · 30 fps · H.264", "Wi-Fi" with a dot. Tappable when [onClick] is set.
 *
 * @param mono use Geist Mono (for numbers and formats).
 * @param compact 28 dp instead of 32 dp (landscape top row).
 */
@Composable
fun ChromeChip(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    dot: Color? = null,
    mono: Boolean = false,
    compact: Boolean = false
) {
    val click = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .height(if (compact) 28.dp else 32.dp)
            .clip(AfterlensShapes.Chip)
            .background(AfterlensColors.ChromeScrim)
            .then(click)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot != null) StatusDot(dot)
        if (leadingIcon != null) {
            Icon(
                leadingIcon,
                contentDescription = null,
                tint = AfterlensColors.TextPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = text,
            style = if (mono) {
                AfterlensType.Data.copy(fontSize = 12.sp, lineHeight = 16.sp)
            } else {
                AfterlensType.Callout
            },
            color = AfterlensColors.TextPrimary,
            maxLines = 1
        )
        if (trailingIcon != null) {
            Icon(
                trailingIcon,
                contentDescription = null,
                tint = AfterlensColors.TextSecondary,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

/**
 * Small translucent brightness histogram (default 108 × 54 dp) for the Pro screen.
 *
 * @param bins relative heights 0..1, darkest first (16 bins in the mockup).
 * @param contentDescription what it shows, e.g. "Histogram, most tones in the midrange".
 */
@Composable
fun Histogram(
    bins: List<Float>,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val described = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Canvas(
        modifier
            .size(width = 108.dp, height = 54.dp)
            .then(described)
            .clip(AfterlensShapes.Chip)
            .background(AfterlensColors.ChromeScrim)
            .padding(6.dp)
    ) {
        if (bins.isEmpty()) return@Canvas
        val gap = 2.dp.toPx()
        val barWidth = (size.width - gap * (bins.size - 1)) / bins.size
        bins.forEachIndexed { i, v ->
            val h = size.height * v.coerceIn(0f, 1f)
            drawRect(
                color = AfterlensColors.TextSecondary,
                topLeft = Offset(i * (barWidth + gap), size.height - h),
                size = Size(barWidth, h)
            )
        }
    }
}

/**
 * A control-deck button: 52 dp rounded-12 square (Layer2) with a 22 dp icon and a caption
 * under it ("Connect", "Flip", "Dim"). With `showLabel = false` (landscape rail) the label
 * is only spoken.
 */
@Composable
fun DeckButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    enabled: Boolean = true
) {
    Column(
        modifier = modifier
            .width(64.dp)
            .clip(AfterlensShapes.Group)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { if (!showLabel) contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .size(AfterlensDimens.DeckButton)
                .background(AfterlensColors.Layer2, AfterlensShapes.Group),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) AfterlensColors.TextPrimary else AfterlensColors.TextDisabled,
                modifier = Modifier.size(AfterlensDimens.IconSize)
            )
        }
        if (showLabel) {
            Text(
                label,
                style = AfterlensType.Caption,
                color =
                    if (enabled) AfterlensColors.TextSecondary else AfterlensColors.TextDisabled,
                maxLines = 1
            )
        }
    }
}

/**
 * One tab of the Pro control strip: mono caption over a mono value ("EV" / "+0.7"), white
 * underline when selected. Set [valueDimmed] when the value is automatic ("A").
 */
@Composable
fun ReadoutTab(
    caption: String,
    value: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    valueDimmed: Boolean = false
) {
    Column(
        modifier = modifier
            .height(56.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .drawBehind {
                if (selected) {
                    val h = 2.dp.toPx()
                    drawRect(
                        color = AfterlensColors.TextPrimary,
                        topLeft = Offset(0f, size.height - h),
                        size = Size(size.width, h)
                    )
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
    ) {
        Text(
            caption.uppercase(),
            style = AfterlensType.Cap,
            color = if (selected) AfterlensColors.TextPrimary else AfterlensColors.TextSecondary
        )
        Text(
            value,
            style = AfterlensType.Data.copy(fontWeight = FontWeight.Normal),
            color = if (valueDimmed) AfterlensColors.TextSecondary else AfterlensColors.TextPrimary,
            maxLines = 1
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun VideoChromePreview() {
    AfterlensTheme {
        Column(
            modifier = Modifier.background(Color(0xFF4A4038)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChromeChip("2 watching", onClick = {}, leadingIcon = AfterlensIcons.Eye)
                ChromeChip("Wi-Fi", dot = AfterlensColors.Green, mono = true)
                Histogram(
                    listOf(8, 14, 22, 36, 58, 80, 96, 88, 70, 54, 40, 30, 22, 14, 10, 6)
                        .map { it / 100f }
                )
            }
            ChromeChip(
                "1080p · 30 fps · H.264",
                onClick = {},
                trailingIcon = AfterlensIcons.ChevronDown,
                mono = true
            )
            SignalStrip(
                listOf(
                    SignalCell("FPS", "30.0"),
                    SignalCell(
                        "MB/S",
                        "6.0",
                        sparkline = listOf(13f, 12f, 13f, 8f, 9f, 6f, 10f, 8f, 9f),
                        weight = 1.7f
                    ),
                    SignalCell("SIZE", "1080p", weight = 1.2f),
                    SignalCell("TEMP", "36°", dot = AfterlensColors.Green)
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth().background(AfterlensColors.Base),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DeckButton(AfterlensIcons.Qr, "Connect", onClick = {})
                DeckButton(AfterlensIcons.Flip, "Flip", onClick = {})
                DeckButton(AfterlensIcons.Moon, "Dim", onClick = {})
            }
            Row(Modifier.fillMaxWidth().background(AfterlensColors.Base)) {
                ReadoutTab("Zoom", "1.0×", false, onClick = {}, modifier = Modifier.weight(1f))
                ReadoutTab("EV", "+0.7", true, onClick = {}, modifier = Modifier.weight(1f))
                ReadoutTab(
                    "ISO",
                    "A",
                    false,
                    onClick = {},
                    modifier = Modifier.weight(1f),
                    valueDimmed = true
                )
            }
        }
    }
}
