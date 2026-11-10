package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIconButton
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIcons
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ButtonSize
import io.github.vanowarna.afterlens.core.designsystem.CompactSegmentedControl
import io.github.vanowarna.afterlens.core.designsystem.Dial
import io.github.vanowarna.afterlens.core.designsystem.GeistFamily
import io.github.vanowarna.afterlens.core.designsystem.HairlineDivider
import io.github.vanowarna.afterlens.core.designsystem.Histogram
import io.github.vanowarna.afterlens.core.designsystem.OutlineButton
import io.github.vanowarna.afterlens.core.designsystem.PrimaryButton
import io.github.vanowarna.afterlens.core.designsystem.ReadoutTab
import io.github.vanowarna.afterlens.core.designsystem.SecondaryButton
import io.github.vanowarna.afterlens.core.designsystem.SwitchRow
import io.github.vanowarna.afterlens.core.model.CameraControlCapabilities
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.FocusMode
import io.github.vanowarna.afterlens.core.model.LumaHistogram
import io.github.vanowarna.afterlens.core.model.ProChoices
import io.github.vanowarna.afterlens.core.model.WhiteBalance
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Test tags of the Pro camera controls (P7, F-08; P9 layout). */
object ProControlsTags {
    const val BUTTON = "pro_button"
    const val PANEL = "pro_panel"

    /** "All auto". */
    const val RESET = "pro_reset"
    const val CLOSE = "pro_close"
    const val ZOOM = "pro_zoom"
    const val EV = "pro_ev"
    const val AE_LOCK = "pro_ae_lock"

    /** The ISO and shutter dials switch manual exposure on; kept for older tests. */
    const val MANUAL_EXPOSURE = "pro_manual_exposure"
    const val ISO = "pro_iso"
    const val SHUTTER = "pro_shutter"

    /** The focus dial switches manual focus on; double-tap its value for auto focus. */
    const val FOCUS_AUTO = "pro_focus_auto"
    const val FOCUS_MANUAL = "pro_focus_manual"
    const val FOCUS_DISTANCE = "pro_focus_distance"
    const val WHITE_BALANCE = "pro_wb_"
    const val AWB_LOCK = "pro_awb_lock"
    const val TORCH = "pro_torch"

    /** A readout tab: this prefix plus "zoom", "ev", "iso", "shutter", "focus", "white_balance". */
    const val TAB_PREFIX = "pro_tab_"
    const val HISTOGRAM = "pro_histogram"
}

/**
 * What the Live screen draws over a live camera preview: the PRO button, or the open panel with
 * the histogram. Nothing when the camera has no Pro controls.
 *
 * @param onPanelShown called with true when the panel appears and false when it goes away
 *   (pass `actions::setProPanelOpen`: the histogram is sampled only while it is open)
 */
@Composable
internal fun ProLayer(
    state: LiveUiState,
    fps: Int,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    onPanelShown: (Boolean) -> Unit = {},
    onChange: (CameraControlSettings) -> Unit
) {
    if (!state.proCapabilities.hasAny) return
    Box(Modifier.fillMaxSize()) {
        if (open) {
            ProControlsPanel(
                settings = state.proControls,
                capabilities = state.proCapabilities,
                fps = fps,
                histogram = state.histogram,
                onPanelShown = onPanelShown,
                onChange = onChange,
                onClose = { onOpen(false) }
            )
        } else {
            ProButton(
                onClick = { onOpen(true) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(ProButtonPadding)
            )
        }
    }
}

/** The white "PRO" button (P9 top bar); [active] is only spoken (the panel is open). */
@Composable
internal fun ProButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    val label = stringResource(R.string.sheet_pro_open)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(AfterlensShapes.SmallButton)
            .background(AfterlensColors.TextPrimary)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                selected = active
            }
            .padding(horizontal = 12.dp)
            .testTag(ProControlsTags.BUTTON),
        contentAlignment = Alignment.Center
    ) {
        Text(
            stringResource(R.string.sheet_pro_button),
            style = TextStyle(
                fontFamily = GeistFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.08.em
            ),
            color = AfterlensColors.OnPrimary
        )
    }
}

/**
 * Pro camera controls over the live preview (F-08, P9 Pro board): a strip of readout tabs (only
 * the controls this camera supports), the dial of the selected one, AE lock / Torch / All auto,
 * and the brightness histogram at the picture's top corner. Each change goes straight to
 * [onChange], already clamped to the camera and to [fps] (doc 05 §3). In portrait the panel
 * covers the lower part of the preview; in landscape the right side.
 */
@Composable
internal fun ProControlsPanel(
    settings: CameraControlSettings,
    capabilities: CameraControlCapabilities,
    fps: Int,
    histogram: IntArray? = null,
    onPanelShown: (Boolean) -> Unit = {},
    onChange: (CameraControlSettings) -> Unit,
    onClose: () -> Unit
) {
    val shown by rememberUpdatedState(onPanelShown)
    DisposableEffect(Unit) {
        shown(true)
        onDispose { shown(false) }
    }
    val change: (CameraControlSettings) -> Unit = { onChange(it.clampTo(capabilities, fps)) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        if (histogram != null) {
            ProHistogram(
                counts = histogram,
                modifier = Modifier
                    .align(if (landscape) Alignment.TopStart else Alignment.TopEnd)
                    .padding(12.dp)
            )
        }
        val panelModifier = if (landscape) {
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(minOf(LandscapePanelMax, maxWidth * 0.6f))
        } else {
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.75f)
        }
        Column(
            modifier = panelModifier
                .background(AfterlensColors.Base)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
                .testTag(ProControlsTags.PANEL),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ProPanelContent(settings, capabilities, fps, change, onClose)
        }
    }
}

@Composable
private fun ProHistogram(counts: IntArray, modifier: Modifier) {
    val description = when (histogramTone(counts)) {
        HistogramTone.DARK -> stringResource(R.string.sheet_pro_histogram_dark)
        HistogramTone.BRIGHT -> stringResource(R.string.sheet_pro_histogram_bright)
        HistogramTone.MIDTONES, null -> stringResource(R.string.sheet_pro_histogram_mid)
    }
    Histogram(
        bins = LumaHistogram.normalized(counts).toList(),
        modifier = modifier.testTag(ProControlsTags.HISTOGRAM),
        contentDescription = description
    )
}

@Composable
private fun ProPanelContent(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    fps: Int,
    change: (CameraControlSettings) -> Unit,
    onClose: () -> Unit
) {
    val controls = availableProControls(caps)
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = controls.firstOrNull { it.name == selectedName }
        ?: ProControl.EV.takeIf { it in controls }
        ?: controls.firstOrNull()

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            controls.forEach { control ->
                val (value, dimmed) = tabValue(control, s, caps)
                ReadoutTab(
                    caption = stringResource(control.tabRes),
                    value = value,
                    selected = control == selected,
                    onClick = { selectedName = control.name },
                    valueDimmed = dimmed,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(ProControlsTags.TAB_PREFIX + control.name.lowercase(Locale.US))
                )
            }
            if (controls.isEmpty()) {
                Text(
                    stringResource(R.string.pro_title),
                    style = AfterlensType.Headline,
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
            AfterlensIconButton(
                icon = AfterlensIcons.Close,
                contentDescription = stringResource(R.string.sheet_pro_close),
                onClick = onClose,
                modifier = Modifier.testTag(ProControlsTags.CLOSE)
            )
        }
        HairlineDivider()
    }

    when (selected) {
        ProControl.ZOOM -> ZoomDial(s, caps, change)
        ProControl.EV -> EvDial(s, caps, change)
        ProControl.ISO -> IsoDial(s, caps, fps, change)
        ProControl.SHUTTER -> ShutterDial(s, caps, fps, change)
        ProControl.FOCUS -> FocusDial(s, caps, change)
        ProControl.WHITE_BALANCE -> WhiteBalanceControl(s, caps, change)
        null -> Unit
    }
    if (caps.awbLock && !caps.hasWhiteBalance) AwbLockRow(s, change)

    ActionButtons(s, caps, change)

    val autoHint = stringResource(R.string.sheet_pro_manual_hint)
    val manualHint = when (selected) {
        ProControl.SHUTTER -> if (s.manualExposure) {
            stringResource(
                R.string.pro_shutter_hint,
                fps,
                ProChoices.shutterLabel(ProChoices.shutter180Ns(fps))
            )
        } else {
            autoHint
        }

        ProControl.ISO -> autoHint.takeUnless { s.manualExposure }

        ProControl.FOCUS -> autoHint.takeUnless { s.focusMode == FocusMode.MANUAL }

        else -> null
    }
    Text(
        listOfNotNull(manualHint, stringResource(R.string.sheet_pro_caption)).joinToString(" "),
        style = AfterlensType.Caption,
        color = AfterlensColors.TextTertiary
    )
}

/** The tab's value and whether it is dimmed (automatic). */
@Composable
private fun tabValue(
    control: ProControl,
    s: CameraControlSettings,
    caps: CameraControlCapabilities
): Pair<String, Boolean> {
    val auto = stringResource(R.string.sheet_pro_auto_short)
    return when (control) {
        ProControl.ZOOM -> ProChoices.zoomLabel(s.zoomRatio) to false

        ProControl.EV -> evValueText(s.evSteps, caps.evStep) to s.manualExposure

        ProControl.ISO -> if (s.manualExposure) s.iso.toString() to false else auto to true

        ProControl.SHUTTER -> if (s.manualExposure) {
            ProChoices.shutterLabel(s.exposureTimeNs) to false
        } else {
            auto to true
        }

        ProControl.FOCUS -> if (s.focusMode == FocusMode.MANUAL) {
            ProChoices.focusLabel(s.focusDistance) to false
        } else {
            stringResource(R.string.sheet_pro_af_short) to true
        }

        ProControl.WHITE_BALANCE -> if (s.whiteBalance == WhiteBalance.AUTO) {
            auto to true
        } else {
            stringResource(s.whiteBalance.shortRes) to false
        }
    }
}

@Composable
private fun ZoomDial(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    change: (CameraControlSettings) -> Unit
) {
    val range = caps.zoomRange
    Dial(
        value = s.zoomRatio.coerceIn(range),
        onValueChange = { change(s.copy(zoomRatio = it)) },
        range = range,
        step = ZOOM_STEP,
        label = stringResource(R.string.sheet_pro_zoom),
        unit = "×",
        majorEvery = ZOOM_MAJOR,
        valueText = { String.format(Locale.US, "%.1f", it) },
        onReset = { change(s.copy(zoomRatio = 1f)) },
        modifier = Modifier.testTag(ProControlsTags.ZOOM)
    )
}

@Composable
private fun EvDial(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    change: (CameraControlSettings) -> Unit
) {
    // EV steers automatic exposure, so it rests while manual exposure is on.
    Dial(
        value = s.evSteps.toFloat(),
        onValueChange = { change(s.copy(evSteps = it.roundToInt())) },
        range = caps.evRange.first.toFloat()..caps.evRange.last.toFloat(),
        step = 1f,
        label = stringResource(R.string.sheet_pro_exposure),
        unit = "EV",
        majorEvery = evMajorEvery(caps.evStep),
        valueText = { evValueText(it.roundToInt(), caps.evStep) },
        onReset = { change(s.copy(evSteps = 0)) },
        enabled = !s.manualExposure,
        modifier = Modifier.testTag(ProControlsTags.EV)
    )
}

/** Moving ISO or the shutter starts manual exposure at the 180° shutter (doc 05 §3). */
private fun manualExposure(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    fps: Int
): CameraControlSettings {
    if (s.manualExposure) return s
    val shutter = ProChoices.nearest(
        ProChoices.shutterValuesNs(caps, fps),
        ProChoices.shutter180Ns(fps)
    ) ?: s.exposureTimeNs
    return s.copy(manualExposure = true, exposureTimeNs = shutter)
}

@Composable
private fun IsoDial(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    fps: Int,
    change: (CameraControlSettings) -> Unit
) {
    val values = ProChoices.isoValues(caps)
    StepDial(
        values = values,
        selected = values.minByOrNull { abs(it - s.iso) } ?: s.iso,
        label = stringResource(
            if (s.manualExposure) R.string.sheet_pro_iso else R.string.sheet_pro_iso_auto
        ),
        valueLabel = { it.toString() },
        onSelected = { change(manualExposure(s, caps, fps).copy(iso = it)) },
        onReset = { change(s.copy(manualExposure = false)) },
        tag = ProControlsTags.ISO
    )
}

@Composable
private fun ShutterDial(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    fps: Int,
    change: (CameraControlSettings) -> Unit
) {
    val values = ProChoices.shutterValuesNs(caps, fps)
    StepDial(
        values = values,
        selected = ProChoices.nearest(values, s.exposureTimeNs) ?: s.exposureTimeNs,
        label = stringResource(
            if (s.manualExposure) R.string.sheet_pro_shutter else R.string.sheet_pro_shutter_auto
        ),
        valueLabel = ProChoices::shutterLabel,
        onSelected = { change(manualExposure(s, caps, fps).copy(exposureTimeNs = it)) },
        onReset = { change(s.copy(manualExposure = false)) },
        tag = ProControlsTags.SHUTTER
    )
}

/** A dial over a list of stops (ISO, shutter): the dial moves through their indexes. */
@Composable
private fun <T> StepDial(
    values: List<T>,
    selected: T,
    label: String,
    valueLabel: (T) -> String,
    onSelected: (T) -> Unit,
    onReset: () -> Unit,
    tag: String
) {
    if (values.isEmpty()) return
    val index = values.indexOf(selected).coerceAtLeast(0)
    if (values.size < 2) {
        Text(
            "$label  ${valueLabel(values[index])}",
            style = AfterlensType.Body,
            color = AfterlensColors.TextPrimary
        )
        return
    }
    Dial(
        value = index.toFloat(),
        onValueChange = { onSelected(values[it.roundToInt().coerceIn(0, values.lastIndex)]) },
        range = 0f..values.lastIndex.toFloat(),
        step = 1f,
        label = label,
        unit = "",
        valueText = { valueLabel(values[it.roundToInt().coerceIn(0, values.lastIndex)]) },
        onReset = onReset,
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun FocusDial(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    change: (CameraControlSettings) -> Unit
) {
    // 0 is the closest focus, 1 is infinity (0 diopters); auto focus rests at infinity.
    val nearest = caps.minFocusDistance
    val manual = s.focusMode == FocusMode.MANUAL
    Dial(
        value = if (manual) (1f - s.focusDistance / nearest).coerceIn(0f, 1f) else 1f,
        onValueChange = { p ->
            change(s.copy(focusMode = FocusMode.MANUAL, focusDistance = (1f - p) * nearest))
        },
        range = 0f..1f,
        step = FOCUS_STEP,
        label = stringResource(
            if (manual) R.string.sheet_pro_focus else R.string.sheet_pro_focus_auto
        ),
        unit = "",
        majorEvery = FOCUS_MAJOR,
        valueText = { ProChoices.focusLabel((1f - it) * nearest) },
        onReset = { change(s.copy(focusMode = FocusMode.AUTO)) },
        modifier = Modifier.testTag(ProControlsTags.FOCUS_DISTANCE)
    )
}

@Composable
private fun WhiteBalanceControl(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    change: (CameraControlSettings) -> Unit
) {
    val modes = WhiteBalance.entries.filter { it in caps.whiteBalanceModes }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.sheet_pro_white_balance),
            style = AfterlensType.Body.copy(fontWeight = FontWeight.SemiBold),
            color = AfterlensColors.TextPrimary
        )
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            CompactSegmentedControl(
                options = modes.map { stringResource(it.shortRes) },
                selectedIndex = modes.indexOf(s.whiteBalance),
                onSelect = { change(s.copy(whiteBalance = modes[it])) },
                containerColor = AfterlensColors.Layer2,
                modifier = Modifier.testTag(ProControlsTags.WHITE_BALANCE + "control")
            )
        }
        if (caps.awbLock) AwbLockRow(s, change)
    }
}

@Composable
private fun AwbLockRow(s: CameraControlSettings, change: (CameraControlSettings) -> Unit) {
    SwitchRow(
        title = stringResource(R.string.sheet_pro_awb_lock),
        checked = s.awbLock,
        onCheckedChange = { change(s.copy(awbLock = it)) },
        modifier = Modifier.testTag(ProControlsTags.AWB_LOCK)
    )
}

@Composable
private fun ActionButtons(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    change: (CameraControlSettings) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (caps.aeLock) {
            // AE lock steers automatic exposure, so it rests while manual exposure is on.
            ToggleButton(
                text = stringResource(R.string.sheet_pro_ae_lock),
                on = s.aeLock,
                enabled = !s.manualExposure,
                onClick = { change(s.copy(aeLock = !s.aeLock)) },
                tag = ProControlsTags.AE_LOCK,
                icon = AfterlensIcons.Lock
            )
        }
        if (caps.torch) {
            ToggleButton(
                text = stringResource(R.string.sheet_pro_torch),
                on = s.torch,
                enabled = true,
                onClick = { change(s.copy(torch = !s.torch)) },
                tag = ProControlsTags.TORCH,
                icon = AfterlensIcons.Torch
            )
        }
        OutlineButton(
            text = stringResource(R.string.sheet_pro_all_auto),
            onClick = { change(CameraControlSettings.RESET) },
            enabled = !s.isAuto,
            size = ButtonSize.Small,
            modifier = Modifier
                .weight(1f)
                .testTag(ProControlsTags.RESET)
        )
    }
}

/** On = white (selected), off = Layer2; TalkBack reads the selected state. */
@Composable
private fun RowScope.ToggleButton(
    text: String,
    on: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    icon: ImageVector
) {
    val modifier = Modifier
        .weight(1f)
        .semantics { selected = on }
        .testTag(tag)
    if (on) {
        PrimaryButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            size = ButtonSize.Small,
            enabled = enabled,
            leadingIcon = icon
        )
    } else {
        SecondaryButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            size = ButtonSize.Small,
            enabled = enabled,
            leadingIcon = icon
        )
    }
}

private val ProControl.tabRes: Int
    get() = when (this) {
        ProControl.ZOOM -> R.string.sheet_pro_tab_zoom
        ProControl.EV -> R.string.sheet_pro_tab_ev
        ProControl.ISO -> R.string.sheet_pro_tab_iso
        ProControl.SHUTTER -> R.string.sheet_pro_tab_shutter
        ProControl.FOCUS -> R.string.sheet_pro_tab_focus
        ProControl.WHITE_BALANCE -> R.string.sheet_pro_tab_wb
    }

private val WhiteBalance.shortRes: Int
    get() = when (this) {
        WhiteBalance.AUTO -> R.string.sheet_pro_wb_auto
        WhiteBalance.DAYLIGHT -> R.string.sheet_pro_wb_daylight
        WhiteBalance.CLOUDY -> R.string.sheet_pro_wb_cloudy
        WhiteBalance.INCANDESCENT -> R.string.sheet_pro_wb_incandescent
        WhiteBalance.FLUORESCENT -> R.string.sheet_pro_wb_fluorescent
    }

private val LandscapePanelMax = 340.dp
private val ProButtonPadding = 8.dp
private const val ZOOM_STEP = 0.1f
private const val ZOOM_MAJOR = 5
private const val FOCUS_STEP = 0.05f
private const val FOCUS_MAJOR = 5
