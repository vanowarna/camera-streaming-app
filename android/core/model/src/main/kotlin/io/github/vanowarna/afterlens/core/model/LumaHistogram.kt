package io.github.vanowarna.afterlens.core.model

/**
 * The brightness histogram of the Pro panel (F-14, P9): how many pixels fall in each of [BINS]
 * brightness bands, darkest first. Pure, so it is unit-tested; the app feeds it a small frame
 * about once a second while the panel is open.
 */
object LumaHistogram {
    const val BINS = 16

    /**
     * Counts the pixels of [argb] (Android `Bitmap.getPixels` format, 0xAARRGGBB) per band of
     * BT.601 luma (0–255). Alpha is ignored.
     */
    fun fromArgb(argb: IntArray, bins: Int = BINS): IntArray {
        require(bins in 1..LEVELS) { "bins must be 1..$LEVELS" }
        val counts = IntArray(bins)
        for (pixel in argb) {
            counts[luma(pixel) * bins / LEVELS]++
        }
        return counts
    }

    /** BT.601 luma in 0..255, with integer weights (77 + 150 + 29 = 256). */
    fun luma(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (R_WEIGHT * r + G_WEIGHT * g + B_WEIGHT * b) shr 8
    }

    /** Each bin as a fraction (0–1) of the fullest bin, for drawing bars. All 0 if empty. */
    fun normalized(counts: IntArray): FloatArray {
        val max = counts.maxOrNull() ?: 0
        if (max == 0) return FloatArray(counts.size)
        return FloatArray(counts.size) { counts[it].toFloat() / max }
    }

    private const val LEVELS = 256
    private const val R_WEIGHT = 77
    private const val G_WEIGHT = 150
    private const val B_WEIGHT = 29
}
