package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** What the tally (on-air light) shows. */
sealed interface TallyState {
    /** Not streaming: outlined grey square, "STANDBY". */
    data object Standby : TallyState

    /** Start was pressed and the stream is coming up. */
    data object Starting : TallyState

    /**
     * On air: solid red chip, white square, "LIVE" and the running time.
     * @param timecode e.g. "01:24:07"; null hides it.
     */
    data class Live(val timecode: String? = null) : TallyState

    /**
     * The stream broke and is being restarted automatically: amber.
     * @param attempt the current try (1-based), [max] the limit; null hides "2/5".
     */
    data class Reconnecting(val attempt: Int? = null, val max: Int? = null) : TallyState

    /** The stream stopped because of a problem (error, killed by the system): red outline. */
    data object Stopped : TallyState
}

/**
 * The tally: a 28 dp chip that says whether the camera is on air. Red is never the only
 * signal; every state has its own word and shape. It never blinks.
 *
 * @param label overrides the state word (pass the screen's own string resource); it is shown
 *   in upper case and is also the start of the spoken description.
 */
@Composable
fun Tally(state: TallyState, modifier: Modifier = Modifier, label: String? = null) {
    val word = label ?: stringResource(
        when (state) {
            TallyState.Standby -> R.string.ds_tally_standby
            TallyState.Starting -> R.string.ds_tally_starting
            is TallyState.Live -> R.string.ds_tally_live
            is TallyState.Reconnecting -> R.string.ds_tally_reconnecting
            TallyState.Stopped -> R.string.ds_tally_stopped
        }
    )
    val detail: String? = when (state) {
        is TallyState.Live -> state.timecode

        is TallyState.Reconnecting ->
            if (state.attempt != null &&
                state.max != null
            ) {
                "${state.attempt}/${state.max}"
            } else {
                null
            }

        else -> null
    }
    val spokenDetail: String? = when (state) {
        is TallyState.Reconnecting ->
            if (state.attempt != null && state.max != null) {
                stringResource(R.string.ds_tally_attempt, state.attempt, state.max)
            } else {
                null
            }

        else -> detail
    }
    val spoken = if (spokenDetail == null) word else "$word, $spokenDetail"
    val colors = tallyColors(state)
    val shape = AfterlensShapes.Chip
    val base = modifier
        .semantics { contentDescription = spoken }
        .height(AfterlensDimens.TallyHeight)
    val framed = if (colors.border != null) {
        base.border(1.5.dp, colors.border, shape)
    } else {
        base.background(colors.fill, shape)
    }
    Row(
        modifier = framed.padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TallyMark(state, colors.mark)
        Text(
            text = word.uppercase(),
            style = AfterlensType.Label.copy(
                fontWeight = if (state is TallyState.Live) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = colors.text,
            maxLines = 1
        )
        if (detail != null) {
            Text(
                text = detail,
                style = AfterlensType.Data.copy(
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = colors.text,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TallyMark(state: TallyState, color: Color) {
    val markShape = RoundedCornerShape(2.dp)
    when (state) {
        TallyState.Standby, TallyState.Starting -> Box(
            Modifier.size(7.dp).border(1.5.dp, color, markShape)
        )

        TallyState.Stopped -> Icon(
            AfterlensIcons.Alert,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp)
        )

        is TallyState.Live, is TallyState.Reconnecting -> Box(
            Modifier.size(7.dp).background(color, markShape)
        )
    }
}

private data class TallyColors(
    val fill: Color,
    val border: Color?,
    val mark: Color,
    val text: Color
)

private fun tallyColors(state: TallyState): TallyColors = when (state) {
    TallyState.Standby -> TallyColors(
        fill = AfterlensColors.Layer2,
        border = null,
        mark = AfterlensColors.TextSecondary,
        text = AfterlensColors.TextSecondary
    )

    TallyState.Starting -> TallyColors(
        fill = AfterlensColors.Layer2,
        border = null,
        mark = AfterlensColors.TextPrimary,
        text = AfterlensColors.TextPrimary
    )

    is TallyState.Live -> TallyColors(
        fill = AfterlensColors.SignalRed,
        border = null,
        mark = Color.White,
        text = Color.White
    )

    is TallyState.Reconnecting -> TallyColors(
        fill = AfterlensColors.AmberSurface,
        border = null,
        mark = AfterlensColors.Amber,
        text = AfterlensColors.Amber
    )

    TallyState.Stopped -> TallyColors(
        fill = Color.Transparent,
        border = AfterlensColors.SignalRed,
        mark = AfterlensColors.SignalRedText,
        text = AfterlensColors.SignalRedText
    )
}

/**
 * The 3 dp signal line under the top bar (and along the top edge of the picture in
 * landscape): red while live, amber while reconnecting, absent (0 dp) otherwise.
 */
@Composable
fun TallyLine(state: TallyState, modifier: Modifier = Modifier) {
    val color = when (state) {
        is TallyState.Live -> AfterlensColors.SignalRed
        is TallyState.Reconnecting -> AfterlensColors.Amber
        else -> null
    }
    if (color != null) {
        Box(
            modifier
                .fillMaxWidth()
                .height(AfterlensDimens.SignalLine)
                .background(color)
        )
    }
}

@Preview
@Composable
private fun TallyPreview() {
    AfterlensTheme {
        Column(
            modifier = Modifier.background(AfterlensColors.Base).padding(16.dp).width(260.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Tally(TallyState.Standby)
            Tally(TallyState.Starting)
            Tally(TallyState.Live("01:24:07"))
            Tally(TallyState.Reconnecting(attempt = 2, max = 5))
            Tally(TallyState.Stopped)
            TallyLine(TallyState.Live())
            TallyLine(TallyState.Reconnecting())
        }
    }
}
