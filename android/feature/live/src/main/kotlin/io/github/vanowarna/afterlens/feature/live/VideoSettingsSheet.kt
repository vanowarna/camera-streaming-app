package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.Resolution
import io.github.vanowarna.afterlens.core.model.VideoChoices
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.model.VideoConfig
import java.util.Locale

/**
 * Everything the user chooses before START (owner feedback, P6). The stream's orientation is not
 * a setting: it follows how the phone is held at START.
 */
data class VideoSettings(
    val video: VideoConfig,
    val stabilization: Boolean = false,
    /** Stream sound from the microphone (F-09). */
    val audio: Boolean = false,
    /** Date-time / name text burned into the video (F-13). */
    val osd: OsdSettings = OsdSettings()
)

/**
 * What this phone's current camera can do with [codec], for the settings wheels. [codecs] lists
 * the codecs to offer (the codec row shows only with more than one); [forCodec] gives the
 * options for another codec, because encoders differ in the sizes and frame rates they accept.
 */
class VideoOptions(
    val presets: List<QualityPreset>,
    val resolutions: List<Resolution>,
    val fpsFor: (Resolution) -> List<Int>,
    val codec: VideoCodec = VideoCodec.H264,
    val codecs: List<VideoCodec> = listOf(codec),
    private val optionsFor: ((VideoCodec) -> VideoOptions)? = null
) {
    fun forCodec(codec: VideoCodec): VideoOptions =
        if (codec == this.codec) this else optionsFor?.invoke(codec) ?: this
}

/** Test tag of a codec chip: this prefix plus "h264" or "h265". */
const val CODEC_TAG_PREFIX = "video_codec_"

/** Codec names as players and NVRs show them. */
val VideoCodec.label: String
    get() = when (this) {
        VideoCodec.H264 -> "H.264"
        VideoCodec.H265 -> "H.265"
    }

/** "1080p · 25 fps · 4 Mb/s", with " · H.265" when not H.264. */
fun VideoConfig.summary(): String =
    "${Resolution(width, height).label} · $fps fps · ${formatBitrate(bitrateBps)}" +
        if (codec == VideoCodec.H264) "" else " · ${codec.label}"

internal fun formatBitrate(bps: Int): String = if (bps % 1_000_000 == 0) {
    "${bps / 1_000_000} Mb/s"
} else {
    String.format(Locale.US, "%.1f Mb/s", bps / 1_000_000.0)
}

/**
 * Full-screen picker: quick presets, then wheels for resolution, frame rate, bitrate and
 * keyframe interval, then stabilization, audio and the on-screen text.
 */
@Composable
fun VideoSettingsSheet(
    current: VideoSettings,
    options: VideoOptions,
    onApply: (VideoSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(current) }
    val codecOptions = remember(options, draft.video.codec) { options.forCodec(draft.video.codec) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AfterlensColors.BgBase)
                .safeDrawingPadding()
                .padding(AfterlensDimens.ScreenMargin)
                .verticalScroll(rememberScrollState())
                .testTag(LiveScreenTags.VIDEO_SHEET)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.video_title),
                    style = AfterlensType.Title,
                    color = AfterlensColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) {
                    Text(
                        stringResource(R.string.connect_close),
                        color = AfterlensColors.TextSecondary
                    )
                }
            }

            // H.265 is offered only if this phone has an encoder for it (F-03, F-07).
            if (options.codecs.size > 1) {
                SectionLabel(stringResource(R.string.video_codec))
                Row(horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)) {
                    options.codecs.forEach { codec ->
                        Chip(
                            text = codec.label,
                            selected = draft.video.codec == codec,
                            onClick = {
                                if (draft.video.codec != codec) {
                                    // Re-check size and fps for this encoder; suggest a bitrate.
                                    val next = options.forCodec(codec)
                                    draft = draft.copy(
                                        video = VideoChoices.withCodec(
                                            draft.video,
                                            codec,
                                            next.resolutions,
                                            next.fpsFor
                                        )
                                    )
                                }
                            },
                            tag = CODEC_TAG_PREFIX + codec.name.lowercase(Locale.US)
                        )
                    }
                }
                Spacer(Modifier.height(AfterlensDimens.Space4))
                Text(
                    stringResource(R.string.video_codec_hint),
                    style = AfterlensType.Caption,
                    color = AfterlensColors.TextTertiary
                )
            }

            if (codecOptions.presets.isNotEmpty()) {
                SectionLabel(stringResource(R.string.video_presets))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)
                ) {
                    codecOptions.presets.forEach { preset ->
                        val presetVideo = preset.videoFor(draft.video.codec)
                        Chip(
                            text = presetVideo.summary(),
                            selected = draft.video == presetVideo,
                            onClick = { draft = draft.copy(video = presetVideo) }
                        )
                    }
                }
            }

            SectionLabel(stringResource(R.string.video_custom))
            val resolution = Resolution(draft.video.width, draft.video.height)
            val resolutions = codecOptions.resolutions.ifEmpty { listOf(resolution) }
            val fpsChoices = codecOptions.fpsFor(resolution).ifEmpty { listOf(draft.video.fps) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space4)
            ) {
                WheelPicker(
                    title = stringResource(R.string.video_resolution),
                    items = resolutions,
                    selected = resolution.takeIf { it in resolutions } ?: resolutions.first(),
                    label = { it.label },
                    onSelected = { size ->
                        val fps = codecOptions.fpsFor(size).let { list ->
                            list.lastOrNull { it <= draft.video.fps } ?: list.firstOrNull()
                        } ?: draft.video.fps
                        draft = draft.copy(
                            video = draft.video.copy(
                                width = size.width,
                                height = size.height,
                                fps = fps,
                                bitrateBps = VideoChoices.suggestedBitrate(
                                    size.width,
                                    size.height,
                                    fps,
                                    draft.video.codec
                                )
                            )
                        )
                    },
                    modifier = Modifier.weight(1.3f),
                    testTag = LiveScreenTags.WHEEL_RESOLUTION
                )
                WheelPicker(
                    title = stringResource(R.string.video_fps),
                    items = fpsChoices,
                    selected = draft.video.fps.takeIf { it in fpsChoices } ?: fpsChoices.last(),
                    label = { it.toString() },
                    onSelected = { fps ->
                        draft = draft.copy(
                            video = draft.video.copy(
                                fps = fps,
                                bitrateBps = VideoChoices.suggestedBitrate(
                                    draft.video.width,
                                    draft.video.height,
                                    fps,
                                    draft.video.codec
                                )
                            )
                        )
                    },
                    modifier = Modifier.weight(0.8f),
                    testTag = LiveScreenTags.WHEEL_FPS
                )
                WheelPicker(
                    title = stringResource(R.string.video_bitrate),
                    items = VideoChoices.bitratesBps,
                    selected = VideoChoices.bitratesBps.minByOrNull {
                        kotlin.math.abs(it - draft.video.bitrateBps)
                    } ?: draft.video.bitrateBps,
                    label = ::formatBitrate,
                    onSelected = { draft = draft.copy(video = draft.video.copy(bitrateBps = it)) },
                    modifier = Modifier.weight(1.2f),
                    testTag = LiveScreenTags.WHEEL_BITRATE
                )
                WheelPicker(
                    title = stringResource(R.string.video_keyframe),
                    items = VideoChoices.keyframeSeconds,
                    selected = draft.video.keyframeIntervalSeconds
                        .takeIf { it in VideoChoices.keyframeSeconds } ?: 2,
                    label = { "$it s" },
                    onSelected = {
                        draft = draft.copy(video = draft.video.copy(keyframeIntervalSeconds = it))
                    },
                    modifier = Modifier.weight(0.8f),
                    testTag = LiveScreenTags.WHEEL_KEYFRAME
                )
            }
            Text(
                stringResource(R.string.video_wheel_hint),
                style = AfterlensType.Caption,
                color = AfterlensColors.TextTertiary
            )

            Spacer(Modifier.height(AfterlensDimens.Space16))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.video_stabilization),
                        style = AfterlensType.Label,
                        color = AfterlensColors.TextPrimary
                    )
                    Text(
                        stringResource(R.string.video_stabilization_hint),
                        style = AfterlensType.Caption,
                        color = AfterlensColors.TextTertiary
                    )
                }
                Switch(
                    checked = draft.stabilization,
                    onCheckedChange = { draft = draft.copy(stabilization = it) }
                )
            }

            Spacer(Modifier.height(AfterlensDimens.Space16))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.video_audio),
                        style = AfterlensType.Label,
                        color = AfterlensColors.TextPrimary
                    )
                    Text(
                        stringResource(R.string.video_audio_hint),
                        style = AfterlensType.Caption,
                        color = AfterlensColors.TextTertiary
                    )
                }
                Switch(
                    checked = draft.audio,
                    onCheckedChange = { draft = draft.copy(audio = it) },
                    modifier = Modifier.testTag(LiveScreenTags.VIDEO_AUDIO)
                )
            }
            if (draft.audio) {
                Text(
                    stringResource(R.string.video_audio_legal),
                    style = AfterlensType.Caption,
                    color = AfterlensColors.StatusAmber,
                    modifier = Modifier.testTag(LiveScreenTags.AUDIO_LEGAL)
                )
            }

            OsdSection(osd = draft.osd, onChange = { draft = draft.copy(osd = it) })

            Spacer(Modifier.height(AfterlensDimens.Space24))
            Text(
                draft.video.summary(),
                style = AfterlensType.ReadoutSmall,
                color = AfterlensColors.TextSecondary
            )
            Spacer(Modifier.height(AfterlensDimens.Space8))
            Button(
                onClick = { onApply(draft) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AfterlensColors.AccentRed,
                    contentColor = AfterlensColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(LiveScreenTags.VIDEO_APPLY)
            ) {
                Text(stringResource(R.string.video_apply).uppercase(), style = AfterlensType.Label)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Spacer(Modifier.height(AfterlensDimens.Space24))
    Text(text, style = AfterlensType.Label, color = AfterlensColors.TextTertiary)
    Spacer(Modifier.height(AfterlensDimens.Space8))
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit, tag: String = "") {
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
