package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** What the record button shows. */
enum class RecordButtonState {
    /** Ready: red disc. A tap starts the stream. */
    STANDBY,

    /** Busy starting: grey ring with a white arc, dim disc. Taps are ignored. */
    STARTING,

    /** On air: red rounded square. A tap stops the stream. */
    LIVE,

    /** Cannot start (no camera permission, no network...): grey ring and disc. */
    DISABLED
}

/**
 * The only round control in the app (76 dp): disc = start, square = stop, like every video
 * camera. One tap always does what the shape says; there is no long-press.
 *
 * @param contentDescription overrides the spoken label ("Start streaming" / "Stop streaming").
 */
@Composable
fun RecordButton(
    state: RecordButtonState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val label = contentDescription ?: stringResource(
        when (state) {
            RecordButtonState.STANDBY -> R.string.ds_record_start
            RecordButtonState.STARTING -> R.string.ds_record_starting
            RecordButtonState.LIVE -> R.string.ds_record_stop
            RecordButtonState.DISABLED -> R.string.ds_record_unavailable
        }
    )
    val clickable = state == RecordButtonState.STANDBY || state == RecordButtonState.LIVE
    val reduceMotion = rememberReduceMotion()
    val arcAngle = if (state == RecordButtonState.STARTING && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "record-starting")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "record-arc"
        )
        angle
    } else {
        0f
    }
    Canvas(
        modifier = modifier
            .size(AfterlensDimens.RecordButton)
            .clip(CircleShape)
            .clickable(enabled = clickable, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = label }
    ) {
        val ringWidth = 3.dp.toPx()
        val ringRadius = (size.minDimension - ringWidth) / 2f
        val ringColor = when (state) {
            RecordButtonState.STANDBY, RecordButtonState.LIVE -> AfterlensColors.TextPrimary

            RecordButtonState.STARTING,
            RecordButtonState.DISABLED -> AfterlensColors.ControlInactive
        }
        drawCircle(color = ringColor, radius = ringRadius, style = Stroke(ringWidth))
        when (state) {
            RecordButtonState.STANDBY -> drawCircle(
                color = AfterlensColors.SignalRed,
                radius = size.minDimension / 2f - ringWidth - 5.dp.toPx()
            )

            RecordButtonState.DISABLED -> drawCircle(
                color = AfterlensColors.Hairline,
                radius = size.minDimension / 2f - ringWidth - 5.dp.toPx()
            )

            RecordButtonState.LIVE -> {
                val side = 28.dp.toPx()
                drawRoundRect(
                    color = AfterlensColors.SignalRed,
                    topLeft = Offset(center.x - side / 2f, center.y - side / 2f),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
            }

            RecordButtonState.STARTING -> {
                drawCircle(color = AfterlensColors.SignalRedDim, radius = 26.dp.toPx())
                val inset = ringWidth / 2f
                drawArc(
                    color = AfterlensColors.TextPrimary,
                    startAngle = 225f + arcAngle,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - ringWidth, size.height - ringWidth),
                    style = Stroke(ringWidth)
                )
            }
        }
    }
}

@Preview
@Composable
private fun RecordButtonPreview() {
    AfterlensTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            RecordButtonState.entries.forEach { RecordButton(state = it, onClick = {}) }
        }
    }
}
