package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.model.CameraControlCapabilities
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.FocusMode
import io.github.vanowarna.afterlens.core.model.ProChoices
import io.github.vanowarna.afterlens.core.model.WhiteBalance
import kotlin.math.roundToInt

/** Test tags of the Pro camera controls (P7, F-08). */
object ProControlsTags {
    const val BUTTON = "pro_button"
    const val PANEL = "pro_panel"
    const val RESET = "pro_reset"
    const val CLOSE = "pro_close"
    const val ZOOM = "pro_zoom"
    const val EV = "pro_ev"
    const val AE_LOCK = "pro_ae_lock"
    const val MANUAL_EXPOSURE = "pro_manual_exposure"
    const val ISO = "pro_iso"
    const val SHUTTER = "pro_shutter"
    const val FOCUS_AUTO = "pro_focus_auto"
    const val FOCUS_MANUAL = "pro_focus_manual"
    const val FOCUS_DISTANCE = "pro_focus_distance"
    const val WHITE_BALANCE = "pro_wb_"
    const val AWB_LOCK = "pro_awb_lock"
    const val TORCH = "pro_torch"
}

/**
 * What the Live screen draws over a live camera preview: the Pro button, or the open panel.
 * Nothing when the camera has no Pro controls.
 */
@Composable
internal fun ProLayer(
    state: LiveUiState,
    fps: Int,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    onChange: (CameraControlSettings) -> Unit
) {
    if (!state.proCapabilities.hasAny) return
    Box(Modifier.fillMaxSize()) {
        if (open) {
            ProControlsPanel(
                settings = state.proControls,
                capabilities = state.proCapabilities,
                fps = fps,
                onChange = onChange,
                onClose = { onOpen(false) }
            )
        } else {
            ProButton(onClick = { onOpen(true) }, modifier = Modifier.align(Alignment.TopEnd))
        }
    }
}

/** The "Pro" button drawn over the live preview. */
@Composable
internal fun ProButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(AfterlensDimens.Hairline, AfterlensColors.LineStrong),
        modifier = modifier
            .padding(AfterlensDimens.Space8)
            .heightIn(min = AfterlensDimens.MinTouchTarget)
            .background(
                AfterlensColors.BgBase.copy(alpha = OVERLAY_ALPHA),
                RoundedCornerShape(AfterlensDimens.RadiusLarge)
            )
            .testTag(ProControlsTags.BUTTON)
    ) {
        Text(
            stringResource(R.string.pro_button),
            style = AfterlensType.Label,
            color = AfterlensColors.TextPrimary
        )
    }
}

/**
 * Pro camera controls over the live preview (F-08): every control is shown only when the camera
 * supports it. Each change goes straight to [onChange], already clamped to the camera and to
 * [fps] (doc 05 §3). In portrait the panel covers the lower part of the preview; in landscape the
 * right side, so the picture stays visible while adjusting.
 */
@Composable
internal fun ProControlsPanel(
    settings: CameraControlSettings,
    capabilities: CameraControlCapabilities,
    fps: Int,
    onChange: (CameraControlSettings) -> Unit,
    onClose: () -> Unit
) {
    val change: (CameraControlSettings) -> Unit = { onChange(it.clampTo(capabilities, fps)) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val panelModifier = if (landscape) {
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(minOf(LandscapePanelMax, maxWidth * 0.6f))
        } else {
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.65f)
        }
        Column(
            modifier = panelModifier
                .background(
                    AfterlensColors.BgBase.copy(alpha = PANEL_ALPHA),
                    RoundedCornerShape(AfterlensDimens.RadiusMedium)
                )
                .border(
                    AfterlensDimens.Hairline,
                    AfterlensColors.LineHairline,
                    RoundedCornerShape(AfterlensDimens.RadiusMedium)
                )
                .padding(AfterlensDimens.Space12)
                .verticalScroll(rememberScrollState())
                .testTag(ProControlsTags.PANEL)
        ) {
            PanelHeader(
                canReset = !settings.isAuto,
                onReset = { change(CameraControlSettings.RESET) },
                onClose = onClose
            )
            ProSections(settings, capabilities, fps, change)
        }
    }
}

@Composable
private fun PanelHeader(canReset: Boolean, onReset: () -> Unit, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.pro_title),
            style = AfterlensType.Label,
            color = AfterlensColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onReset,
            enabled = canReset,
            modifier = Modifier.testTag(ProControlsTags.RESET)
        ) {
            Text(
                stringResource(R.string.pro_reset),
                color = if (canReset) AfterlensColors.AccentRed else AfterlensColors.TextTertiary
            )
        }
        TextButton(onClick = onClose, modifier = Modifier.testTag(ProControlsTags.CLOSE)) {
            Text(stringResource(R.string.pro_close), color = AfterlensColors.TextSecondary)
        }
    }
}

@Composable
private fun ProSections(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    fps: Int,
    change: (CameraControlSettings) -> Unit
) {
    if (caps.hasZoom) {
        Labeled(stringResource(R.string.pro_zoom), ProChoices.zoomLabel(s.zoomRatio))
        ProSlider(
            value = s.zoomRatio,
            range = caps.zoomRange,
            onValue = { change(s.copy(zoomRatio = it)) },
            tag = ProControlsTags.ZOOM
        )
    }
    ExposureSection(s, caps, fps, change)
    FocusSection(s, caps, change)
    WhiteBalanceSection(s, caps, change)
    if (caps.torch) {
        SwitchRow(
            label = stringResource(R.string.pro_torch),
            checked = s.torch,
            onChecked = { change(s.copy(torch = it)) },
            tag = ProControlsTags.TORCH
        )
    }
    Text(
        stringResource(R.string.pro_hint),
        style = AfterlensType.Caption,
        color = AfterlensColors.TextTertiary,
        modifier = Modifier.padding(top = AfterlensDimens.Space8)
    )
}

@Composable
private fun ExposureSection(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    fps: Int,
    change: (CameraControlSettings) -> Unit
) {
    // EV and AE lock steer automatic exposure, so they rest while manual exposure is on.
    val auto = !s.manualExposure
    if (caps.hasEv) {
        Labeled(stringResource(R.string.pro_exposure), ProChoices.evLabel(s.evSteps, caps.evStep))
        ProSlider(
            value = s.evSteps.toFloat(),
            range = caps.evRange.first.toFloat()..caps.evRange.last.toFloat(),
            steps = (caps.evRange.last - caps.evRange.first - 1).coerceAtLeast(0),
            enabled = auto,
            onValue = { change(s.copy(evSteps = it.roundToInt())) },
            tag = ProControlsTags.EV
        )
    }
    if (caps.aeLock) {
        SwitchRow(
            label = stringResource(R.string.pro_ae_lock),
            checked = s.aeLock,
            enabled = auto,
            onChecked = { change(s.copy(aeLock = it)) },
            tag = ProControlsTags.AE_LOCK
        )
    }
    if (!caps.hasManualExposure) return
    SwitchRow(
        label = stringResource(R.string.pro_manual_exposure),
        checked = s.manualExposure,
        onChecked = { on ->
            if (on) {
                // Start manual exposure at the 180° shutter for this frame rate (doc 05 §3).
                val shutter = ProChoices.nearest(
                    ProChoices.shutterValuesNs(caps, fps),
                    ProChoices.shutter180Ns(fps)
                ) ?: s.exposureTimeNs
                change(s.copy(manualExposure = true, exposureTimeNs = shutter))
            } else {
                change(s.copy(manualExposure = false))
            }
        },
        tag = ProControlsTags.MANUAL_EXPOSURE
    )
    if (!s.manualExposure) return
    val isoValues = ProChoices.isoValues(caps)
    StepSlider(
        label = stringResource(R.string.pro_iso),
        values = isoValues,
        selected = isoValues.minByOrNull { kotlin.math.abs(it - s.iso) } ?: s.iso,
        valueLabel = { it.toString() },
        onSelected = { change(s.copy(iso = it)) },
        tag = ProControlsTags.ISO
    )
    val shutters = ProChoices.shutterValuesNs(caps, fps)
    StepSlider(
        label = stringResource(R.string.pro_shutter),
        values = shutters,
        selected = ProChoices.nearest(shutters, s.exposureTimeNs) ?: s.exposureTimeNs,
        valueLabel = ProChoices::shutterLabel,
        onSelected = { change(s.copy(exposureTimeNs = it)) },
        tag = ProControlsTags.SHUTTER
    )
    Text(
        stringResource(
            R.string.pro_shutter_hint,
            fps,
            ProChoices.shutterLabel(ProChoices.shutter180Ns(fps))
        ),
        style = AfterlensType.Caption,
        color = AfterlensColors.TextTertiary
    )
}

@Composable
private fun FocusSection(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    change: (CameraControlSettings) -> Unit
) {
    // Fixed-focus cameras (most front cameras) have nothing to adjust: hidden (doc 05 §5).
    if (!caps.hasManualFocus) return
    val manual = s.focusMode == FocusMode.MANUAL
    Labeled(
        stringResource(R.string.pro_focus),
        if (manual) ProChoices.focusLabel(s.focusDistance) else ""
    )
    ChipRow {
        ProChip(
            text = stringResource(R.string.pro_focus_auto),
            selected = !manual,
            onClick = { change(s.copy(focusMode = FocusMode.AUTO)) },
            tag = ProControlsTags.FOCUS_AUTO
        )
        ProChip(
            text = stringResource(R.string.pro_focus_manual),
            selected = manual,
            onClick = { change(s.copy(focusMode = FocusMode.MANUAL)) },
            tag = ProControlsTags.FOCUS_MANUAL
        )
    }
    if (!manual) return
    // Left is near (the closest focus), right is infinity (0 diopters).
    val nearest = caps.minFocusDistance
    ProSlider(
        value = 1f - s.focusDistance / nearest,
        range = 0f..1f,
        onValue = { change(s.copy(focusDistance = (1f - it) * nearest)) },
        tag = ProControlsTags.FOCUS_DISTANCE
    )
    Row(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.pro_focus_near),
            style = AfterlensType.Caption,
            color = AfterlensColors.TextTertiary,
            modifier = Modifier.weight(1f)
        )
        Text(
            stringResource(R.string.pro_focus_far),
            style = AfterlensType.Caption,
            color = AfterlensColors.TextTertiary
        )
    }
}

@Composable
private fun WhiteBalanceSection(
    s: CameraControlSettings,
    caps: CameraControlCapabilities,
    change: (CameraControlSettings) -> Unit
) {
    if (caps.hasWhiteBalance) {
        Labeled(stringResource(R.string.pro_white_balance), "")
        ChipRow {
            WhiteBalance.entries.filter { it in caps.whiteBalanceModes }.forEach { mode ->
                ProChip(
                    text = stringResource(mode.labelRes()),
                    selected = s.whiteBalance == mode,
                    onClick = { change(s.copy(whiteBalance = mode)) },
                    tag = ProControlsTags.WHITE_BALANCE + mode.name.lowercase()
                )
            }
        }
    }
    if (caps.awbLock) {
        SwitchRow(
            label = stringResource(R.string.pro_awb_lock),
            checked = s.awbLock,
            onChecked = { change(s.copy(awbLock = it)) },
            tag = ProControlsTags.AWB_LOCK
        )
    }
}

private fun WhiteBalance.labelRes(): Int = when (this) {
    WhiteBalance.AUTO -> R.string.pro_wb_auto
    WhiteBalance.DAYLIGHT -> R.string.pro_wb_daylight
    WhiteBalance.CLOUDY -> R.string.pro_wb_cloudy
    WhiteBalance.INCANDESCENT -> R.string.pro_wb_incandescent
    WhiteBalance.FLUORESCENT -> R.string.pro_wb_fluorescent
}

@Composable
private fun Labeled(label: String, value: String) {
    Spacer(Modifier.height(AfterlensDimens.Space8))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = AfterlensType.Caption,
            color = AfterlensColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(value, style = AfterlensType.ReadoutSmall, color = AfterlensColors.TextPrimary)
    }
}

@Composable
private fun ProSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValue: (Float) -> Unit,
    tag: String,
    steps: Int = 0,
    enabled: Boolean = true
) {
    Slider(
        value = value.coerceIn(range),
        onValueChange = onValue,
        valueRange = range,
        steps = steps,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = AfterlensColors.TextPrimary,
            activeTrackColor = AfterlensColors.AccentRed,
            inactiveTrackColor = AfterlensColors.LineStrong
        ),
        modifier = Modifier.testTag(tag)
    )
}

/** A slider that snaps to [values] (ISO and shutter stops). */
@Composable
private fun <T> StepSlider(
    label: String,
    values: List<T>,
    selected: T,
    valueLabel: (T) -> String,
    onSelected: (T) -> Unit,
    tag: String
) {
    if (values.isEmpty()) return
    val index = values.indexOf(selected).coerceAtLeast(0)
    Labeled(label, valueLabel(values[index]))
    if (values.size < 2) return
    ProSlider(
        value = index.toFloat(),
        range = 0f..values.lastIndex.toFloat(),
        steps = (values.size - 2).coerceAtLeast(0),
        onValue = { onSelected(values[it.roundToInt().coerceIn(0, values.lastIndex)]) },
        tag = tag
    )
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    tag: String,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AfterlensDimens.MinTouchTarget),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = AfterlensType.Body,
            color = if (enabled) AfterlensColors.TextPrimary else AfterlensColors.TextTertiary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            enabled = enabled,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)
    ) { content() }
}

@Composable
private fun ProChip(text: String, selected: Boolean, onClick: () -> Unit, tag: String) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(
            AfterlensDimens.Hairline,
            if (selected) AfterlensColors.TextPrimary else AfterlensColors.LineStrong
        ),
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text,
            style = AfterlensType.Label,
            color = if (selected) AfterlensColors.TextPrimary else AfterlensColors.TextSecondary
        )
    }
}

private val LandscapePanelMax = 340.dp
private const val PANEL_ALPHA = 0.88f
private const val OVERLAY_ALPHA = 0.6f
