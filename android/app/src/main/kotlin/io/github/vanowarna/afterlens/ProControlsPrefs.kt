package io.github.vanowarna.afterlens

import android.content.SharedPreferences
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.FocusMode
import io.github.vanowarna.afterlens.core.model.WhiteBalance

/** Stores [CameraControlSettings] under their own keys in the camera settings file (P7). */
internal object ProControlsPrefs {
    private const val EV = "pro_ev"
    private const val AE_LOCK = "pro_ae_lock"
    private const val MANUAL_EXPOSURE = "pro_manual_exposure"
    private const val ISO = "pro_iso"
    private const val SHUTTER_NS = "pro_shutter_ns"
    private const val FOCUS_MODE = "pro_focus_mode"
    private const val FOCUS_DISTANCE = "pro_focus_distance"
    private const val WHITE_BALANCE = "pro_white_balance"
    private const val AWB_LOCK = "pro_awb_lock"
    private const val ZOOM = "pro_zoom"
    private const val TORCH = "pro_torch"

    fun load(prefs: SharedPreferences): CameraControlSettings {
        val auto = CameraControlSettings.RESET
        val focus = prefs.getString(FOCUS_MODE, null)
        val whiteBalance = prefs.getString(WHITE_BALANCE, null)
        return CameraControlSettings(
            evSteps = prefs.getInt(EV, auto.evSteps),
            aeLock = prefs.getBoolean(AE_LOCK, auto.aeLock),
            manualExposure = prefs.getBoolean(MANUAL_EXPOSURE, auto.manualExposure),
            iso = prefs.getInt(ISO, auto.iso),
            exposureTimeNs = prefs.getLong(SHUTTER_NS, auto.exposureTimeNs),
            focusMode = FocusMode.entries.firstOrNull { it.name == focus } ?: auto.focusMode,
            focusDistance = prefs.getFloat(FOCUS_DISTANCE, auto.focusDistance),
            whiteBalance = WhiteBalance.entries.firstOrNull { it.name == whiteBalance }
                ?: auto.whiteBalance,
            awbLock = prefs.getBoolean(AWB_LOCK, auto.awbLock),
            zoomRatio = prefs.getFloat(ZOOM, auto.zoomRatio),
            torch = prefs.getBoolean(TORCH, auto.torch)
        )
    }

    fun save(prefs: SharedPreferences, settings: CameraControlSettings) {
        prefs.edit()
            .putInt(EV, settings.evSteps)
            .putBoolean(AE_LOCK, settings.aeLock)
            .putBoolean(MANUAL_EXPOSURE, settings.manualExposure)
            .putInt(ISO, settings.iso)
            .putLong(SHUTTER_NS, settings.exposureTimeNs)
            .putString(FOCUS_MODE, settings.focusMode.name)
            .putFloat(FOCUS_DISTANCE, settings.focusDistance)
            .putString(WHITE_BALANCE, settings.whiteBalance.name)
            .putBoolean(AWB_LOCK, settings.awbLock)
            .putFloat(ZOOM, settings.zoomRatio)
            .putBoolean(TORCH, settings.torch)
            .apply()
    }
}
