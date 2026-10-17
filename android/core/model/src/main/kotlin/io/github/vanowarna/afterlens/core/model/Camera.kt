package io.github.vanowarna.afterlens.core.model

/** Which camera streams (doc 02 F-02). */
enum class CameraFacing {
    BACK,
    FRONT;

    fun flipped(): CameraFacing = if (this == BACK) FRONT else BACK
}

/**
 * The stream follows the phone's orientation at START and keeps it while streaming (owner
 * feedback, P6; a fixed orientation setting squeezed the picture because the camera pipeline
 * needs the screen and the stream to agree).
 */
object StreamRotation {
    /**
     * Camera rotation in degrees for the screen rotation (`Surface.ROTATION_0..270` = 0..3):
     * upright portrait 90, landscape left 0, upside-down 270, landscape right 180.
     */
    fun forDisplayRotation(surfaceRotation: Int): Int = when (surfaceRotation) {
        0 -> 90
        1 -> 0
        2 -> 270
        3 -> 180
        else -> 0
    }

    /** True if the stream is taller than wide. */
    fun isPortrait(rotationDegrees: Int): Boolean = rotationDegrees == 90 || rotationDegrees == 270
}

data class Resolution(val width: Int, val height: Int) {
    /** "1080p", "720p", "4K", or "1440×1080" for non-16:9 sizes. */
    val label: String
        get() = when {
            width == 3840 && height == 2160 -> "4K"
            width * 9 == height * 16 -> "${height}p"
            else -> "$width×$height"
        }
}

/** The values offered by the video settings wheels (owner feedback, P6). */
object VideoChoices {
    val fps = listOf(5, 10, 15, 20, 24, 25, 30, 50, 60)
    val bitratesBps = listOf(
        500_000, 1_000_000, 1_500_000, 2_000_000, 3_000_000, 4_000_000, 6_000_000,
        8_000_000, 10_000_000, 12_000_000, 16_000_000, 20_000_000
    )
    val keyframeSeconds = listOf(1, 2, 4)

    /** Smallest frame size offered; smaller sizes are rarely useful for a camera stream. */
    const val MIN_WIDTH = 640

    /** A bitrate that suits [width]×[height] at [fps]: about 0.07 bits per pixel. */
    fun suggestedBitrate(width: Int, height: Int, fps: Int): Int {
        val target = width.toLong() * height * fps * 7 / 100
        return bitratesBps.firstOrNull { it >= target } ?: bitratesBps.last()
    }
}

/**
 * What one camera can deliver, read from the system without opening it (P3-T02).
 *
 * @param sizes the output sizes the camera offers for preview/encoder surfaces
 * @param maxFps the highest frame rate in its auto-exposure target ranges
 */
data class CameraCapabilities(
    val facing: CameraFacing,
    val sizes: List<Resolution>,
    val maxFps: Int,
    /** The Pro controls this camera supports (P7, F-08). */
    val controls: CameraControlCapabilities = CameraControlCapabilities.NONE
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

    /** The Pro controls of [facing]'s camera; none if there is no such camera. */
    fun controls(facing: CameraFacing): CameraControlCapabilities =
        camera(facing)?.controls ?: CameraControlCapabilities.NONE

    /** True if [facing]'s camera and the encoder can both handle [preset]. */
    fun supports(preset: QualityPreset, facing: CameraFacing): Boolean =
        supports(preset.video, facing)

    /** True if [facing]'s camera and the encoder can both handle [video]. */
    fun supports(video: VideoConfig, facing: CameraFacing): Boolean {
        val camera = camera(facing) ?: return false
        val sizeOffered = camera.sizes.any { it.width == video.width && it.height == video.height }
        return sizeOffered && camera.maxFps >= video.fps && encoderSupports(video)
    }

    /**
     * Frame sizes for the resolution wheel: 16:9 and 4:3 sizes the camera offers, at least
     * [VideoChoices.MIN_WIDTH] wide, that the encoder accepts at 15 fps; largest first.
     */
    fun resolutionsFor(facing: CameraFacing): List<Resolution> {
        val camera = camera(facing) ?: return emptyList()
        return camera.sizes
            .filter {
                it.width >= VideoChoices.MIN_WIDTH && it.width % 2 == 0 && it.height % 2 == 0
            }
            .filter { it.width * 9 == it.height * 16 || it.width * 3 == it.height * 4 }
            .filter { encoderSupports(probeConfig(it, fps = 15)) }
            .distinct()
            .sortedByDescending { it.width * it.height }
    }

    /** Frame rates for the fps wheel at [resolution]. */
    fun fpsFor(facing: CameraFacing, resolution: Resolution): List<Int> {
        val camera = camera(facing) ?: return emptyList()
        return VideoChoices.fps.filter {
            it <= camera.maxFps && encoderSupports(probeConfig(resolution, it))
        }
    }

    private fun probeConfig(size: Resolution, fps: Int) = VideoConfig(
        width = size.width,
        height = size.height,
        fps = fps,
        bitrateBps = VideoChoices.suggestedBitrate(size.width, size.height, fps),
        keyframeIntervalSeconds = 2
    )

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
