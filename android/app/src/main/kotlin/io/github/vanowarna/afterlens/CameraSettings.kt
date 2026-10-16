package io.github.vanowarna.afterlens

import android.content.Context
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.QualityPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The user's camera choices, kept across launches (P3-T05). */
data class CameraSelection(
    val preset: QualityPreset = QualityPreset.STANDARD,
    val facing: CameraFacing = CameraFacing.BACK
)

/**
 * Stores [CameraSelection] in SharedPreferences. Small and synchronous on purpose: two values,
 * read once at launch (ADR-0003 keeps dependencies minimal; DataStore can replace it later).
 */
class CameraSettings(context: Context) {
    private val prefs = context.getSharedPreferences("camera_settings", Context.MODE_PRIVATE)

    private val _selection = MutableStateFlow(load())
    val selection: StateFlow<CameraSelection> = _selection.asStateFlow()

    /** True once the app has shown the system camera-permission dialog. */
    var askedForCamera: Boolean
        get() = prefs.getBoolean(KEY_ASKED_CAMERA, false)
        set(value) = prefs.edit().putBoolean(KEY_ASKED_CAMERA, value).apply()

    /** True once the app has asked for the notification permission (Android 13+). */
    var askedForNotifications: Boolean
        get() = prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)
        set(value) = prefs.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, value).apply()

    fun update(transform: (CameraSelection) -> CameraSelection) {
        val next = transform(_selection.value)
        _selection.value = next
        prefs.edit()
            .putString(KEY_PRESET, next.preset.name)
            .putString(KEY_FACING, next.facing.name)
            .apply()
    }

    private fun load() = CameraSelection(
        preset = enumOrDefault(prefs.getString(KEY_PRESET, null), QualityPreset.STANDARD),
        facing = enumOrDefault(prefs.getString(KEY_FACING, null), CameraFacing.BACK)
    )

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private companion object {
        const val KEY_PRESET = "preset"
        const val KEY_FACING = "facing"
        const val KEY_ASKED_CAMERA = "asked_camera"
        const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"
    }
}
