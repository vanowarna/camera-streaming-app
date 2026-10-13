package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** The states of the tally (LIVE) indicator, doc 15 §4. */
enum class TallyState { STANDBY, LIVE, RECONNECTING, ERROR }

/**
 * The tally pill shows whether the camera is on air. Red is never the only signal:
 * every state has its own label text (doc 15 §7).
 */
@Composable
fun TallyPill(state: TallyState, label: String, modifier: Modifier = Modifier) {
    val (fill, outline, dot, textColor) = when (state) {
        TallyState.STANDBY -> PillColors(
            Color.Transparent,
            AfterlensColors.LineStrong,
            AfterlensColors.TextTertiary,
            AfterlensColors.TextSecondary
        )

        TallyState.LIVE -> PillColors(
            AfterlensColors.AccentRedDim,
            AfterlensColors.AccentRed,
            AfterlensColors.AccentRed,
            AfterlensColors.TextPrimary
        )

        TallyState.RECONNECTING -> PillColors(
            Color.Transparent,
            AfterlensColors.StatusAmber,
            AfterlensColors.StatusAmber,
            AfterlensColors.StatusAmber
        )

        TallyState.ERROR -> PillColors(
            Color.Transparent,
            AfterlensColors.AccentRed,
            AfterlensColors.AccentRed,
            AfterlensColors.AccentRed
        )
    }
    val shape = RoundedCornerShape(AfterlensDimens.RadiusSmall)
    Row(
        modifier = modifier
            .semantics { contentDescription = label }
            .background(fill, shape)
            .border(AfterlensDimens.Hairline, outline, shape)
            .padding(horizontal = AfterlensDimens.Space8, vertical = AfterlensDimens.Space4),
        horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).background(dot, CircleShape))
        Text(text = label.uppercase(), style = AfterlensType.Label, color = textColor)
    }
}

private data class PillColors(val fill: Color, val outline: Color, val dot: Color, val text: Color)

@Preview
@Composable
private fun TallyPillPreview() {
    AfterlensTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TallyPill(TallyState.STANDBY, "Standby")
            TallyPill(TallyState.LIVE, "Live")
            TallyPill(TallyState.RECONNECTING, "Reconnecting")
            TallyPill(TallyState.ERROR, "Error")
        }
    }
}
