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

    /** H.265 needs about this share of the H.264 bitrate for the same picture quality. */
    const val H265_BITRATE_PERCENT = 60

    /**
     * A bitrate that suits [width]×[height] at [fps]: about 0.07 bits per pixel for H.264, and
     * [H265_BITRATE_PERCENT] % of that for H.265; rounded up to a wheel choice.
     */
    fun suggestedBitrate(
        width: Int,
        height: Int,
        fps: Int,
        codec: VideoCodec = VideoCodec.H264
    ): Int = roundUp(forCodec(width.toLong() * height * fps * 7 / 100, codec))

    /**
     * [video] moved to [codec]: the same size and frame rate if the encoder allows them, else the
     * largest offered [sizes] not bigger than it and the nearest lower frame rate, with a
     * suggested bitrate. [fpsFor] lists the frame rates [codec]'s encoder accepts at a size.
     */
    fun withCodec(
        video: VideoConfig,
        codec: VideoCodec,
        sizes: List<Resolution>,
        fpsFor: (Resolution) -> List<Int>
    ): VideoConfig {
        val current = Resolution(video.width, video.height)
        val pixels = video.width * video.height
        val size = when {
            sizes.isEmpty() || current in sizes -> current
            else -> sizes.firstOrNull { it.width * it.height <= pixels } ?: sizes.last()
        }
        val rates = fpsFor(size)
        val fps = rates.lastOrNull { it <= video.fps } ?: rates.firstOrNull() ?: video.fps
        return video.copy(
            width = size.width,
            height = size.height,
            fps = fps,
            bitrateBps = suggestedBitrate(size.width, size.height, fps, codec),
            codec = codec
        )
    }

    /** [h264Bps] scaled for [codec] and rounded up to a wheel choice (for presets). */
    fun bitrateFor(h264Bps: Int, codec: VideoCodec): Int =
        if (codec == VideoCodec.H264) h264Bps else roundUp(forCodec(h264Bps.toLong(), codec))

    private fun forCodec(h264Bps: Long, codec: VideoCodec): Long = when (codec) {
        VideoCodec.H264 -> h264Bps
        VideoCodec.H265 -> h264Bps * H265_BITRATE_PERCENT / 100
    }

    private fun roundUp(target: Long): Int =
        bitratesBps.firstOrNull { it >= target } ?: bitratesBps.last()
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
 * video encoder for the config's codec accepts its resolution and frame rate.
 *
 * @param encoderCodecs the codecs with at least one encoder on this phone (H.265 is optional,
 *   doc 02 F-03; options without an encoder are hidden, F-07)
 */
class DeviceCapabilities(
    val cameras: List<CameraCapabilities>,
    val encoderCodecs: Set<VideoCodec> = setOf(VideoCodec.H264),
    private val encoderSupports: (VideoConfig) -> Boolean
) {
    /** True if the phone has an H.265 (HEVC) encoder at all. */
    val h265Available: Boolean get() = VideoCodec.H265 in encoderCodecs

    fun camera(facing: CameraFacing): CameraCapabilities? = cameras.firstOrNull {
        it.facing == facing
    }

    /** The Pro controls of [facing]'s camera; none if there is no such camera. */
    fun controls(facing: CameraFacing): CameraControlCapabilities =
        camera(facing)?.controls ?: CameraControlCapabilities.NONE

    /**
     * The codecs to offer for [facing]: those with an encoder that takes at least one of the
     * camera's sizes. H.264 comes first.
     */
    fun codecsFor(facing: CameraFacing): List<VideoCodec> = VideoCodec.entries.filter {
        it in encoderCodecs && resolutionsFor(facing, it).isNotEmpty()
    }

    /** True if an encoder accepts [video] (size, frame rate and codec), whatever the camera. */
    fun encoderAccepts(video: VideoConfig): Boolean =
        video.codec in encoderCodecs && encoderSupports(video)

    /** True if [facing]'s camera and the [codec] encoder can both handle [preset]. */
    fun supports(
        preset: QualityPreset,
        facing: CameraFacing,
        codec: VideoCodec = VideoCodec.H264
    ): Boolean = supports(preset.videoFor(codec), facing)

    /** True if [facing]'s camera and the encoder can both handle [video]. */
    fun supports(video: VideoConfig, facing: CameraFacing): Boolean {
        val camera = camera(facing) ?: return false
        val sizeOffered = camera.sizes.any { it.width == video.width && it.height == video.height }
        return sizeOffered && camera.maxFps >= video.fps && encoderAccepts(video)
    }

    /**
     * Frame sizes for the resolution wheel: 16:9 and 4:3 sizes the camera offers, at least
     * [VideoChoices.MIN_WIDTH] wide, that the [codec] encoder accepts at 15 fps; largest first.
     */
    fun resolutionsFor(
        facing: CameraFacing,
        codec: VideoCodec = VideoCodec.H264
    ): List<Resolution> {
        val camera = camera(facing) ?: return emptyList()
        return camera.sizes
            .filter {
                it.width >= VideoChoices.MIN_WIDTH && it.width % 2 == 0 && it.height % 2 == 0
            }
            .filter { it.width * 9 == it.height * 16 || it.width * 3 == it.height * 4 }
            .filter { encoderAccepts(probeConfig(it, fps = 15, codec)) }
            .distinct()
            .sortedByDescending { it.width * it.height }
    }

    /** Frame rates for the fps wheel at [resolution] with the [codec] encoder. */
    fun fpsFor(
        facing: CameraFacing,
        resolution: Resolution,
        codec: VideoCodec = VideoCodec.H264
    ): List<Int> {
        val camera = camera(facing) ?: return emptyList()
        return VideoChoices.fps.filter {
            it <= camera.maxFps && encoderAccepts(probeConfig(resolution, it, codec))
        }
    }

    private fun probeConfig(size: Resolution, fps: Int, codec: VideoCodec) = VideoConfig(
        width = size.width,
        height = size.height,
        fps = fps,
        bitrateBps = VideoChoices.suggestedBitrate(size.width, size.height, fps, codec),
        keyframeIntervalSeconds = 2,
        codec = codec
    )

    /**
     * The presets to offer for [facing] with [codec], lowest first (F-07: unsupported presets
     * are hidden).
     */
    fun presetsFor(facing: CameraFacing, codec: VideoCodec = VideoCodec.H264): List<QualityPreset> =
        QualityPreset.entries.filter { supports(it, facing, codec) }

    /**
     * The preset to use: [wanted] if it works on [facing] with [codec], otherwise the best
     * supported preset below it, otherwise the lowest supported one. Null if nothing works.
     */
    fun bestPreset(
        wanted: QualityPreset,
        facing: CameraFacing,
        codec: VideoCodec = VideoCodec.H264
    ): QualityPreset? {
        val available = presetsFor(facing, codec)
        return available.lastOrNull { it <= wanted } ?: available.firstOrNull()
    }
}
