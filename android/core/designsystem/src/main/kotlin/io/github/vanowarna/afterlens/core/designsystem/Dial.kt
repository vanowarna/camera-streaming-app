package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val TickSpacing = 24.dp

/**
 * Snaps [value] to the nearest stop of [range] with [step] between stops. Public so view
 * models and tests use the same rounding as the dial.
 */
fun snapToStop(value: Float, range: ClosedFloatingPointRange<Float>, step: Float): Float {
    require(step > 0f) { "step must be > 0" }
    val clamped = value.coerceIn(range.start, range.endInclusive)
    val index = ((clamped - range.start) / step).roundToInt()
    return (range.start + index * step).coerceIn(range.start, range.endInclusive)
}

/**
 * Default value text: no decimals for whole steps, otherwise one; a plus sign when the range
 * goes below zero ("+0.7", "−1.3", "0"). Uses a true minus sign like the mockups.
 */
fun dialValueText(value: Float, range: ClosedFloatingPointRange<Float>, step: Float): String {
    val whole = abs(step - step.roundToInt()) < 1e-4f
    val magnitude = if (whole) {
        abs(value).roundToInt().toString()
    } else {
        String.format(Locale.ROOT, "%.1f", abs(value))
    }
    val isZero = abs(value) < step / 2f
    return when {
        isZero -> if (whole) "0" else "0.0"
        value < 0f -> "−$magnitude"
        range.start < 0f -> "+$magnitude"
        else -> magnitude
    }
}

/**
 * The Pro dial: a ruler that slides under a fixed white index. Drag sideways to change the
 * value; each stop gives a light haptic tick. TalkBack users swipe up/down to step (the dial
 * exposes a range with steps). Double-tap the value, or use the TalkBack action, to go back
 * to automatic when [onReset] is set.
 *
 * @param range the values the dial can take, e.g. -2f..2f for exposure.
 * @param step the distance between stops ("stops"), e.g. 1/3 EV. Every [majorEvery]-th stop
 *   is a long tick with a label.
 * @param label the setting's name ("Exposure"); also the spoken name.
 * @param unit shown after the value ("EV", "K"); may be empty.
 * @param valueText formats a value; defaults to [dialValueText].
 */
@Composable
fun Dial(
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    label: String,
    unit: String,
    modifier: Modifier = Modifier,
    majorEvery: Int = 3,
    valueText: (Float) -> String = { dialValueText(it, range, step) },
    onReset: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    val haptics = LocalHapticFeedback.current
    val spacingPx = with(LocalDensity.current) { TickSpacing.toPx() }
    var raw by remember { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    var lastEmitted by remember { mutableFloatStateOf(value) }
    val position = if (dragging) raw else value
    val stopCount = ((range.endInclusive - range.start) / step).roundToInt()
    val resetLabel = stringResource(R.string.ds_dial_auto)
    val shown = valueText(value)
    val dragState = rememberDraggableState { delta ->
        raw = (raw - delta / spacingPx * step).coerceIn(range.start, range.endInclusive)
        val snapped = snapToStop(raw, range, step)
        if (snapped != lastEmitted) {
            lastEmitted = snapped
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onValueChange(snapped)
        }
    }
    val measurer = rememberTextMeasurer()
    val tickLabelStyle = AfterlensType.Data.copy(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = AfterlensColors.TextTertiary
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                text = label,
                style = AfterlensType.Body.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) AfterlensColors.TextPrimary else AfterlensColors.TextDisabled,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = buildAnnotatedString {
                    append(shown)
                    if (unit.isNotEmpty()) {
                        withStyle(
                            SpanStyle(
                                fontSize = 12.sp,
                                letterSpacing = 0.sp,
                                color = AfterlensColors.TextSecondary
                            )
                        ) { append(" $unit") }
                    }
                },
                style = AfterlensType.Readout,
                color = if (enabled) AfterlensColors.TextPrimary else AfterlensColors.TextDisabled,
                modifier = if (onReset != null && enabled) {
                    Modifier.pointerInput(onReset) {
                        detectTapGestures(onDoubleTap = { onReset() })
                    }
                } else {
                    Modifier
                }
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    onDragStarted = {
                        raw = value
                        lastEmitted = value
                        dragging = true
                    },
                    onDragStopped = { dragging = false }
                )
                .semantics {
                    contentDescription = label
                    stateDescription = if (unit.isEmpty()) shown else "$shown $unit"
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = value,
                        range = range,
                        steps = (stopCount - 1).coerceAtLeast(0)
                    )
                    if (enabled) {
                        setProgress { target ->
                            val snapped = snapToStop(target, range, step)
                            if (snapped != value) onValueChange(snapped)
                            true
                        }
                    } else {
                        disabled()
                    }
                    if (onReset != null && enabled) {
                        customActions = listOf(
                            CustomAccessibilityAction(resetLabel) {
                                onReset()
                                true
                            }
                        )
                    }
                }
        ) {
            val centerX = size.width / 2f
            val tickTop = 6.dp.toPx()
            val major = 22.dp.toPx()
            val minor = 10.dp.toPx()
            val labelTop = 46.dp.toPx()
            for (k in 0..stopCount) {
                val v = range.start + k * step
                val x = centerX + (v - position) / step * spacingPx
                if (x < 0f || x > size.width) continue
                val isMajor = k % majorEvery == 0
                val w = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                drawRect(
                    color = if (isMajor) {
                        AfterlensColors.TextTertiary
                    } else {
                        AfterlensColors.TextDisabled
                    },
                    topLeft = Offset(x - w / 2f, tickTop),
                    size = Size(w, if (isMajor) major else minor)
                )
                if (isMajor) {
                    val layout = measurer.measure(valueText(v), tickLabelStyle)
                    val left = x - layout.size.width / 2f
                    if (left >= 0f && left + layout.size.width <= size.width) {
                        drawText(layout, topLeft = Offset(left, labelTop))
                    }
                }
            }
            // The fixed index: a 2 dp white line with a small triangle under it.
            val indexColor =
                if (enabled) AfterlensColors.TextPrimary else AfterlensColors.TextDisabled
            val lineHeight = 36.dp.toPx()
            drawRect(
                color = indexColor,
                topLeft = Offset(centerX - 1.dp.toPx(), 0f),
                size = Size(2.dp.toPx(), lineHeight)
            )
            val half = 5.dp.toPx()
            val triangle = Path().apply {
                moveTo(centerX, lineHeight)
                lineTo(centerX + half, lineHeight + 6.dp.toPx())
                lineTo(centerX - half, lineHeight + 6.dp.toPx())
                close()
            }
            drawPath(triangle, color = indexColor)
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun DialPreview() {
    AfterlensTheme {
        var ev by remember { mutableFloatStateOf(2f / 3f) }
        Column(Modifier.background(AfterlensColors.Base).padding(16.dp)) {
            Dial(
                value = ev,
                onValueChange = { ev = it },
                range = -2f..2f,
                step = 1f / 3f,
                label = "Exposure",
                unit = "EV",
                onReset = { ev = 0f }
            )
        }
    }
}
