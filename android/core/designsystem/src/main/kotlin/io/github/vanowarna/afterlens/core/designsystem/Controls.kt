package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A row of equal segments, one selected (white fill). Use for presets ("Saver · Balanced ·
 * Sharp · Custom"). Segments share the width; keep labels to one short word.
 *
 * @param containerColor the track; Layer2 on a Layer1 sheet (default).
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = AfterlensColors.Layer2
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AfterlensShapes.Button)
            .background(containerColor)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Segment(
                text = option,
                selected = selected,
                enabled = enabled,
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f).height(36.dp),
                shape = RoundedCornerShape(7.dp),
                mono = false
            )
        }
    }
}

/**
 * The small mono variant that sits at the end of a list row (codec "H.264 · H.265", keyframe
 * "1 s · 2 s · 4 s"). Wraps its content; 30 dp segments on a Base-coloured track.
 */
@Composable
fun CompactSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = AfterlensColors.Base
) {
    Row(
        modifier = modifier
            .clip(AfterlensShapes.SmallButton)
            .background(containerColor)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { index, option ->
            Segment(
                text = option,
                selected = index == selectedIndex,
                enabled = enabled,
                onClick = { onSelect(index) },
                modifier = Modifier.height(30.dp),
                shape = AfterlensShapes.Chip,
                mono = true
            )
        }
    }
}

@Composable
private fun Segment(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    shape: RoundedCornerShape,
    mono: Boolean
) {
    val reduceMotion = rememberReduceMotion()
    val fill by animateColorAsState(
        targetValue = if (selected) AfterlensColors.TextPrimary else Color.Transparent,
        animationSpec = pressSpec(reduceMotion),
        label = "segment-fill"
    )
    val textColor = when {
        !enabled -> AfterlensColors.TextDisabled
        selected -> AfterlensColors.OnPrimary
        else -> AfterlensColors.TextSecondary
    }
    val style = if (mono) {
        AfterlensType.Data.copy(
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
        )
    } else {
        AfterlensType.Callout.copy(
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = if (mono) 10.dp else 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = style,
            color = textColor,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * On/off switch (44 × 26). On is a white track with a black thumb; red is never used for
 * selection. Pass `onCheckedChange = null` when the whole row is the toggle (see [SwitchRow]).
 */
@Composable
fun AfterlensSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val reduceMotion = rememberReduceMotion()
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = pressSpec(reduceMotion),
        label = "switch-thumb"
    )
    val track = when {
        !enabled -> AfterlensColors.Layer2
        checked -> AfterlensColors.TextPrimary
        else -> AfterlensColors.LineStrong
    }
    val thumb = when {
        !enabled -> AfterlensColors.ControlInactive
        checked -> AfterlensColors.Base
        else -> AfterlensColors.TextSecondary
    }
    val interaction = if (onCheckedChange != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(interaction)
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(track),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .background(thumb, CircleShape)
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun ControlsPreview() {
    AfterlensTheme {
        Column(
            modifier = Modifier.background(AfterlensColors.Layer1).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            var preset by remember { mutableIntStateOf(1) }
            SegmentedControl(
                options = listOf("Saver", "Balanced", "Sharp", "Custom"),
                selectedIndex = preset,
                onSelect = { preset = it }
            )
            var codec by remember { mutableIntStateOf(0) }
            CompactSegmentedControl(
                options = listOf("H.264", "H.265"),
                selectedIndex = codec,
                onSelect = { codec = it }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                var on by remember { mutableStateOf(true) }
                AfterlensSwitch(checked = on, onCheckedChange = { on = it })
                AfterlensSwitch(checked = false, onCheckedChange = {})
                AfterlensSwitch(checked = false, onCheckedChange = {}, enabled = false)
            }
        }
    }
}
