package io.github.vanowarna.afterlens.feature.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIconButton
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIcons
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ListGroup
import io.github.vanowarna.afterlens.core.designsystem.PrimaryButton
import io.github.vanowarna.afterlens.core.designsystem.SecondaryButton
import io.github.vanowarna.afterlens.core.designsystem.SectionLabel
import io.github.vanowarna.afterlens.core.designsystem.StatusDot
import io.github.vanowarna.afterlens.core.designsystem.Tally
import io.github.vanowarna.afterlens.core.designsystem.TallyState
import io.github.vanowarna.afterlens.core.model.HealthCheck
import io.github.vanowarna.afterlens.core.model.HealthItem
import io.github.vanowarna.afterlens.core.model.HealthStatus
import io.github.vanowarna.afterlens.core.stream.StreamState

object DiagnosticsTags {
    const val SCREEN = "diag_screen"
    const val CHECKS = "diag_checks"
    const val LOG = "diag_log"
    const val COPY_LOG = "diag_copy_log"
    const val START = "diag_start"
    const val STOP = "diag_stop"
    const val STATE = "diag_state"
    const val ENDPOINT = "diag_endpoint"
    const val SHARE_REPORT = "diag_share_report"
}

/** One line of the "Recent log" box; [warning] lines (WARN or ERROR) show in amber. */
data class DiagnosticsLogLine(val text: String, val warning: Boolean = false)

/** The log box height: about 15 lines, scrollable; the screen around it scrolls too. */
private val LogHeight = 280.dp

/**
 * Diagnostics (doc 02 F-19, P9 "Monitor" board 13): the health checks, the recent log, Share
 * report and Copy log. Debug builds also get the synthetic test-pattern stream (P2-T06).
 *
 * @param checks the Checks rows, or null while they run.
 * @param log the newest log lines, oldest first (the box starts scrolled to the newest).
 */
@Composable
fun DiagnosticsScreen(
    checks: List<HealthCheck>?,
    log: List<DiagnosticsLogLine>,
    logLimit: Int,
    state: StreamState,
    testPatternAvailable: Boolean,
    onStartTestPattern: () -> Unit,
    onStop: () -> Unit,
    onBack: () -> Unit,
    onShareReport: () -> Unit,
    onCopyLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.Base)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AfterlensDimens.ScreenMargin)
            .padding(bottom = AfterlensDimens.Space24)
            .testTag(DiagnosticsTags.SCREEN),
        verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space16)
    ) {
        Row(
            modifier = Modifier.height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space4)
        ) {
            AfterlensIconButton(
                icon = AfterlensIcons.Back,
                contentDescription = stringResource(R.string.diag_back),
                onClick = onBack,
                modifier = Modifier.padding(end = AfterlensDimens.Space4)
            )
            Text(
                stringResource(R.string.diag_title),
                style = AfterlensType.Title,
                color = AfterlensColors.TextPrimary,
                modifier = Modifier.semantics { heading() }
            )
        }

        ChecksGroup(checks)
        LogBox(log, logLimit)

        Column(verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)) {
            Row(horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)) {
                PrimaryButton(
                    text = stringResource(R.string.diag_report_share),
                    onClick = onShareReport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(DiagnosticsTags.SHARE_REPORT)
                )
                SecondaryButton(
                    text = stringResource(R.string.diag_copy_log),
                    onClick = onCopyLog,
                    enabled = log.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(DiagnosticsTags.COPY_LOG)
                )
            }
            Text(
                stringResource(R.string.diag_report_note),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (testPatternAvailable) {
            TestPatternGroup(state, onStartTestPattern, onStop)
        }
    }
}

@Composable
private fun ChecksGroup(checks: List<HealthCheck>?) {
    ListGroup(
        label = stringResource(R.string.diag_checks),
        modifier = Modifier.testTag(DiagnosticsTags.CHECKS)
    ) {
        if (checks == null) {
            item {
                Text(
                    stringResource(R.string.diag_checking),
                    style = AfterlensType.Body,
                    color = AfterlensColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        } else {
            checks.forEach { check -> item { CheckRow(check) } }
        }
    }
}

@Composable
private fun CheckRow(check: HealthCheck) {
    val name = stringResource(check.item.nameRes())
    val status = stringResource(check.status.wordRes())
    val spoken = stringResource(R.string.diag_check_spoken, name, status, check.detail)
    val detailColor = when (check.status) {
        HealthStatus.OK -> AfterlensColors.TextSecondary
        HealthStatus.WARN -> AfterlensColors.Amber
        HealthStatus.FAIL -> AfterlensColors.SignalRedText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.width(14.dp), contentAlignment = Alignment.CenterStart) {
            when (check.status) {
                HealthStatus.OK -> StatusDot(AfterlensColors.Green, size = 7.dp)

                HealthStatus.WARN -> StatusDot(AfterlensColors.Amber, square = true, size = 7.dp)

                HealthStatus.FAIL ->
                    StatusDot(AfterlensColors.SignalRedText, square = true, size = 7.dp)
            }
        }
        Text(
            name,
            style = AfterlensType.Body.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = AfterlensColors.TextPrimary,
            modifier = Modifier.width(104.dp)
        )
        Text(
            check.detail,
            style = AfterlensType.Data.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = detailColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun LogBox(log: List<DiagnosticsLogLine>, logLimit: Int) {
    val listState = rememberLazyListState()
    // Newest at the bottom: start there, and follow new lines after a re-run.
    LaunchedEffect(log.size) {
        if (log.isNotEmpty()) listState.scrollToItem(log.lastIndex)
    }
    Column(verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)) {
        SectionLabel(
            text = stringResource(R.string.diag_log),
            trailing = stringResource(R.string.diag_log_count, logLimit)
        )
        val lineStyle = AfterlensType.Data.copy(fontSize = 11.sp, lineHeight = 18.sp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(LogHeight)
                .clip(AfterlensShapes.Group)
                .background(AfterlensColors.VideoBlack)
                .border(AfterlensDimens.Hairline, AfterlensColors.Hairline, AfterlensShapes.Group)
                .testTag(DiagnosticsTags.LOG)
        ) {
            if (log.isEmpty()) {
                Text(
                    stringResource(R.string.diag_log_empty),
                    style = lineStyle,
                    color = AfterlensColors.TextTertiary,
                    modifier = Modifier.padding(12.dp)
                )
            } else {
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        items(log) { line ->
                            Text(
                                line.text,
                                style = lineStyle,
                                color = if (line.warning) {
                                    AfterlensColors.Amber
                                } else {
                                    AfterlensColors.TextSecondary
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TestPatternGroup(
    state: StreamState,
    onStartTestPattern: () -> Unit,
    onStop: () -> Unit
) {
    ListGroup(label = stringResource(R.string.diag_test_pattern_title)) {
        item {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space12)
            ) {
                Text(
                    stringResource(R.string.diag_test_pattern_body),
                    style = AfterlensType.Callout,
                    color = AfterlensColors.TextSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space12)
                ) {
                    Tally(
                        state = state.toTally(),
                        label = stringResource(state.labelRes()),
                        modifier = Modifier.testTag(DiagnosticsTags.STATE)
                    )
                    if (state is StreamState.Live) {
                        Text(
                            stringResource(R.string.diag_clients, state.clients.size),
                            style = AfterlensType.Data,
                            color = AfterlensColors.TextSecondary
                        )
                    }
                }
                if (state is StreamState.Error) {
                    Text(
                        "${state.error.code}: ${state.error.detail}",
                        style = AfterlensType.Data,
                        color = AfterlensColors.SignalRedText
                    )
                }
                if (state is StreamState.Live) {
                    SelectionContainer {
                        Column {
                            state.endpoints.forEach { url ->
                                Text(
                                    url,
                                    style = AfterlensType.Data,
                                    color = AfterlensColors.TextPrimary,
                                    modifier = Modifier.testTag(DiagnosticsTags.ENDPOINT)
                                )
                            }
                        }
                    }
                }
                if (state is StreamState.Live || state is StreamState.Starting) {
                    SecondaryButton(
                        text = stringResource(R.string.diag_stop),
                        onClick = onStop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(DiagnosticsTags.STOP)
                    )
                } else {
                    SecondaryButton(
                        text = stringResource(R.string.diag_start),
                        onClick = onStartTestPattern,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(DiagnosticsTags.START)
                    )
                }
            }
        }
    }
}

private fun HealthItem.nameRes(): Int = when (this) {
    HealthItem.CAMERA -> R.string.diag_check_camera
    HealthItem.ENCODER -> R.string.diag_check_encoder
    HealthItem.NETWORK -> R.string.diag_check_network
    HealthItem.PORTS -> R.string.diag_check_ports
    HealthItem.BATTERY -> R.string.diag_check_battery
    HealthItem.TEMPERATURE -> R.string.diag_check_temperature
}

private fun HealthStatus.wordRes(): Int = when (this) {
    HealthStatus.OK -> R.string.diag_status_ok
    HealthStatus.WARN -> R.string.diag_status_warn
    HealthStatus.FAIL -> R.string.diag_status_fail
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

@Preview(widthDp = 390, heightDp = 1000)
@Composable
private fun DiagnosticsPreview() {
    AfterlensTheme {
        DiagnosticsScreen(
            checks = listOf(
                HealthCheck(HealthItem.CAMERA, HealthStatus.OK, "back · up to 4K30"),
                HealthCheck(HealthItem.ENCODER, HealthStatus.OK, "H.264 · H.265"),
                HealthCheck(HealthItem.NETWORK, HealthStatus.OK, "Wi-Fi · 192.168.1.42"),
                HealthCheck(HealthItem.PORTS, HealthStatus.OK, "8554 · 8080 free"),
                HealthCheck(HealthItem.BATTERY, HealthStatus.WARN, "restricted"),
                HealthCheck(HealthItem.TEMPERATURE, HealthStatus.OK, "36 °C · normal")
            ),
            log = listOf(
                DiagnosticsLogLine("11-10 14:03:01.120 I RtspEngine: listening :8554 /live"),
                DiagnosticsLogLine("11-10 14:08:20.004 W AuthThrottle: lockout", warning = true)
            ),
            logLimit = 200,
            state = StreamState.Idle,
            testPatternAvailable = true,
            onStartTestPattern = {},
            onStop = {},
            onBack = {},
            onShareReport = {},
            onCopyLog = {}
        )
    }
}
