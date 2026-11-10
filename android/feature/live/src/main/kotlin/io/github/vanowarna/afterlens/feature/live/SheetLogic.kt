package io.github.vanowarna.afterlens.feature.live

import io.github.vanowarna.afterlens.core.model.CameraControlCapabilities
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.VideoConfig
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import io.github.vanowarna.afterlens.core.model.formatDataSize
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// Pure helpers of the P9 sheets (Video, Viewers, Pro), kept free of Compose so they are
// unit-tested on the JVM.

/**
 * The preset segments of the Video sheet (P9 "Saver · Balanced · Sharp · Custom") and the
 * F-07 preset each one stands for. [CUSTOM] is selected whenever the wheels match no preset
 * (4K, an edited bitrate or keyframe, …).
 */
enum class VideoPresetChoice(val preset: QualityPreset?) {
    SAVER(QualityPreset.LOW),
    BALANCED(QualityPreset.STANDARD),
    SHARP(QualityPreset.HIGH),
    CUSTOM(null);

    companion object {
        /** The segments to show: the presets this camera supports, then Custom. */
        fun available(presets: List<QualityPreset>): List<VideoPresetChoice> =
            entries.filter { it.preset == null || it.preset in presets }

        /**
         * The segment that matches [video] exactly (size, frame rate, bitrate, keyframe and
         * codec, with the preset's bitrate adjusted for that codec), else [CUSTOM].
         */
        fun matching(video: VideoConfig, presets: List<QualityPreset>): VideoPresetChoice =
            available(presets).firstOrNull { choice ->
                choice.preset?.videoFor(video.codec) == video
            } ?: CUSTOM
    }
}

/** A bitrate as the Mb/s wheel shows it: "6.0", "0.5", "16.0". */
fun bitrateWheelLabel(bps: Int): String = String.format(Locale.US, "%.1f", bps / 1_000_000.0)

/** "18.4 Mb/s" for a rate in bits per second. */
fun formatRate(bitsPerSecond: Long): String =
    String.format(Locale.US, "%.1f Mb/s", bitsPerSecond.coerceAtLeast(0) / 1_000_000.0)

/**
 * How the Viewers sheet names a viewer's protocol. HTTP viewers are the MJPEG streams (the
 * snapshot URL answers and closes at once, so it never stays in the list).
 */
fun viewerProtocolLabel(protocol: String): String =
    if (protocol == ViewerInfo.HTTP) "MJPEG" else protocol

/** True for viewers drawn with the globe icon (browser / HTTP), false for RTSP players. */
fun isWebViewer(viewer: ViewerInfo): Boolean = viewer.protocol == ViewerInfo.HTTP

/** The mono line under a viewer's address: "RTSP/TCP · 1:12:40 · 3.1 GB". */
fun viewerMeta(viewer: ViewerInfo, nowMillis: Long): String = listOf(
    viewerProtocolLabel(viewer.protocol),
    formatUptime(nowMillis - viewer.connectedAtMillis),
    formatDataSize(viewer.bytesSent)
).joinToString(" · ")

/**
 * The total upload rate (bits per second) between two polls of the viewers list: the bytes sent
 * to viewers present in both polls, divided by the time between them. Null when there is no
 * earlier poll, no time passed, or no viewer is in both (the sheet then hides the total).
 *
 * @param previousBytes bytes sent per viewer id at [previousAtMillis]
 */
fun uploadRateBps(
    previousBytes: Map<String, Long>,
    previousAtMillis: Long,
    current: List<ViewerInfo>,
    nowMillis: Long
): Long? {
    val elapsed = nowMillis - previousAtMillis
    if (elapsed <= 0L) return null
    val common = current.filter { it.id in previousBytes }
    if (common.isEmpty()) return null
    val bytes = common.sumOf { (it.bytesSent - (previousBytes[it.id] ?: 0L)).coerceAtLeast(0L) }
    return bytes * BITS_PER_BYTE * MILLIS_PER_SECOND / elapsed
}

/** Where most of the picture's tones are, for the histogram's spoken description. */
enum class HistogramTone { DARK, MIDTONES, BRIGHT }

/**
 * The tone band holding the histogram's average bin: the darkest third is [HistogramTone.DARK],
 * the brightest third [HistogramTone.BRIGHT]. Null for an empty histogram.
 */
fun histogramTone(counts: IntArray): HistogramTone? {
    val total = counts.sumOf { it.toLong() }
    if (total <= 0L || counts.isEmpty()) return null
    val mean = counts.indices.sumOf { it.toLong() * counts[it] }.toDouble() / total
    val position = mean / (counts.size - 1).coerceAtLeast(1)
    return when {
        position < ONE_THIRD -> HistogramTone.DARK
        position > TWO_THIRDS -> HistogramTone.BRIGHT
        else -> HistogramTone.MIDTONES
    }
}

/** The Pro controls in strip order (ZOOM, EV, ISO, SHUT, FOCUS, WB; P9 Pro board). */
enum class ProControl { ZOOM, EV, ISO, SHUTTER, FOCUS, WHITE_BALANCE }

/** The Pro controls [capabilities] supports, in strip order; absent ones are hidden (F-08). */
fun availableProControls(capabilities: CameraControlCapabilities): List<ProControl> =
    ProControl.entries.filter { control ->
        when (control) {
            ProControl.ZOOM -> capabilities.hasZoom
            ProControl.EV -> capabilities.hasEv
            ProControl.ISO, ProControl.SHUTTER -> capabilities.hasManualExposure
            ProControl.FOCUS -> capabilities.hasManualFocus
            ProControl.WHITE_BALANCE -> capabilities.hasWhiteBalance
        }
    }

/** Exposure compensation without the unit: "+0.7", "0", "−1.3" (true minus sign). */
fun evValueText(steps: Int, step: Float): String {
    val ev = steps * step
    return when {
        steps == 0 || abs(ev) < EV_ZERO -> "0"
        ev > 0f -> String.format(Locale.US, "+%.1f", ev)
        else -> String.format(Locale.US, "−%.1f", -ev)
    }
}

/** Dial stops per labelled tick for an EV step: 3 for 1/3 EV, 2 for 1/2 EV, at least 1. */
fun evMajorEvery(step: Float): Int =
    if (step <= 0f) 1 else (1f / step).roundToInt().coerceAtLeast(1)

private const val BITS_PER_BYTE = 8L
private const val MILLIS_PER_SECOND = 1_000L
private const val ONE_THIRD = 1.0 / 3.0
private const val TWO_THIRDS = 2.0 / 3.0
private const val EV_ZERO = 0.05f
