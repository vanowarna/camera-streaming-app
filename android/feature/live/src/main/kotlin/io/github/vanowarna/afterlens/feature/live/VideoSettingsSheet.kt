package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ButtonSize
import io.github.vanowarna.afterlens.core.designsystem.CompactSegmentedControl
import io.github.vanowarna.afterlens.core.designsystem.ListGroup
import io.github.vanowarna.afterlens.core.designsystem.ListRow
import io.github.vanowarna.afterlens.core.designsystem.PrimaryButton
import io.github.vanowarna.afterlens.core.designsystem.SegmentedControl
import io.github.vanowarna.afterlens.core.designsystem.SheetScaffold
import io.github.vanowarna.afterlens.core.designsystem.SwitchRow
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.Resolution
import io.github.vanowarna.afterlens.core.model.VideoChoices
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.model.VideoConfig
import io.github.vanowarna.afterlens.core.stream.DataUse
import java.util.Locale
import kotlin.math.abs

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

/** Test tag prefix of the codec control: this prefix plus "control". */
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
 * The Video sheet (P9 Video board): preset segments with the data-use estimate, wheels for size,
 * frame rate and bitrate, codec and keyframe, Steady picture, Sound and the on-screen text.
 * Changes are a draft until Done; swiping the sheet away keeps the old settings.
 *
 * @param cameraName the camera name from Settings, the default name of the on-screen text
 */
@Composable
fun VideoSettingsSheet(
    current: VideoSettings,
    options: VideoOptions,
    cameraName: String = "",
    onApply: (VideoSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(current) }
    val codecOptions = remember(options, draft.video.codec) { options.forCodec(draft.video.codec) }
    LiveSheet(onDismiss = onDismiss) { close ->
        SheetScaffold(
            title = stringResource(R.string.sheet_video_title),
            onClose = null,
            modifier = Modifier.testTag(LiveScreenTags.VIDEO_SHEET),
            headerTrailing = {
                Text(
                    stringResource(R.string.sheet_video_next_start),
                    style = AfterlensType.Caption,
                    color = AfterlensColors.TextSecondary
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PresetBlock(
                    draft = draft,
                    presets = codecOptions.presets,
                    onPreset = { draft = draft.copy(video = it) }
                )
                Wheels(
                    video = draft.video,
                    options = codecOptions,
                    onVideo = { draft = draft.copy(video = it) }
                )
                EncodingGroup(
                    video = draft.video,
                    options = options,
                    onVideo = { draft = draft.copy(video = it) }
                )
                PictureGroup(
                    draft = draft,
                    cameraName = cameraName,
                    onDraft = { draft = it }
                )
            }
            PrimaryButton(
                text = stringResource(R.string.sheet_video_done),
                onClick = {
                    val chosen = draft
                    close { onApply(chosen) }
                },
                size = ButtonSize.Large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(LiveScreenTags.VIDEO_APPLY)
            )
        }
    }
}

@Composable
private fun PresetBlock(
    draft: VideoSettings,
    presets: List<QualityPreset>,
    onPreset: (VideoConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (presets.isNotEmpty()) {
            val choices = VideoPresetChoice.available(presets)
            val selected = VideoPresetChoice.matching(draft.video, presets)
            SegmentedControl(
                options = choices.map { stringResource(it.labelRes) },
                selectedIndex = choices.indexOf(selected),
                onSelect = { index ->
                    // Custom is only a state: it shows that the wheels match no preset.
                    choices[index].preset?.let { onPreset(it.videoFor(draft.video.codec)) }
                }
            )
        }
        val gigabytes = DataUse.estimatedGigabytesPerHour(draft.video, draft.audio)
        Text(
            draft.video.summary() + " · " + stringResource(
                R.string.sheet_video_data_use,
                DataUse.format(gigabytes, Locale.getDefault())
            ),
            style = AfterlensType.Data.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = AfterlensColors.TextSecondary
        )
    }
}

@Composable
private fun Wheels(video: VideoConfig, options: VideoOptions, onVideo: (VideoConfig) -> Unit) {
    val resolution = Resolution(video.width, video.height)
    val resolutions = options.resolutions.ifEmpty { listOf(resolution) }
    val fpsChoices = options.fpsFor(resolution).ifEmpty { listOf(video.fps) }
    WheelGroup {
        WheelPicker(
            title = stringResource(R.string.sheet_video_size),
            items = resolutions,
            selected = resolution.takeIf { it in resolutions } ?: resolutions.first(),
            label = { it.label },
            onSelected = { size ->
                val fps = options.fpsFor(size).let { list ->
                    list.lastOrNull { it <= video.fps } ?: list.firstOrNull()
                } ?: video.fps
                onVideo(
                    video.copy(
                        width = size.width,
                        height = size.height,
                        fps = fps,
                        bitrateBps = VideoChoices.suggestedBitrate(
                            size.width,
                            size.height,
                            fps,
                            video.codec
                        )
                    )
                )
            },
            modifier = Modifier.weight(1f),
            testTag = LiveScreenTags.WHEEL_RESOLUTION
        )
        WheelPicker(
            title = stringResource(R.string.sheet_video_fps),
            items = fpsChoices,
            selected = video.fps.takeIf { it in fpsChoices } ?: fpsChoices.last(),
            label = { it.toString() },
            onSelected = { fps ->
                onVideo(
                    video.copy(
                        fps = fps,
                        bitrateBps = VideoChoices.suggestedBitrate(
                            video.width,
                            video.height,
                            fps,
                            video.codec
                        )
                    )
                )
            },
            modifier = Modifier.weight(1f).wheelDividerStart(),
            testTag = LiveScreenTags.WHEEL_FPS
        )
        WheelPicker(
            title = stringResource(R.string.sheet_video_bitrate),
            items = VideoChoices.bitratesBps,
            selected = VideoChoices.bitratesBps.minByOrNull { abs(it - video.bitrateBps) }
                ?: video.bitrateBps,
            label = ::bitrateWheelLabel,
            onSelected = { onVideo(video.copy(bitrateBps = it)) },
            modifier = Modifier.weight(1f).wheelDividerStart(),
            testTag = LiveScreenTags.WHEEL_BITRATE
        )
    }
}

/** Codec (only when this phone has an H.265 encoder, F-03/F-07) and keyframe interval. */
@Composable
private fun EncodingGroup(
    video: VideoConfig,
    options: VideoOptions,
    onVideo: (VideoConfig) -> Unit
) {
    val codecTitle = stringResource(R.string.sheet_video_codec)
    val codecHint = stringResource(R.string.sheet_video_codec_hint)
    val keyframeTitle = stringResource(R.string.sheet_video_keyframe)
    val keyframeHint = stringResource(R.string.sheet_video_keyframe_hint)
    val keyframes = VideoChoices.keyframeSeconds
    ListGroup(containerColor = AfterlensColors.Layer2) {
        if (options.codecs.size > 1) {
            item {
                ListRow(
                    title = codecTitle,
                    subtitle = codecHint,
                    trailing = {
                        CompactSegmentedControl(
                            options = options.codecs.map { it.label },
                            selectedIndex = options.codecs.indexOf(video.codec),
                            onSelect = { index ->
                                val codec = options.codecs[index]
                                if (codec != video.codec) {
                                    // Re-check size and fps for this encoder; suggest a bitrate.
                                    val next = options.forCodec(codec)
                                    onVideo(
                                        VideoChoices.withCodec(
                                            video,
                                            codec,
                                            next.resolutions,
                                            next.fpsFor
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag(CODEC_TAG_PREFIX + "control")
                        )
                    }
                )
            }
        }
        item {
            ListRow(
                title = keyframeTitle,
                subtitle = keyframeHint,
                trailing = {
                    CompactSegmentedControl(
                        options = keyframes.map { "$it s" },
                        selectedIndex = keyframes.indexOf(video.keyframeIntervalSeconds),
                        onSelect = { index ->
                            onVideo(video.copy(keyframeIntervalSeconds = keyframes[index]))
                        },
                        modifier = Modifier.testTag(LiveScreenTags.WHEEL_KEYFRAME)
                    )
                }
            )
        }
    }
}

/** Steady picture, Sound (the microphone permission is asked on Done) and on-screen text. */
@Composable
private fun PictureGroup(
    draft: VideoSettings,
    cameraName: String,
    onDraft: (VideoSettings) -> Unit
) {
    val steady = stringResource(R.string.sheet_video_steady)
    val steadyHint = stringResource(R.string.sheet_video_steady_hint)
    val sound = stringResource(R.string.sheet_video_sound)
    val soundHint = stringResource(R.string.sheet_video_sound_hint)
    ListGroup(containerColor = AfterlensColors.Layer2) {
        item {
            SwitchRow(
                title = steady,
                checked = draft.stabilization,
                onCheckedChange = { onDraft(draft.copy(stabilization = it)) },
                subtitle = steadyHint
            )
        }
        item {
            // The consent caption is always visible, not only after turning sound on.
            SwitchRow(
                title = sound,
                checked = draft.audio,
                onCheckedChange = { onDraft(draft.copy(audio = it)) },
                subtitle = soundHint,
                modifier = Modifier.testTag(LiveScreenTags.VIDEO_AUDIO)
            )
        }
        osdItems(
            osd = draft.osd,
            cameraName = cameraName,
            onChange = { osd -> onDraft(draft.copy(osd = osd)) }
        )
    }
}

private val VideoPresetChoice.labelRes: Int
    get() = when (this) {
        VideoPresetChoice.SAVER -> R.string.sheet_video_preset_saver
        VideoPresetChoice.BALANCED -> R.string.sheet_video_preset_balanced
        VideoPresetChoice.SHARP -> R.string.sheet_video_preset_sharp
        VideoPresetChoice.CUSTOM -> R.string.sheet_video_preset_custom
    }
