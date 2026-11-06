package io.github.vanowarna.afterlens.core.model

/** Video codecs the encoder can produce (doc 02 F-03, F-07). */
enum class VideoCodec { H264, H265 }

/**
 * Immutable video settings for one streaming session.
 *
 * Bitrate is in bits per second. The keyframe interval is in seconds.
 */
data class VideoConfig(
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrateBps: Int,
    val keyframeIntervalSeconds: Int,
    val codec: VideoCodec = VideoCodec.H264
) {
    /** Returns every rule this configuration breaks; empty means valid. */
    fun validate(): List<ConfigError> = buildList {
        if (width !in MIN_DIMENSION..MAX_DIMENSION || height !in MIN_DIMENSION..MAX_DIMENSION) {
            add(ConfigError.ResolutionOutOfRange(width, height))
        }
        // Hardware encoders need even dimensions for YUV 4:2:0.
        if (width % 2 != 0 || height % 2 != 0) add(ConfigError.OddDimension(width, height))
        if (fps !in MIN_FPS..MAX_FPS) add(ConfigError.FpsOutOfRange(fps))
        if (bitrateBps !in
            MIN_BITRATE_BPS..MAX_BITRATE_BPS
        ) {
            add(ConfigError.BitrateOutOfRange(bitrateBps))
        }
        if (keyframeIntervalSeconds !in 1..MAX_KEYFRAME_SECONDS) {
            add(ConfigError.KeyframeIntervalOutOfRange(keyframeIntervalSeconds))
        }
    }

    companion object {
        const val MIN_DIMENSION = 160
        const val MAX_DIMENSION = 4096
        const val MIN_FPS = 1
        const val MAX_FPS = 60
        const val MIN_BITRATE_BPS = 100_000
        const val MAX_BITRATE_BPS = 50_000_000
        const val MAX_KEYFRAME_SECONDS = 10
    }
}

/** Network server settings (doc 02 D-05, D-06, D-08). */
data class ServerConfig(
    val rtspPort: Int = DEFAULT_RTSP_PORT,
    val path: String = DEFAULT_PATH,
    val maxClients: Int = DEFAULT_MAX_CLIENTS,
    /** Snapshot and MJPEG server (F-10, F-11, ADR-0005). */
    val httpPort: Int = DEFAULT_HTTP_PORT
) {
    fun validate(): List<ConfigError> = buildList {
        // Ports below 1024 need root on Android.
        if (rtspPort !in 1024..65535) add(ConfigError.PortOutOfRange(rtspPort))
        if (httpPort !in 1024..65535 || httpPort == rtspPort) {
            add(ConfigError.PortOutOfRange(httpPort))
        }
        if (!PATH_PATTERN.matches(path)) add(ConfigError.InvalidPath(path))
        if (maxClients !in 1..MAX_CLIENTS_LIMIT) add(ConfigError.MaxClientsOutOfRange(maxClients))
    }

    companion object {
        const val DEFAULT_RTSP_PORT = 8554
        const val DEFAULT_HTTP_PORT = 8080
        const val DEFAULT_PATH = "live"
        const val DEFAULT_MAX_CLIENTS = 4
        const val MAX_CLIENTS_LIMIT = 10
        private val PATH_PATTERN = Regex("[A-Za-z0-9_-]{1,32}")
    }
}

/** Everything needed to start a stream. */
data class StreamConfig(
    val video: VideoConfig = QualityPreset.STANDARD.video,
    val server: ServerConfig = ServerConfig(),
    val audioEnabled: Boolean = false,
    val camera: CameraFacing = CameraFacing.BACK,
    /**
     * Camera rotation (0/90/180/270), taken from the screen at START so restarts keep the same
     * shape (see [StreamRotation]). 0 = landscape.
     */
    val rotationDegrees: Int = 0,
    /** Electronic image stabilization, if the camera has it (steadier picture when handheld). */
    val stabilization: Boolean = false,
    /** Date-time and camera name burned into the video (F-13). Off by default. */
    val osd: OsdSettings = OsdSettings()
) {
    fun validate(): List<ConfigError> = video.validate() + server.validate() +
        if (rotationDegrees in
            VALID_ROTATIONS
        ) {
            emptyList()
        } else {
            listOf(ConfigError.InvalidRotation(rotationDegrees))
        }

    val isValid: Boolean get() = validate().isEmpty()

    private companion object {
        val VALID_ROTATIONS = setOf(0, 90, 180, 270)
    }
}

/** A broken configuration rule, with the offending value for messages and logs. */
sealed interface ConfigError {
    data class ResolutionOutOfRange(val width: Int, val height: Int) : ConfigError
    data class OddDimension(val width: Int, val height: Int) : ConfigError
    data class FpsOutOfRange(val fps: Int) : ConfigError
    data class BitrateOutOfRange(val bitrateBps: Int) : ConfigError
    data class KeyframeIntervalOutOfRange(val seconds: Int) : ConfigError
    data class PortOutOfRange(val port: Int) : ConfigError
    data class InvalidPath(val path: String) : ConfigError
    data class MaxClientsOutOfRange(val maxClients: Int) : ConfigError
    data class InvalidRotation(val degrees: Int) : ConfigError
}
