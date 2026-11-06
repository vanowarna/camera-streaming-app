package io.github.vanowarna.afterlens.feature.live

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.model.OsdPosition
import io.github.vanowarna.afterlens.core.model.OsdSettings
import java.util.Locale

/** Test tags of the on-screen text controls (F-13). */
object OsdTags {
    const val SWITCH = "video_osd"
    const val TIME = "video_osd_time"
    const val SHOW_NAME = "video_osd_show_name"
    const val NAME = "video_osd_name"

    /** A position chip: this prefix plus "top_left", "bottom_right", … */
    const val POSITION_PREFIX = "video_osd_pos_"
}

/**
 * The "On-screen text" part of the video settings (F-13): on/off, what to show, the camera name
 * (empty = the phone's name, shown as the placeholder) and the corner.
 */
@Composable
internal fun OsdSection(osd: OsdSettings, onChange: (OsdSettings) -> Unit) {
    val context = LocalContext.current
    val phoneName = remember(context) { phoneName(context) }
    Spacer(Modifier.height(AfterlensDimens.Space16))
    SwitchRow(
        title = stringResource(R.string.video_osd),
        hint = stringResource(R.string.video_osd_hint),
        checked = osd.enabled,
        onCheckedChange = { onChange(osd.copy(enabled = it)) },
        tag = OsdTags.SWITCH
    )
    if (!osd.enabled) return

    Spacer(Modifier.height(AfterlensDimens.Space8))
    SwitchRow(
        title = stringResource(R.string.video_osd_time),
        hint = null,
        checked = osd.showTime,
        onCheckedChange = { onChange(osd.copy(showTime = it)) },
        tag = OsdTags.TIME
    )
    SwitchRow(
        title = stringResource(R.string.video_osd_show_name),
        hint = null,
        checked = osd.showName,
        onCheckedChange = { onChange(osd.copy(showName = it)) },
        tag = OsdTags.SHOW_NAME
    )
    OutlinedTextField(
        value = osd.name,
        onValueChange = { onChange(osd.copy(name = it.take(OsdSettings.MAX_NAME_LENGTH))) },
        enabled = osd.showName,
        label = { Text(stringResource(R.string.video_osd_name_label)) },
        placeholder = { Text(phoneName) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(OsdTags.NAME)
    )

    Spacer(Modifier.height(AfterlensDimens.Space12))
    Text(
        stringResource(R.string.video_osd_position),
        style = AfterlensType.Caption,
        color = AfterlensColors.TextTertiary
    )
    Spacer(Modifier.height(AfterlensDimens.Space4))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)
    ) {
        OsdPosition.entries.forEach { position ->
            val selected = osd.position == position
            OutlinedButton(
                onClick = { onChange(osd.copy(position = position)) },
                border = BorderStroke(
                    AfterlensDimens.Hairline,
                    if (selected) AfterlensColors.TextPrimary else AfterlensColors.LineStrong
                ),
                modifier = Modifier.testTag(
                    OsdTags.POSITION_PREFIX + position.name.lowercase(Locale.US)
                )
            ) {
                Text(
                    stringResource(position.label),
                    style = AfterlensType.Label,
                    color = if (selected) {
                        AfterlensColors.TextPrimary
                    } else {
                        AfterlensColors.TextSecondary
                    }
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    hint: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AfterlensType.Label, color = AfterlensColors.TextPrimary)
            if (hint != null) {
                Text(hint, style = AfterlensType.Caption, color = AfterlensColors.TextTertiary)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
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
