package io.github.vanowarna.afterlens.core.server

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaCodecList
import android.media.MediaFormat
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.CameraCapabilities
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.DeviceCapabilities
import io.github.vanowarna.afterlens.core.model.Resolution
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.model.VideoConfig

/**
 * Reads what the cameras and the video encoder can do, without opening a camera (P3-T02).
 * Needs no permission. Like RootEncoder, it uses the first camera of each facing.
 */
object CapabilityProbe {

    fun probe(context: Context): DeviceCapabilities {
        val manager = context.getSystemService(CameraManager::class.java)
        val cameras = CameraFacing.entries.mapNotNull { facing -> camera(manager, facing) }
        Logger.i(TAG, "Cameras: ${cameras.joinToString { "${it.facing} max ${it.maxFps} fps" }}")
        val codecs = VideoCodec.entries.filter { codec ->
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .any { it.isEncoder && mimeOf(codec) in it.supportedTypes }
        }.toSet()
        Logger.i(TAG, "Video encoders for: $codecs")
        return DeviceCapabilities(cameras, codecs, ::encoderSupports)
    }

    private fun mimeOf(codec: VideoCodec): String = when (codec) {
        VideoCodec.H264 -> MediaFormat.MIMETYPE_VIDEO_AVC
        VideoCodec.H265 -> MediaFormat.MIMETYPE_VIDEO_HEVC
    }

    private fun camera(manager: CameraManager?, facing: CameraFacing): CameraCapabilities? = try {
        val lensFacing = when (facing) {
            CameraFacing.BACK -> CameraCharacteristics.LENS_FACING_BACK
            CameraFacing.FRONT -> CameraCharacteristics.LENS_FACING_FRONT
        }
        manager?.cameraIdList
            ?.map { manager.getCameraCharacteristics(it) }
            ?.firstOrNull { it.get(CameraCharacteristics.LENS_FACING) == lensFacing }
            ?.let { characteristics ->
                val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val sizes = map?.getOutputSizes(SurfaceTexture::class.java).orEmpty()
                    .map { Resolution(it.width, it.height) }
                val maxFps = characteristics
                    .get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                    ?.maxOfOrNull { it.upper } ?: DEFAULT_MAX_FPS
                CameraCapabilities(facing, sizes, maxFps, CameraControlProbe.read(characteristics))
            }
    } catch (e: CameraAccessException) {
        Logger.w(TAG, "Can't read $facing camera", e)
        null
    } catch (e: IllegalArgumentException) {
        Logger.w(TAG, "Can't read $facing camera", e)
        null
    }

    /** True if some hardware or software encoder accepts this size and frame rate. */
    private fun encoderSupports(video: VideoConfig): Boolean {
        val mime = mimeOf(video.codec)
        return MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { it.isEncoder && mime in it.supportedTypes }
            .any { info ->
                val caps = info.getCapabilitiesForType(mime).videoCapabilities ?: return@any false
                // Portrait streams swap width and height. Accept either orientation: landscape is
                // the common CCTV case, and a rejected portrait stream fails with a clear error.
                caps.areSizeAndRateSupported(video.width, video.height, video.fps.toDouble()) ||
                    caps.areSizeAndRateSupported(video.height, video.width, video.fps.toDouble())
            }
    }

    private const val TAG = "CapabilityProbe"
    private const val DEFAULT_MAX_FPS = 30
}
