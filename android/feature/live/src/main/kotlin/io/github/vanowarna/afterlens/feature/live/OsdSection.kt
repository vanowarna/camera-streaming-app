package io.github.vanowarna.afterlens.feature.live

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import io.github.vanowarna.afterlens.core.designsystem.AfterlensSwitch
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ListGroupScope
import io.github.vanowarna.afterlens.core.designsystem.SwitchRow
import io.github.vanowarna.afterlens.core.model.OsdPosition
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.OsdText
import java.util.Locale
import kotlinx.coroutines.delay

/** Test tags of the on-screen text controls (F-13). */
object OsdTags {
    const val SWITCH = "video_osd"
    const val TIME = "video_osd_time"
    const val SHOW_NAME = "video_osd_show_name"
    const val NAME = "video_osd_name"

    /** A position button: this prefix plus "top_left", "bottom_right", … */
    const val POSITION_PREFIX = "video_osd_pos_"
}

/**
 * The "Date and name on video" rows of the Video sheet (F-13, P9 Video board): the switch with a
 * live mono preview, then (when on) the four corner buttons, what to show and the name. A blank
 * name uses [cameraName] (Settings → Name), or the phone's name before one is set.
 */
internal fun ListGroupScope.osdItems(
    osd: OsdSettings,
    cameraName: String,
    onChange: (OsdSettings) -> Unit
) {
    item {
        val context = LocalContext.current
        val fallbackName = remember(context, cameraName) {
            cameraName.ifBlank { phoneName(context) }
        }
        val now by produceState(System.currentTimeMillis()) {
            while (true) {
                delay(PREVIEW_TICK_MILLIS)
                value = System.currentTimeMillis()
            }
        }
        val preview = OsdText.format(osd, now, defaultName = fallbackName)
        SwitchRow(
            title = stringResource(R.string.sheet_video_osd),
            checked = osd.enabled,
            onCheckedChange = { onChange(osd.copy(enabled = it)) },
            subtitle = if (osd.enabled && preview.isNotEmpty()) {
                preview
            } else {
                stringResource(R.string.sheet_video_osd_off)
            },
            subtitleMono = osd.enabled && preview.isNotEmpty(),
            modifier = Modifier.testTag(OsdTags.SWITCH)
        )
    }
    if (!osd.enabled) return
    item {
        val context = LocalContext.current
        val fallbackName = remember(context, cameraName) {
            cameraName.ifBlank { phoneName(context) }
        }
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OsdPosition.entries.forEach { position ->
                    CornerButton(
                        position = position,
                        selected = osd.position == position,
                        onClick = { onChange(osd.copy(position = position)) }
                    )
                }
            }
            SmallSwitch(
                title = stringResource(R.string.sheet_video_osd_time),
                checked = osd.showTime,
                onCheckedChange = { onChange(osd.copy(showTime = it)) },
                tag = OsdTags.TIME
            )
            SmallSwitch(
                title = stringResource(R.string.sheet_video_osd_name),
                checked = osd.showName,
                onCheckedChange = { onChange(osd.copy(showName = it)) },
                tag = OsdTags.SHOW_NAME
            )
            if (osd.showName) {
                NameField(
                    value = osd.name,
                    placeholder = fallbackName,
                    onValueChange = {
                        onChange(osd.copy(name = it.take(OsdSettings.MAX_NAME_LENGTH)))
                    }
                )
            }
        }
    }
}

/** A 52 × 34 frame with a bar in its corner: where the text goes. */
@Composable
private fun CornerButton(position: OsdPosition, selected: Boolean, onClick: () -> Unit) {
    val shape = AfterlensShapes.Chip
    val alignment = when (position) {
        OsdPosition.TOP_LEFT -> Alignment.TopStart
        OsdPosition.TOP_RIGHT -> Alignment.TopEnd
        OsdPosition.BOTTOM_LEFT -> Alignment.BottomStart
        OsdPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
    }
    val label = stringResource(position.label)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = 52.dp, height = 34.dp)
            .clip(shape)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) AfterlensColors.TextPrimary else AfterlensColors.LineStrong,
                shape
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(OsdTags.POSITION_PREFIX + position.name.lowercase(Locale.US))
            .padding(5.dp),
        contentAlignment = alignment
    ) {
        Box(
            Modifier
                .size(width = 18.dp, height = 4.dp)
                .background(
                    if (selected) AfterlensColors.TextPrimary else AfterlensColors.TextDisabled,
                    RoundedCornerShape(1.dp)
                )
        )
    }
}

@Composable
private fun SmallSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = AfterlensType.Callout,
            color = AfterlensColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        AfterlensSwitch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun NameField(value: String, placeholder: String, onValueChange: (String) -> Unit) {
    val label = stringResource(R.string.sheet_video_osd_name_field)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = AfterlensType.Caption, color = AfterlensColors.TextSecondary)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = AfterlensType.Body.copy(color = AfterlensColors.TextPrimary),
            cursorBrush = SolidColor(AfterlensColors.TextPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .semantics { contentDescription = label }
                .testTag(OsdTags.NAME),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AfterlensColors.Base, AfterlensShapes.SmallButton)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = AfterlensType.Body,
                            color = AfterlensColors.TextTertiary,
                            maxLines = 1
                        )
                    }
                    inner()
                }
            }
        )
    }
}

private val OsdPosition.label: Int
    get() = when (this) {
        OsdPosition.TOP_LEFT -> R.string.video_osd_top_left
        OsdPosition.TOP_RIGHT -> R.string.video_osd_top_right
        OsdPosition.BOTTOM_LEFT -> R.string.video_osd_bottom_left
        OsdPosition.BOTTOM_RIGHT -> R.string.video_osd_bottom_right
    }

/** The phone's name as the user set it (Settings > About phone), else the model name. */
private fun phoneName(context: Context): String = runCatching {
    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
}.getOrNull()?.takeIf { it.isNotBlank() } ?: Build.MODEL

private const val PREVIEW_TICK_MILLIS = 1_000L
