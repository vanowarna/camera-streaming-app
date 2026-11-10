package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.VideoConfig
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * The data-use estimate of the Video sheet (P9): "1080p · 30 fps · 6 Mb/s · about 2.7 GB an
 * hour". It is the configured bitrate times one hour, per viewer; real use is usually a little
 * lower (the encoder undershoots on still scenes), so the estimate errs high.
 */
object DataUse {
    private const val SECONDS_PER_HOUR = 3_600.0
    private const val BITS_PER_BYTE = 8.0
    private const val BYTES_PER_GB = 1_000_000_000.0
    private const val MB_PER_GB = 1_000
    private const val MB_STEP = 10
    private const val WHOLE_GB_FROM = 10.0

    /** Gigabytes (10⁹ bytes, as phone data plans count) an hour for [bitrateBps] bits/s. */
    fun estimatedGigabytesPerHour(bitrateBps: Long): Double =
        bitrateBps.coerceAtLeast(0) * SECONDS_PER_HOUR / BITS_PER_BYTE / BYTES_PER_GB

    /** Video plus, when [audio] is on, the AAC track ([AudioPolicy.BITRATE_BPS]). */
    fun estimatedGigabytesPerHour(video: VideoConfig, audio: Boolean): Double =
        estimatedGigabytesPerHour(
            video.bitrateBps.toLong() + if (audio) AudioPolicy.BITRATE_BPS.toLong() else 0L
        )

    /**
     * "2.7 GB", "14 GB" or "450 MB" (rounded to 10 MB) for [gigabytes]. The sheet wraps it in its
     * own localized sentence ("about %s an hour").
     */
    fun format(gigabytes: Double, locale: Locale = Locale.US): String {
        val gb = gigabytes.coerceAtLeast(0.0)
        return when {
            gb >= WHOLE_GB_FROM -> String.format(locale, "%d GB", gb.roundToLong())

            gb >= 1.0 -> {
                val rounded = (gb * 10).roundToInt() / 10.0
                // 9.96 GB rounds to "10.0 GB": show it as a whole number like larger values.
                if (rounded >= WHOLE_GB_FROM) {
                    String.format(locale, "%d GB", rounded.roundToLong())
                } else {
                    String.format(locale, "%.1f GB", rounded)
                }
            }

            gb == 0.0 -> String.format(locale, "%d MB", 0)

            else -> {
                val mb = ((gb * MB_PER_GB) / MB_STEP).roundToInt() * MB_STEP
                if (mb >= MB_PER_GB) {
                    String.format(locale, "%.1f GB", 1.0)
                } else {
                    String.format(locale, "%d MB", mb.coerceAtLeast(MB_STEP))
                }
            }
        }
    }
}
