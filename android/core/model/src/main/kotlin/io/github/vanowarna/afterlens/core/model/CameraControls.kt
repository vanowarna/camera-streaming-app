package io.github.vanowarna.afterlens.core.model

import java.util.Locale
import kotlin.math.roundToInt

/** Focus: continuous auto focus, or a fixed distance set by the user (doc 05 §2). */
enum class FocusMode { AUTO, MANUAL }

/** White balance presets (doc 05 §2; Kelvin needs manual post-processing and comes later). */
enum class WhiteBalance { AUTO, DAYLIGHT, CLOUDY, INCANDESCENT, FLUORESCENT }

/**
 * The Pro controls one camera supports, read once from Camera2 without opening the camera
 * (doc 05 §1, P7). Every control the UI shows is gated by one of the `has…` properties (F-08:
 * absent capabilities are hidden).
 *
 * @param evRange exposure compensation range in steps (`CONTROL_AE_COMPENSATION_RANGE`)
 * @param evStep EV per step (`CONTROL_AE_COMPENSATION_STEP`, usually 1/3 or 1/2)
 * @param isoRange manual ISO range; null without the `MANUAL_SENSOR` capability
 * @param exposureTimeRangeNs manual shutter range in nanoseconds; null without `MANUAL_SENSOR`
 * @param minFocusDistance closest focus in diopters (1/m); 0 means fixed focus or no manual focus
 * @param whiteBalanceModes the presets the camera offers (always contains [WhiteBalance.AUTO])
 * @param zoomRange zoom ratios; 1..1 means no zoom
 * @param torch true if the camera has a flash unit that can stay on
 * @param aeLock true if auto exposure can be locked
 * @param awbLock true if auto white balance can be locked
 */
data class CameraControlCapabilities(
    val evRange: IntRange = 0..0,
    val evStep: Float = 0f,
    val isoRange: IntRange? = null,
    val exposureTimeRangeNs: LongRange? = null,
    val minFocusDistance: Float = 0f,
    val whiteBalanceModes: Set<WhiteBalance> = setOf(WhiteBalance.AUTO),
    val zoomRange: ClosedFloatingPointRange<Float> = 1f..1f,
    val torch: Boolean = false,
    val aeLock: Boolean = false,
    val awbLock: Boolean = false
) {
    val hasEv: Boolean get() = evRange.first < evRange.last && evStep > 0f
    val hasManualExposure: Boolean
        get() = isoRange != null && exposureTimeRangeNs != null &&
            !isoRange.isEmpty() && !exposureTimeRangeNs.isEmpty()
    val hasManualFocus: Boolean get() = minFocusDistance > 0f
    val hasWhiteBalance: Boolean get() = whiteBalanceModes.size > 1
    val hasZoom: Boolean get() = zoomRange.endInclusive > zoomRange.start

    /** True if the Pro panel has at least one control to show. */
    val hasAny: Boolean
        get() = hasEv || aeLock || hasManualExposure || hasManualFocus || hasWhiteBalance ||
            awbLock || hasZoom || torch

    companion object {
        /** A camera with no Pro controls (unknown camera, LEGACY limits, tests). */
        val NONE = CameraControlCapabilities()
    }
}

/**
 * The user's Pro camera values (F-08). Kept by the app across launches and re-applied by the
 * stream controller after every restart. The defaults are "everything automatic" ([RESET]).
 *
 * @param evSteps exposure compensation in camera steps (see [CameraControlCapabilities.evStep])
 * @param iso and [exposureTimeNs] are used only while [manualExposure] is on
 * @param focusDistance diopters (1/m), used only in [FocusMode.MANUAL]; 0 is infinity
 * @param zoomRatio 1.0 is no zoom
 */
data class CameraControlSettings(
    val evSteps: Int = 0,
    val aeLock: Boolean = false,
    val manualExposure: Boolean = false,
    val iso: Int = DEFAULT_ISO,
    val exposureTimeNs: Long = DEFAULT_EXPOSURE_NS,
    val focusMode: FocusMode = FocusMode.AUTO,
    val focusDistance: Float = 0f,
    val whiteBalance: WhiteBalance = WhiteBalance.AUTO,
    val awbLock: Boolean = false,
    val zoomRatio: Float = 1f,
    val torch: Boolean = false
) {
    /** True when nothing differs from automatic. */
    val isAuto: Boolean get() = this == RESET

    /**
     * These values made valid for a camera with [capabilities] streaming at [fps] (doc 05 §3):
     * unsupported controls fall back to automatic, values are clamped to the camera's ranges,
     * and the shutter is never longer than one frame (1/fps).
     */
    fun clampTo(capabilities: CameraControlCapabilities, fps: Int): CameraControlSettings {
        val manual = manualExposure && capabilities.hasManualExposure
        val focusManual = focusMode == FocusMode.MANUAL && capabilities.hasManualFocus
        return copy(
            evSteps = if (capabilities.hasEv) evSteps.coerceIn(capabilities.evRange) else 0,
            aeLock = aeLock && capabilities.aeLock,
            manualExposure = manual,
            iso = capabilities.isoRange?.let { iso.coerceIn(it) } ?: iso,
            exposureTimeNs = clampShutter(exposureTimeNs, capabilities, fps),
            focusMode = if (focusManual) FocusMode.MANUAL else FocusMode.AUTO,
            focusDistance = focusDistance.coerceIn(0f, capabilities.minFocusDistance),
            whiteBalance = whiteBalance.takeIf { it in capabilities.whiteBalanceModes }
                ?: WhiteBalance.AUTO,
            awbLock = awbLock && capabilities.awbLock,
            zoomRatio = zoomRatio.coerceIn(capabilities.zoomRange),
            torch = torch && capabilities.torch
        )
    }

    companion object {
        const val DEFAULT_ISO = 400
        const val DEFAULT_EXPOSURE_NS = 1_000_000_000L / 60

        /** Everything automatic: "Reset to auto" (F-08). */
        val RESET = CameraControlSettings()

        /** The length of one frame at [fps] in nanoseconds (`SENSOR_FRAME_DURATION`). */
        fun frameDurationNs(fps: Int): Long = NANOS_PER_SECOND / fps.coerceAtLeast(1)

        /** The longest shutter allowed at [fps] on this camera (doc 05 §3). */
        fun longestShutterNs(capabilities: CameraControlCapabilities, fps: Int): Long {
            val frame = frameDurationNs(fps)
            val range = capabilities.exposureTimeRangeNs ?: return frame
            return minOf(range.last, frame).coerceAtLeast(range.first)
        }

        private fun clampShutter(
            value: Long,
            capabilities: CameraControlCapabilities,
            fps: Int
        ): Long {
            val longest = longestShutterNs(capabilities, fps)
            val shortest = capabilities.exposureTimeRangeNs?.first ?: 1L
            return value.coerceIn(minOf(shortest, longest), longest)
        }
    }
}

/** The values the Pro sliders snap to (doc 05 §2: ISO and shutter in 1/3 stops). */
object ProChoices {
    private val isoStops = listOf(
        25, 32, 40, 50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800, 1000, 1250,
        1600, 2000, 2500, 3200, 4000, 5000, 6400, 8000, 10000, 12800, 16000, 20000, 25600
    )

    /** Shutter speeds as 1/x seconds, fastest first. */
    private val shutterDenominators = listOf(
        8000, 6400, 5000, 4000, 3200, 2500, 2000, 1600, 1250, 1000, 800, 640, 500, 400, 320, 250,
        200, 160, 125, 100, 80, 60, 50, 40, 30, 25, 20, 15, 13, 10, 8, 6, 5, 4, 3, 2, 1
    )

    /** ISO values within the camera's range; the range ends if no stop fits. */
    fun isoValues(capabilities: CameraControlCapabilities): List<Int> {
        val range = capabilities.isoRange ?: return emptyList()
        return isoStops.filter {
            it in range
        }.ifEmpty { listOf(range.first, range.last).distinct() }
    }

    /** Shutter times (ns) the camera allows at [fps], fastest first; never longer than 1/fps. */
    fun shutterValuesNs(capabilities: CameraControlCapabilities, fps: Int): List<Long> {
        val range = capabilities.exposureTimeRangeNs ?: return emptyList()
        val longest = CameraControlSettings.longestShutterNs(capabilities, fps)
        return shutterDenominators.map { NANOS_PER_SECOND / it }
            .filter { it >= range.first && it <= longest }
            .ifEmpty { listOf(longest) }
    }

    /** The shutter that follows the 180° rule at [fps]: 1 / (2 × fps) (doc 05 §3). */
    fun shutter180Ns(fps: Int): Long = NANOS_PER_SECOND / (2L * fps.coerceAtLeast(1))

    /** The value in [values] closest to [target]. */
    fun nearest(values: List<Long>, target: Long): Long? =
        values.minByOrNull { kotlin.math.abs(it - target) }

    /** "1/250", "1/30", "1/2" or "1 s" for an exposure time in nanoseconds. */
    fun shutterLabel(ns: Long): String {
        if (ns >= NANOS_PER_SECOND) {
            return String.format(Locale.US, "%.1f s", ns / NANOS_PER_SECOND.toDouble())
                .replace(".0 s", " s")
        }
        val denominator = (NANOS_PER_SECOND / ns.coerceAtLeast(1).toDouble()).roundToInt()
        return "1/$denominator"
    }

    /** "+0.7 EV", "0 EV", "−1.3 EV" for [steps] of [step] EV. */
    fun evLabel(steps: Int, step: Float): String {
        val ev = steps * step
        return when {
            steps == 0 -> "0 EV"
            ev > 0 -> String.format(Locale.US, "+%.1f EV", ev)
            else -> String.format(Locale.US, "−%.1f EV", -ev)
        }
    }

    /** "∞" for 0 diopters, otherwise the distance in metres ("0.25 m", "1.5 m"). */
    fun focusLabel(diopters: Float): String = if (diopters <= 0f) {
        "∞"
    } else {
        String.format(Locale.US, "%.2f m", 1f / diopters).replace(Regex("0+ m$"), " m")
            .replace(". m", " m")
    }

    /** "1.0×", "2.5×". */
    fun zoomLabel(ratio: Float): String = String.format(Locale.US, "%.1f×", ratio)
}

private const val NANOS_PER_SECOND = 1_000_000_000L
