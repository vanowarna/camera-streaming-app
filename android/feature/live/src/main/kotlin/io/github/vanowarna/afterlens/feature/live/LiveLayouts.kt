package io.github.vanowarna.afterlens.feature.live

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIconButton
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIcons
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ChromeChip
import io.github.vanowarna.afterlens.core.designsystem.DeckButton
import io.github.vanowarna.afterlens.core.designsystem.LinkField
import io.github.vanowarna.afterlens.core.designsystem.RecordButton
import io.github.vanowarna.afterlens.core.designsystem.RecordButtonState
import io.github.vanowarna.afterlens.core.designsystem.SignalCell
import io.github.vanowarna.afterlens.core.designsystem.SignalStrip
import io.github.vanowarna.afterlens.core.designsystem.StatusDot
import io.github.vanowarna.afterlens.core.designsystem.Tally
import io.github.vanowarna.afterlens.core.designsystem.TallyLine
import io.github.vanowarna.afterlens.core.designsystem.TallyState
import io.github.vanowarna.afterlens.core.model.Resolution
import io.github.vanowarna.afterlens.core.model.VideoConfig
import io.github.vanowarna.afterlens.core.stream.AudioPolicy
import io.github.vanowarna.afterlens.core.stream.BurnInShift
import io.github.vanowarna.afterlens.core.stream.LiveSummary
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.ThermalAction
import io.github.vanowarna.afterlens.core.stream.ThermalLadder
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import java.util.Locale
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------------------------
// Layouts
// ---------------------------------------------------------------------------------------------

/** LiveIdle / LiveOn boards: top bar, picture, link, problem cards, deck, hint. */
@Composable
internal fun PortraitLayout(chrome: LiveChrome) {
    val live = chrome.live
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(chrome)
        TallyLine(tallyState(chrome.stream, chrome.nowMillis))
        PreviewArea(chrome, landscape = false, modifier = Modifier.weight(1f).fillMaxWidth())
        if (live != null) {
            LinkRow(
                chrome,
                live,
                Modifier.padding(start = 12.dp, end = 12.dp, top = AfterlensDimens.Space12)
            )
        }
        ProblemNotices(
            problems = chrome.problems,
            state = chrome.state,
            actions = chrome.actions,
            onChangeQuality = chrome.onVideo,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = AfterlensDimens.Space12)
        )
        Deck(
            chrome,
            Modifier.padding(
                start = 28.dp,
                end = 28.dp,
                top = if (live != null) 28.dp else 22.dp
            )
        )
        Text(
            text = stringResource(hintRes(chrome)),
            style = AfterlensType.Callout,
            color = AfterlensColors.TextTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = AfterlensDimens.Space24,
                    end = AfterlensDimens.Space24,
                    top = 18.dp,
                    bottom = AfterlensDimens.Space20
                )
        )
    }
}

/** Landscape board: the picture fills the left, the controls sit in a rail on the right. */
@Composable
internal fun LandscapeLayout(chrome: LiveChrome) {
    Row(Modifier.fillMaxSize().safeDrawingPadding()) {
        PreviewArea(chrome, landscape = true, modifier = Modifier.weight(1f).fillMaxHeight())
        Rail(chrome, Modifier.width(RailWidth).fillMaxHeight())
    }
}

private val RailWidth = 120.dp

// ---------------------------------------------------------------------------------------------
// Top bar and rail
// ---------------------------------------------------------------------------------------------

@Composable
private fun TopBar(chrome: LiveChrome) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = AfterlensDimens.Space16, end = AfterlensDimens.Space12),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tally(
            state = tallyState(chrome.stream, chrome.nowMillis),
            modifier = Modifier.testTag(LiveScreenTags.TALLY)
        )
        Text(
            text = cameraTitle(chrome.state),
            style = AfterlensType.Body.copy(fontWeight = FontWeight.SemiBold),
            color = AfterlensColors.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TopAction(chrome)
    }
}

/** Settings while in standby, PRO while the camera is live, nothing in between. */
@Composable
private fun TopAction(chrome: LiveChrome) {
    when {
        chrome.canShowPro -> ProButton(onClick = chrome.onPro, active = chrome.proOpen)

        chrome.standby -> AfterlensIconButton(
            icon = AfterlensIcons.Sliders,
            contentDescription = stringResource(R.string.live_settings),
            onClick = chrome.actions::openSettings,
            modifier = Modifier.testTag(LiveScreenTags.SETTINGS)
        )

        else -> Spacer(Modifier.size(AfterlensDimens.MinTouchTarget))
    }
}

@Composable
private fun Rail(chrome: LiveChrome, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = AfterlensDimens.Space16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        TopAction(chrome)
        if (chrome.state.login != null) {
            DeckButton(
                icon = AfterlensIcons.Qr,
                label = stringResource(R.string.live_connect_description),
                onClick = chrome.onConnect,
                showLabel = false,
                modifier = Modifier.testTag(LiveScreenTags.CONNECT)
            )
        } else {
            Spacer(Modifier.size(AfterlensDimens.DeckButton))
        }
        Record(chrome)
        DeckButton(
            icon = AfterlensIcons.Flip,
            label = stringResource(R.string.live_flip_description),
            onClick = chrome.actions::flip,
            showLabel = false,
            enabled = canFlipNow(chrome),
            modifier = Modifier.testTag(LiveScreenTags.FLIP)
        )
        if (chrome.live != null) {
            AfterlensIconButton(
                icon = AfterlensIcons.Moon,
                contentDescription = stringResource(R.string.live_dim_description),
                onClick = chrome.actions::dim,
                modifier = Modifier.testTag(LiveScreenTags.DIM)
            )
        } else {
            Spacer(Modifier.size(AfterlensDimens.MinTouchTarget))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// The picture and its chrome
// ---------------------------------------------------------------------------------------------

@Composable
private fun PreviewArea(chrome: LiveChrome, landscape: Boolean, modifier: Modifier = Modifier) {
    val stream = chrome.stream
    val live = chrome.live
    Box(modifier.clipToBounds().background(AfterlensColors.VideoBlack)) {
        when {
            live?.source == VideoSourceKind.CAMERA -> chrome.preview(Modifier.fillMaxSize())

            live != null -> CenterLine(stringResource(R.string.live_preview_test_pattern))

            stream is StreamState.Recovering -> RecoveringText(stream, chrome.nowMillis)

            chrome.standby -> {
                ThirdsGrid()
                if (chrome.state.cameraAccess == CameraAccess.GRANTED && chrome.state.hasCamera) {
                    CenterLine(stringResource(R.string.live_preview_standby))
                }
            }

            else -> Unit
        }
        if (landscape) {
            TallyLine(
                tallyState(stream, chrome.nowMillis),
                Modifier.align(Alignment.TopStart)
            )
            LandscapeTopRow(chrome, Modifier.align(Alignment.TopStart).padding(14.dp))
        } else if (live != null) {
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)
            ) {
                LiveChips(chrome, live, compact = false)
            }
        }
        if (chrome.proOpen && live != null) {
            ProControlsPanel(
                settings = chrome.state.proControls,
                capabilities = chrome.state.proCapabilities,
                fps = live.config.video.fps,
                histogram = chrome.state.histogram,
                onPanelShown = chrome.actions::setProPanelOpen,
                onChange = chrome.actions::applyProControls,
                onClose = chrome.onCloseProPanel
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(if (landscape) 14.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)
            ) {
                if (landscape) {
                    ProblemNotices(
                        problems = chrome.problems,
                        state = chrome.state,
                        actions = chrome.actions,
                        onChangeQuality = chrome.onVideo,
                        modifier = Modifier.widthIn(max = 360.dp)
                    )
                }
                if (live != null) {
                    LiveSignal(chrome, live, fillWidth = !landscape)
                } else if (chrome.standby) {
                    StandbyChips(chrome)
                }
            }
        }
    }
}

/** Landscape top-left: tally, camera name and, while live, the viewer chip. */
@Composable
private fun LandscapeTopRow(chrome: LiveChrome, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tally(
            state = tallyState(chrome.stream, chrome.nowMillis),
            modifier = Modifier.testTag(LiveScreenTags.TALLY)
        )
        ChromeChip(text = cameraTitle(chrome.state), compact = true)
        chrome.live?.let { LiveChips(chrome, it, compact = true) }
    }
}

/** "2 watching" (opens Viewers) and "Sound on" when the microphone streams. */
@Composable
private fun LiveChips(chrome: LiveChrome, live: StreamState.Live, compact: Boolean) {
    val watching = live.clients.size
    ChromeChip(
        text = pluralStringResource(R.plurals.live_watching, watching, watching),
        onClick = chrome.onViewers,
        leadingIcon = if (compact) null else AfterlensIcons.Eye,
        compact = compact,
        modifier = Modifier.testTag(LiveScreenTags.VIEWERS)
    )
    if (AudioPolicy.usesMicrophone(live.config, live.source)) {
        ChromeChip(
            text = stringResource(R.string.live_sound_on),
            leadingIcon = AfterlensIcons.Mic,
            compact = compact,
            modifier = Modifier.testTag(LiveScreenTags.HUD_AUDIO)
        )
    }
}

/** Standby bottom row: the quality line (opens Video) and the network chip. */
@Composable
private fun StandbyChips(chrome: LiveChrome) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val settings = chrome.state.settings
        if (settings != null) {
            val line = qualityLine(settings.video)
            val description = stringResource(R.string.live_quality_description, line)
            ChromeChip(
                text = line,
                onClick = chrome.onVideo,
                trailingIcon = AfterlensIcons.ChevronDown,
                mono = true,
                modifier = Modifier
                    .semantics { contentDescription = description }
                    .testTag(LiveScreenTags.VIDEO_SETTINGS)
            )
        }
        Spacer(Modifier.weight(1f))
        if (chrome.state.onLocalNetwork) {
            ChromeChip(
                text = stringResource(R.string.live_wifi),
                dot = AfterlensColors.Green,
                mono = true,
                modifier = Modifier.testTag(LiveScreenTags.WIFI)
            )
        } else {
            ChromeChip(
                text = stringResource(R.string.live_no_wifi),
                leadingIcon = AfterlensIcons.WifiOff,
                mono = true,
                modifier = Modifier.testTag(LiveScreenTags.WIFI)
            )
        }
    }
}

/** FPS, upload rate with its sparkline, size and temperature. */
@Composable
private fun LiveSignal(chrome: LiveChrome, live: StreamState.Live, fillWidth: Boolean) {
    val none = stringResource(R.string.live_value_unknown)
    val rate = chrome.sendRates.lastOrNull()
    val video = live.config.video
    val heat = chrome.state.thermal?.let(ThermalLadder::actionFor)
    val celsius = chrome.state.temperatureCelsius
    val heatDot: Color? = when {
        heat != null && heat != ThermalAction.NOTHING -> AfterlensColors.Amber
        celsius != null || heat != null -> AfterlensColors.Green
        else -> null
    }
    SignalStrip(
        cells = listOf(
            SignalCell(
                caption = stringResource(R.string.live_cap_fps),
                value = if (live.fps > 0) live.fps.toString() else none
            ),
            SignalCell(
                caption = stringResource(R.string.live_cap_rate),
                value = rate?.let { String.format(Locale.US, "%.1f", it) } ?: none,
                sparkline = chrome.sendRates.takeIf { it.size >= 2 },
                weight = 1.7f
            ),
            SignalCell(
                caption = stringResource(R.string.live_cap_size),
                value = "${minOf(video.width, video.height)}p",
                weight = 1.2f
            ),
            SignalCell(
                caption = stringResource(R.string.live_cap_temp),
                value = celsius?.let { stringResource(R.string.live_temperature, it) } ?: none,
                dot = heatDot
            )
        ),
        fillWidth = fillWidth,
        modifier = Modifier.testTag(LiveScreenTags.SIGNAL)
    )
}

/** Reconnecting board: what is happening over the (black) picture. */
@Composable
private fun BoxScope.RecoveringText(stream: StreamState.Recovering, nowMillis: Long) {
    val seconds = ((stream.retryAtMillis - nowMillis + 999) / 1_000).coerceAtLeast(0)
    Column(
        modifier = Modifier.align(Alignment.Center).padding(AfterlensDimens.Space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            stringResource(R.string.live_recovering_title),
            style = AfterlensType.Body.copy(fontWeight = FontWeight.SemiBold),
            color = AfterlensColors.TextPrimary
        )
        Text(
            text = if (seconds > 0) {
                stringResource(R.string.live_recovering_next, seconds.toInt())
            } else {
                stringResource(R.string.live_recovering_now)
            },
            style = AfterlensType.Data,
            color = AfterlensColors.TextBody,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BoxScope.CenterLine(text: String) {
    Text(
        text = text,
        style = AfterlensType.Callout,
        color = AfterlensColors.TextTertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier.align(Alignment.Center).padding(AfterlensDimens.Space24)
    )
}

/** The rule-of-thirds grid drawn over the standby picture. */
@Composable
private fun ThirdsGrid() {
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val line = AfterlensDimens.Hairline.toPx()
                for (i in 1..2) {
                    val x = size.width * i / 3f
                    val y = size.height * i / 3f
                    drawLine(AfterlensColors.GridLine, Offset(x, 0f), Offset(x, size.height), line)
                    drawLine(AfterlensColors.GridLine, Offset(0f, y), Offset(size.width, y), line)
                }
            }
    )
}

// ---------------------------------------------------------------------------------------------
// Link and deck
// ---------------------------------------------------------------------------------------------

/** The first RTSP link with Copy, and the QR button that opens Connect. */
@Composable
private fun LinkRow(chrome: LiveChrome, live: StreamState.Live, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(COPIED_MILLIS)
            copied = false
        }
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val url = live.endpoints.firstOrNull()
        if (url != null) {
            LinkField(
                tag = stringResource(R.string.live_link_tag),
                url = url.removePrefix(RTSP_SCHEME),
                copied = copied,
                onCopy = {
                    copyLink(context, url)
                    copied = true
                },
                containerColor = AfterlensColors.Layer1,
                modifier = Modifier.weight(1f).testTag(LiveScreenTags.ENDPOINT)
            )
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .background(AfterlensColors.Layer1, AfterlensShapes.Button)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    stringResource(R.string.live_no_link),
                    style = AfterlensType.Callout,
                    color = AfterlensColors.TextSecondary
                )
            }
        }
        if (chrome.state.login != null) {
            val description = stringResource(R.string.live_qr_description)
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(AfterlensShapes.Button)
                    .background(AfterlensColors.Layer1)
                    .clickable(role = Role.Button, onClick = chrome.onConnect)
                    .semantics { contentDescription = description }
                    .testTag(LiveScreenTags.CONNECT),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    AfterlensIcons.Qr,
                    contentDescription = null,
                    tint = AfterlensColors.TextPrimary,
                    modifier = Modifier.size(AfterlensDimens.IconSize)
                )
            }
        }
    }
}

/** Standby: Connect · record · Flip. Live: Dim · record · Flip. */
@Composable
private fun Deck(chrome: LiveChrome, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            chrome.live != null -> DeckButton(
                icon = AfterlensIcons.Moon,
                label = stringResource(R.string.live_dim),
                onClick = chrome.actions::dim,
                modifier = Modifier.testTag(LiveScreenTags.DIM)
            )

            chrome.state.login != null -> DeckButton(
                icon = AfterlensIcons.Qr,
                label = stringResource(R.string.live_connect),
                onClick = chrome.onConnect,
                modifier = Modifier.testTag(LiveScreenTags.CONNECT)
            )

            else -> Spacer(Modifier.width(DeckSlotWidth))
        }
        Record(chrome)
        DeckButton(
            icon = AfterlensIcons.Flip,
            label = stringResource(R.string.live_flip),
            onClick = chrome.actions::flip,
            enabled = canFlipNow(chrome),
            modifier = Modifier.testTag(LiveScreenTags.FLIP)
        )
    }
}

/** Width of a [DeckButton], to keep the record button centred when one side is empty. */
private val DeckSlotWidth = 64.dp

@Composable
private fun Record(chrome: LiveChrome) {
    val state = recordState(chrome.state)
    val stopping = chrome.stream is StreamState.Stopping
    val actions = chrome.actions
    RecordButton(
        state = state,
        onClick = if (state == RecordButtonState.LIVE) actions::stop else actions::start,
        contentDescription = if (stopping) stringResource(R.string.live_stopping) else null,
        modifier = Modifier.testTag(LiveScreenTags.START_STOP)
    )
}

// ---------------------------------------------------------------------------------------------
// Dimmed screen
// ---------------------------------------------------------------------------------------------

/**
 * LiveDim board: a black screen with the timer and "LIVE · 2 watching · 30 fps". The text moves
 * one step a minute (burn-in); a tap anywhere wakes the screen and is consumed here.
 */
@Composable
internal fun DimOverlay(
    live: StreamState.Live,
    nowMillis: Long,
    dimmedSinceMillis: Long,
    onWake: () -> Unit
) {
    val wakeLabel = stringResource(R.string.live_dim_wake_description)
    val interaction = remember { MutableInteractionSource() }
    val (dx, dy) = BurnInShift.offset(nowMillis - dimmedSinceMillis)
    val shift = Modifier.offset(x = BurnInStep * dx, y = BurnInStep * dy)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AfterlensColors.VideoBlack)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = wakeLabel,
                role = Role.Button,
                onClick = onWake
            )
            .semantics { contentDescription = wakeLabel }
            .testTag(LiveScreenTags.DIM_OVERLAY)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center).then(shift),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusDot(AfterlensColors.SignalRedNight, square = true, size = 10.dp)
                Text(
                    text = LiveSummary.timer(nowMillis - live.startedAtMillis),
                    style = AfterlensType.Readout.copy(
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = AfterlensColors.TextNight
                )
            }
            val watching = live.clients.size
            Text(
                text = stringResource(
                    R.string.live_dim_status,
                    pluralStringResource(R.plurals.live_watching, watching, watching),
                    live.config.video.fps
                ),
                style = AfterlensType.Data,
                color = AfterlensColors.TextTertiary
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(shift)
                .padding(
                    start = AfterlensDimens.Space24,
                    end = AfterlensDimens.Space24,
                    bottom = 28.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                stringResource(R.string.live_dim_wake),
                style = AfterlensType.Callout,
                color = AfterlensColors.TextTertiary,
                textAlign = TextAlign.Center
            )
            Text(
                stringResource(R.string.live_dim_burn_in),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextTertiary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** How far one burn-in step moves the dimmed text. */
private val BurnInStep = 6.dp

// ---------------------------------------------------------------------------------------------
// Pure helpers
// ---------------------------------------------------------------------------------------------

internal fun tallyState(stream: StreamState, nowMillis: Long): TallyState = when (stream) {
    StreamState.Idle, StreamState.Stopping -> TallyState.Standby
    is StreamState.Starting -> TallyState.Starting
    is StreamState.Recovering -> TallyState.Reconnecting(attempt = stream.attempt)
    is StreamState.Live -> TallyState.Live(LiveSummary.timer(nowMillis - stream.startedAtMillis))
    is StreamState.Error -> TallyState.Stopped
}

internal fun recordState(state: LiveUiState): RecordButtonState = when (state.stream) {
    is StreamState.Starting, StreamState.Stopping -> RecordButtonState.STARTING

    is StreamState.Live, is StreamState.Recovering -> RecordButtonState.LIVE

    StreamState.Idle, is StreamState.Error -> {
        val canStart = state.hasCamera &&
            state.cameraAccess == CameraAccess.GRANTED &&
            state.settings != null
        if (canStart) RecordButtonState.STANDBY else RecordButtonState.DISABLED
    }
}

/** "1080p · 30 fps · H.264" (the standby quality chip). */
internal fun qualityLine(video: VideoConfig): String =
    "${Resolution(video.width, video.height).label} · ${video.fps} fps · ${video.codec.label}"

private fun canFlipNow(chrome: LiveChrome): Boolean {
    val busy = chrome.stream is StreamState.Starting || chrome.stream is StreamState.Stopping
    return chrome.state.canFlip && !busy
}

@Composable
private fun cameraTitle(state: LiveUiState): String =
    state.cameraName.ifBlank { stringResource(R.string.live_default_name) }

private fun hintRes(chrome: LiveChrome): Int {
    val state = chrome.state
    return when (chrome.stream) {
        is StreamState.Live -> R.string.live_hint_live

        is StreamState.Starting -> R.string.live_hint_starting

        StreamState.Stopping -> R.string.live_hint_stopping

        is StreamState.Recovering -> R.string.live_hint_recovering

        StreamState.Idle, is StreamState.Error ->
            if (state.hasCamera && state.cameraAccess != CameraAccess.GRANTED) {
                R.string.live_hint_camera
            } else {
                R.string.live_hint_standby
            }
    }
}

private fun copyLink(context: Context, url: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(
        ClipData.newPlainText(context.getString(R.string.live_clip_label), url)
    )
}

private const val RTSP_SCHEME = "rtsp://"
private const val COPIED_MILLIS = 2_000L
