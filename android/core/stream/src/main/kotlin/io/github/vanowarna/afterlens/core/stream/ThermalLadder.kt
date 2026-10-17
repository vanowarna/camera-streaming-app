package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.VideoConfig

/** Android's thermal status levels (PowerManager.THERMAL_STATUS_*), in order. */
enum class ThermalLevel { NONE, LIGHT, MODERATE, SEVERE, CRITICAL, EMERGENCY, SHUTDOWN }

/** What to do about the phone's temperature (doc 06, P6-T02). */
enum class ThermalAction {
    NOTHING,

    /** Tell the user the phone is getting hot (T1). */
    WARN,

    /** Lower frame rate and bitrate to cool down (T2). */
    REDUCE,

    /** Stop before the system throttles or shuts down (T4). */
    STOP
}

object ThermalLadder {
    fun actionFor(level: ThermalLevel): ThermalAction = when (level) {
        ThermalLevel.NONE, ThermalLevel.LIGHT -> ThermalAction.NOTHING
        ThermalLevel.MODERATE -> ThermalAction.WARN
        ThermalLevel.SEVERE -> ThermalAction.REDUCE
        ThermalLevel.CRITICAL, ThermalLevel.EMERGENCY, ThermalLevel.SHUTDOWN -> ThermalAction.STOP
    }

    /**
     * A cooler version of [video]: at most 15 fps and half the bitrate (not below 0.5 Mb/s). The
     * resolution stays, because the camera might not offer a smaller size in the same shape.
     * Returns [video] unchanged if it is already that light.
     */
    fun reduce(video: VideoConfig): VideoConfig = video.copy(
        fps = minOf(video.fps, REDUCED_FPS),
        bitrateBps = maxOf(video.bitrateBps / 2, MIN_BITRATE_BPS).coerceAtMost(video.bitrateBps)
    )

    private const val REDUCED_FPS = 15
    private const val MIN_BITRATE_BPS = 500_000
}
