package io.github.vanowarna.afterlens.core.server

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.os.Build
import io.github.vanowarna.afterlens.core.model.CameraControlCapabilities
import io.github.vanowarna.afterlens.core.model.WhiteBalance

/**
 * Reads which Pro controls a camera supports from its [CameraCharacteristics] (doc 05 §1, P7).
 * Used by [CapabilityProbe] for the UI and by [RtspStreamEngine] to clamp values to the camera
 * that is actually open.
 */
internal object CameraControlProbe {

    fun read(chars: CameraCharacteristics): CameraControlCapabilities {
        val legacy = chars.safeGet(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL) ==
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY
        val capabilities =
            chars.safeGet(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
        // doc 05 §5: LEGACY cameras ignore most manual keys, so manual sections stay hidden.
        val manualSensor = !legacy &&
            CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in capabilities
        val afModes = chars.safeGet(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: IntArray(0)
        val canFocusManually = !legacy && CameraMetadata.CONTROL_AF_MODE_OFF in afModes

        val ev = chars.safeGet(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        val evStep = chars.safeGet(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)
        val iso = chars.safeGet(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val shutter = chars.safeGet(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val minFocus = chars.safeGet(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
        val awbModes = chars.safeGet(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)
            ?: IntArray(0)
        val presets = WhiteBalance.entries.filter { it.awbMode in awbModes }

        return CameraControlCapabilities(
            evRange = ev?.let { it.lower..it.upper } ?: 0..0,
            evStep = evStep?.toFloat() ?: 0f,
            isoRange = iso?.takeIf { manualSensor }?.let { it.lower..it.upper },
            exposureTimeRangeNs = shutter?.takeIf { manualSensor }?.let { it.lower..it.upper },
            minFocusDistance = if (canFocusManually) minFocus ?: 0f else 0f,
            whiteBalanceModes = setOf(WhiteBalance.AUTO) + presets,
            zoomRange = zoomRange(chars, legacy),
            torch = chars.safeGet(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true,
            aeLock = chars.safeGet(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE) == true,
            awbLock = chars.safeGet(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE) == true
        )
    }

    /** The same zoom range RootEncoder's `Camera2Source.getZoomRange()` uses. */
    private fun zoomRange(
        characteristics: CameraCharacteristics,
        legacy: Boolean
    ): ClosedFloatingPointRange<Float> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !legacy) {
            characteristics.safeGet(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.let {
                return it.lower..it.upper
            }
        }
        val max = characteristics.safeGet(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)
            ?: 1f
        return 1f..max.coerceAtLeast(1f)
    }

    /** Some devices throw for keys they don't know; treat that as "not supported". */
    private fun <T> CameraCharacteristics.safeGet(key: CameraCharacteristics.Key<T>): T? = try {
        get(key)
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** The Camera2 `CONTROL_AWB_MODE_*` value of this preset. */
internal val WhiteBalance.awbMode: Int
    get() = when (this) {
        WhiteBalance.AUTO -> CameraMetadata.CONTROL_AWB_MODE_AUTO
        WhiteBalance.DAYLIGHT -> CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT
        WhiteBalance.CLOUDY -> CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
        WhiteBalance.INCANDESCENT -> CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT
        WhiteBalance.FLUORESCENT -> CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT
    }
