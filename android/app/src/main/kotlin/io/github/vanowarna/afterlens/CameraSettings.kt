package io.github.vanowarna.afterlens

import android.content.Context
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.OsdPosition
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.model.VideoConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The user's camera choices, kept across launches (P3-T05; custom values since P6). */
data class CameraSelection(
    val video: VideoConfig = QualityPreset.STANDARD.video,
    val facing: CameraFacing = CameraFacing.BACK,
    val stabilization: Boolean = false,
    /** Stream sound from the microphone (F-09). Off by default: it needs consent in some places. */
    val audio: Boolean = false,
    /** Date-time / name text burned into the stream (F-13, P8). Off by default. */
    val osd: OsdSettings = OsdSettings()
)

/**
 * Stores [CameraSelection] in SharedPreferences. Small and synchronous on purpose: two values,
 * read once at launch (ADR-0003 keeps dependencies minimal; DataStore can replace it later).
 */
class CameraSettings(context: Context) {
    private val prefs = context.getSharedPreferences("camera_settings", Context.MODE_PRIVATE)

    private val _selection = MutableStateFlow(load())
    val selection: StateFlow<CameraSelection> = _selection.asStateFlow()

    private val _controls = MutableStateFlow(ProControlsPrefs.load(prefs))

    /** The Pro camera values (F-08, P7); they survive stream restarts and app relaunches. */
    val controls: StateFlow<CameraControlSettings> = _controls.asStateFlow()

    fun updateControls(next: CameraControlSettings) {
        _controls.value = next
        ProControlsPrefs.save(prefs, next)
    }

    /** True once the app has shown the system camera-permission dialog. */
    var askedForCamera: Boolean
        get() = prefs.getBoolean(KEY_ASKED_CAMERA, false)
        set(value) = prefs.edit().putBoolean(KEY_ASKED_CAMERA, value).apply()

    /** True once the app has shown the system microphone-permission dialog (F-09). */
    var askedForMicrophone: Boolean
        get() = prefs.getBoolean(KEY_ASKED_MICROPHONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ASKED_MICROPHONE, value).apply()

    /** True once the app has asked for the notification permission (Android 13+). */
    var askedForNotifications: Boolean
        get() = prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)
        set(value) = prefs.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, value).apply()

    fun update(transform: (CameraSelection) -> CameraSelection) {
        val next = transform(_selection.value)
        _selection.value = next
        prefs.edit()
            .putInt(KEY_WIDTH, next.video.width)
            .putInt(KEY_HEIGHT, next.video.height)
            .putInt(KEY_FPS, next.video.fps)
            .putInt(KEY_BITRATE, next.video.bitrateBps)
            .putInt(KEY_KEYFRAME, next.video.keyframeIntervalSeconds)
            .putString(KEY_CODEC, next.video.codec.name)
            .putString(KEY_FACING, next.facing.name)
            .putBoolean(KEY_STABILIZATION, next.stabilization)
            .putBoolean(KEY_AUDIO, next.audio)
            .putBoolean(KEY_OSD_ENABLED, next.osd.enabled)
            .putBoolean(KEY_OSD_TIME, next.osd.showTime)
            .putBoolean(KEY_OSD_SHOW_NAME, next.osd.showName)
            .putString(KEY_OSD_NAME, next.osd.name)
            .putString(KEY_OSD_POSITION, next.osd.position.name)
            .apply()
    }

    private fun load(): CameraSelection {
        // P3–P5 stored a preset name; use it until the user saves custom values.
        val legacy = enumOrDefault(prefs.getString(KEY_PRESET, null), QualityPreset.STANDARD).video
        val video = if (prefs.contains(KEY_WIDTH)) {
            VideoConfig(
                width = prefs.getInt(KEY_WIDTH, legacy.width),
                height = prefs.getInt(KEY_HEIGHT, legacy.height),
                fps = prefs.getInt(KEY_FPS, legacy.fps),
                bitrateBps = prefs.getInt(KEY_BITRATE, legacy.bitrateBps),
                keyframeIntervalSeconds = prefs.getInt(
                    KEY_KEYFRAME,
                    legacy.keyframeIntervalSeconds
                ),
                // Saved before P7: always H.264.
                codec = enumOrDefault(prefs.getString(KEY_CODEC, null), VideoCodec.H264)
            ).takeIf { it.validate().isEmpty() } ?: legacy
        } else {
            legacy
        }
        return CameraSelection(
            video = video,
            facing = enumOrDefault(prefs.getString(KEY_FACING, null), CameraFacing.BACK),
            stabilization = prefs.getBoolean(KEY_STABILIZATION, false),
            audio = prefs.getBoolean(KEY_AUDIO, false),
            osd = OsdSettings(
                enabled = prefs.getBoolean(KEY_OSD_ENABLED, false),
                showTime = prefs.getBoolean(KEY_OSD_TIME, true),
                showName = prefs.getBoolean(KEY_OSD_SHOW_NAME, true),
                name = prefs.getString(KEY_OSD_NAME, null).orEmpty()
                    .take(OsdSettings.MAX_NAME_LENGTH),
                position = enumOrDefault(
                    prefs.getString(KEY_OSD_POSITION, null),
                    OsdPosition.TOP_LEFT
                )
            )
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private companion object {
        const val KEY_PRESET = "preset"
        const val KEY_WIDTH = "width"
        const val KEY_HEIGHT = "height"
        const val KEY_FPS = "fps"
        const val KEY_BITRATE = "bitrate"
        const val KEY_KEYFRAME = "keyframe"
        const val KEY_CODEC = "codec"
        const val KEY_STABILIZATION = "stabilization"
        const val KEY_AUDIO = "audio"
        const val KEY_FACING = "facing"
        const val KEY_OSD_ENABLED = "osd_enabled"
        const val KEY_OSD_TIME = "osd_time"
        const val KEY_OSD_SHOW_NAME = "osd_show_name"
        const val KEY_OSD_NAME = "osd_name"
        const val KEY_OSD_POSITION = "osd_position"
        const val KEY_ASKED_CAMERA = "asked_camera"
        const val KEY_ASKED_MICROPHONE = "asked_microphone"
        const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"
    }
}
