package io.github.vanowarna.afterlens.core.model

/** Which camera streams (doc 02 F-02). */
enum class CameraFacing {
    BACK,
    FRONT;

    fun flipped(): CameraFacing = if (this == BACK) FRONT else BACK
}

data class Resolution(val width: Int, val height: Int)

/**
 * What one camera can deliver, read from the system without opening it (P3-T02).
 *
 * @param sizes the output sizes the camera offers for preview/encoder surfaces
 * @param maxFps the highest frame rate in its auto-exposure target ranges
 */
data class CameraCapabilities(
    val facing: CameraFacing,
    val sizes: List<Resolution>,
    val maxFps: Int
)

/**
 * Everything the phone can do, probed once per launch. [encoderSupports] answers whether the
 * video encoder accepts a resolution and frame rate.
 */
class DeviceCapabilities(
    val cameras: List<CameraCapabilities>,
    private val encoderSupports: (VideoConfig) -> Boolean
) {
    fun camera(facing: CameraFacing): CameraCapabilities? = cameras.firstOrNull {
        it.facing == facing
    }

    /** True if [facing]'s camera and the encoder can both handle [preset]. */
    fun supports(preset: QualityPreset, facing: CameraFacing): Boolean {
        val camera = camera(facing) ?: return false
        val video = preset.video
        val sizeOffered = camera.sizes.any { it.width == video.width && it.height == video.height }
        return sizeOffered && camera.maxFps >= video.fps && encoderSupports(video)
    }

    /** The presets to offer for [facing], lowest first (F-07: unsupported presets are hidden). */
    fun presetsFor(facing: CameraFacing): List<QualityPreset> =
        QualityPreset.entries.filter { supports(it, facing) }

    /**
     * The preset to use: [wanted] if it works on [facing], otherwise the best supported preset
     * below it, otherwise the lowest supported one. Null if nothing works.
     */
    fun bestPreset(wanted: QualityPreset, facing: CameraFacing): QualityPreset? {
        val available = presetsFor(facing)
        return available.lastOrNull { it <= wanted } ?: available.firstOrNull()
    }
}
