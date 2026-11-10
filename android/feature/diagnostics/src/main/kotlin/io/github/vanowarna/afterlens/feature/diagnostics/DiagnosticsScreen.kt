package io.github.vanowarna.afterlens.feature.diagnostics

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.vanowarna.afterlens.core.designsystem.Tally
import io.github.vanowarna.afterlens.core.designsystem.TallyState
import io.github.vanowarna.afterlens.core.stream.StreamState

object DiagnosticsTags {
    const val START = "diag_start"
    const val STOP = "diag_stop"
    const val STATE = "diag_state"
    const val ENDPOINT = "diag_endpoint"
    const val SHARE_REPORT = "diag_share_report"
}

/**
 * Debug/diagnostics screen (doc 02 F-19): the synthetic test-pattern stream (P2-T06) and a
 * shareable report with logs (P6-T03).
 */
@Composable
fun DiagnosticsScreen(
    state: StreamState,
    testPatternAvailable: Boolean,
    onStartTestPattern: () -> Unit,
    onStop: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onShareReport: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.BgBase)
            .safeDrawingPadding()
            .padding(AfterlensDimens.ScreenMargin)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.diag_title),
                style = AfterlensType.Title,
                color = AfterlensColors.TextPrimary
            )
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.diag_back), color = AfterlensColors.TextSecondary)
            }
        }
        HorizontalDivider(
            thickness = AfterlensDimens.Hairline,
            color = AfterlensColors.LineHairline
        )
        Spacer(Modifier.height(AfterlensDimens.Space16))

        Text(
            stringResource(R.string.diag_test_pattern_title),
            style = AfterlensType.Label,
            color = AfterlensColors.TextPrimary
        )
        Spacer(Modifier.height(AfterlensDimens.Space4))
        Text(
            stringResource(R.string.diag_test_pattern_body),
            style = AfterlensType.Body,
            color = AfterlensColors.TextSecondary
        )
        Spacer(Modifier.height(AfterlensDimens.Space16))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.diag_state),
                style = AfterlensType.Label,
                color = AfterlensColors.TextTertiary
            )
            Spacer(Modifier.padding(AfterlensDimens.Space4))
            Tally(
                state = state.toTally(),
                label = stringResource(state.labelRes()),
                modifier = Modifier.testTag(DiagnosticsTags.STATE)
            )
        }
        if (state is StreamState.Error) {
            Spacer(Modifier.height(AfterlensDimens.Space8))
            Text(
                "${state.error.code}: ${state.error.detail}",
                style = AfterlensType.ReadoutSmall,
                color = AfterlensColors.AccentRed
            )
        }
        Spacer(Modifier.height(AfterlensDimens.Space16))

        if (!testPatternAvailable) {
            Text(
                stringResource(R.string.diag_debug_only),
                style = AfterlensType.Body,
                color = AfterlensColors.TextTertiary
            )
        } else if (state is StreamState.Live || state is StreamState.Starting) {
            OutlinedButton(onClick = onStop, modifier = Modifier.testTag(DiagnosticsTags.STOP)) {
                Text(stringResource(R.string.diag_stop), color = AfterlensColors.TextPrimary)
            }
        } else {
            Button(
                onClick = onStartTestPattern,
                modifier = Modifier.testTag(DiagnosticsTags.START),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AfterlensColors.AccentRed,
                    contentColor = AfterlensColors.TextPrimary
                )
            ) {
                Text(stringResource(R.string.diag_start))
            }
        }

        Spacer(Modifier.height(AfterlensDimens.Space24))
        Text(
            stringResource(R.string.diag_report_title),
            style = AfterlensType.Label,
            color = AfterlensColors.TextPrimary
        )
        Text(
            stringResource(R.string.diag_report_body),
            style = AfterlensType.Body,
            color = AfterlensColors.TextSecondary
        )
        OutlinedButton(
            onClick = onShareReport,
            modifier = Modifier.testTag(DiagnosticsTags.SHARE_REPORT)
        ) {
            Text(stringResource(R.string.diag_report_share), color = AfterlensColors.TextPrimary)
        }

        if (state is StreamState.Live) {
            Spacer(Modifier.height(AfterlensDimens.Space24))
            Text(
                stringResource(R.string.diag_addresses),
                style = AfterlensType.Label,
                color = AfterlensColors.TextTertiary
            )
            SelectionContainer {
                Column {
                    state.endpoints.forEach { url ->
                        Text(
                            url,
                            style = AfterlensType.ReadoutLarge,
                            color = AfterlensColors.TextPrimary,
                            modifier = Modifier.testTag(DiagnosticsTags.ENDPOINT)
                        )
                    }
                }
            }
            Spacer(Modifier.height(AfterlensDimens.Space16))
            Text(
                stringResource(R.string.diag_clients),
                style = AfterlensType.Label,
                color = AfterlensColors.TextTertiary
            )
            Text(
                state.clients.size.toString(),
                style = AfterlensType.ReadoutLarge,
                color = AfterlensColors.TextPrimary
            )
            state.clients.forEach {
                Text(
                    it.address,
                    style = AfterlensType.ReadoutSmall,
                    color = AfterlensColors.TextSecondary
                )
            }
        }
    }
}

private fun StreamState.toTally(): TallyState = when (this) {
    StreamState.Idle, StreamState.Stopping -> TallyState.Standby
    is StreamState.Starting -> TallyState.Starting
    is StreamState.Recovering -> TallyState.Reconnecting(attempt = attempt)
    is StreamState.Live -> TallyState.Live()
    is StreamState.Error -> TallyState.Stopped
}

private fun StreamState.labelRes(): Int = when (this) {
    StreamState.Idle -> R.string.diag_state_idle
    is StreamState.Starting -> R.string.diag_state_starting
    is StreamState.Recovering -> R.string.diag_state_recovering
    is StreamState.Live -> R.string.diag_state_live
    StreamState.Stopping -> R.string.diag_state_stopping
    is StreamState.Error -> R.string.diag_state_error
}

@Preview
@Composable
private fun DiagnosticsIdlePreview() {
    AfterlensTheme {
        DiagnosticsScreen(StreamState.Idle, testPatternAvailable = true, onStartTestPattern = {
        }, onStop = {}, onBack = {})
    }
}
