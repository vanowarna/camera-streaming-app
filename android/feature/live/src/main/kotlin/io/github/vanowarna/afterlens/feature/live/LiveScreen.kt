package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.TallyPill
import io.github.vanowarna.afterlens.core.designsystem.TallyState
import io.github.vanowarna.afterlens.core.model.ServerConfig

private const val EXAMPLE_URL =
    "rtsp://<phone-ip>:${ServerConfig.DEFAULT_RTSP_PORT}/${ServerConfig.DEFAULT_PATH}"

/** Test tags used by UI tests. */
object LiveScreenTags {
    const val ROOT = "live_screen"
    const val TALLY = "live_tally"
}

/**
 * The primary screen (doc 15, screen 2). Phase 1 shows the standby state only;
 * the camera preview and START/STOP arrive in Phase 3.
 */
@Composable
fun LiveScreen(modifier: Modifier = Modifier, extraContent: @Composable () -> Unit = {}) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.BgBase)
            .safeDrawingPadding()
            .padding(AfterlensDimens.ScreenMargin)
            .testTag(LiveScreenTags.ROOT)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.live_wordmark),
                style = AfterlensType.Label,
                color = AfterlensColors.TextPrimary
            )
            TallyPill(
                state = TallyState.STANDBY,
                label = stringResource(R.string.live_tally_standby),
                modifier = Modifier.testTag(LiveScreenTags.TALLY)
            )
        }
        Spacer(Modifier.height(AfterlensDimens.Space12))
        HorizontalDivider(
            thickness = AfterlensDimens.Hairline,
            color = AfterlensColors.LineHairline
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(R.string.live_placeholder_title),
            style = AfterlensType.Title,
            color = AfterlensColors.TextPrimary
        )
        Spacer(Modifier.height(AfterlensDimens.Space8))
        Text(
            text = stringResource(R.string.live_placeholder_body),
            style = AfterlensType.Body,
            color = AfterlensColors.TextSecondary
        )
        Spacer(Modifier.height(AfterlensDimens.Space24))
        Text(
            text = stringResource(R.string.live_default_url_label),
            style = AfterlensType.Label,
            color = AfterlensColors.TextTertiary
        )
        Text(
            text = EXAMPLE_URL,
            style = AfterlensType.ReadoutSmall,
            color = AfterlensColors.TextSecondary
        )
        Spacer(Modifier.weight(1f))
        extraContent()
    }
}

@Preview
@Composable
private fun LiveScreenPreview() {
    AfterlensTheme { LiveScreen() }
}
