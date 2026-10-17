package io.github.vanowarna.afterlens.core.server

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import com.pedro.encoder.input.sources.video.Camera2Source
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.CameraControlCapabilities
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.FocusMode
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Applies the Pro camera values (F-08, doc 05 §2) to the running RootEncoder [Camera2Source] as
 * one repeating request (`setCustomRequest`), plus `setZoom` (which also handles the crop-region
 * zoom of older phones).
 *
 * Every change to the camera's capture request runs on one "camera-tuning" thread ([execute]),
 * so the engine's stabilization step and the Pro values never edit the request at the same time.
 * The camera opens asynchronously, so values wait (up to [OPEN_TIMEOUT_MS]) until it accepts them.
 *
 * @param currentCamera the camera of the running stream, or null when none is running
 */
internal class CameraTuner(context: Context, private val currentCamera: () -> Camera2Source?) :
    Executor {

    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private val thread = Executors.newSingleThreadExecutor { task ->
        Thread(task, "camera-tuning").apply { isDaemon = true }
    }

    @Volatile
    private var wanted: CameraControlSettings? = null
    private val queued = AtomicBoolean(false)

    /** Read on the tuning thread only. */
    private val cameras = HashMap<String, CameraInfo>()

    override fun execute(command: Runnable) = thread.execute(command)

    /** Applies [settings] as soon as the camera accepts them; newer values replace older ones. */
    fun apply(settings: CameraControlSettings) {
        wanted = settings
        if (queued.compareAndSet(false, true)) execute(::applyWanted)
    }

    private fun applyWanted() {
        queued.set(false)
        val camera = currentCamera() ?: return
        var waited = false
        val tries = (OPEN_TIMEOUT_MS / RETRY_MS).toInt()
        repeat(tries) {
            if (currentCamera() !== camera) return
            val settings = wanted ?: return
            if (camera.isRunning() && applyTo(camera, settings)) {
                if (waited) confirm(camera)
                return
            }
            waited = true
            Thread.sleep(RETRY_MS)
        }
        Logger.w(TAG, "Camera controls not applied: the camera did not get ready")
    }

    /**
     * A capture session that just opened may still send its first (automatic) request after
     * ours; apply once more a moment later so the user's values stick.
     */
    private fun confirm(camera: Camera2Source) {
        Thread.sleep(CONFIRM_DELAY_MS)
        val settings = wanted ?: return
        if (currentCamera() === camera && camera.isRunning()) applyTo(camera, settings)
    }

    private fun applyTo(camera: Camera2Source, settings: CameraControlSettings): Boolean {
        val info = info(camera.getCurrentCameraId()) ?: return false
        val fps = camera.fps.takeIf { it > 0 } ?: DEFAULT_FPS
        val s = settings.clampTo(info.controls, fps)
        val caps = info.controls
        val applied = try {
            camera.setCustomRequest { request ->
                request.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, s.evSteps)
                if (s.manualExposure) {
                    request.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
                    request.set(CaptureRequest.SENSOR_SENSITIVITY, s.iso)
                    request.set(CaptureRequest.SENSOR_EXPOSURE_TIME, s.exposureTimeNs)
                    // doc 05 §3: without an explicit frame duration some phones drop the fps.
                    request.set(
                        CaptureRequest.SENSOR_FRAME_DURATION,
                        CameraControlSettings.frameDurationNs(fps)
                    )
                } else {
                    request.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
                }
                if (caps.aeLock) request.set(CaptureRequest.CONTROL_AE_LOCK, s.aeLock)

                if (s.focusMode == FocusMode.MANUAL) {
                    request.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
                    request.set(CaptureRequest.LENS_FOCUS_DISTANCE, s.focusDistance)
                } else if (info.continuousVideoAf) {
                    request.set(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                    )
                }

                request.set(CaptureRequest.CONTROL_AWB_MODE, s.whiteBalance.awbMode)
                if (caps.awbLock) request.set(CaptureRequest.CONTROL_AWB_LOCK, s.awbLock)

                if (caps.torch) {
                    val flash = if (s.torch) {
                        CameraMetadata.FLASH_MODE_TORCH
                    } else {
                        CameraMetadata.FLASH_MODE_OFF
                    }
                    request.set(CaptureRequest.FLASH_MODE, flash)
                }
            }
        } catch (e: IllegalArgumentException) {
            Logger.w(TAG, "Camera rejected the controls", e)
            false
        } catch (e: IllegalStateException) {
            Logger.w(TAG, "Camera closed while applying the controls", e)
            false
        }
        if (!applied) return false
        if (caps.hasZoom && camera.getZoom() != s.zoomRatio) camera.setZoom(s.zoomRatio)
        Logger.d(TAG, "Applied $s")
        return true
    }

    private fun info(cameraId: String): CameraInfo? = cameras[cameraId] ?: try {
        val chars = cameraManager?.getCameraCharacteristics(cameraId) ?: return null
        val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: IntArray(0)
        CameraInfo(
            controls = CameraControlProbe.read(chars),
            continuousVideoAf = CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO in afModes
        ).also { cameras[cameraId] = it }
    } catch (e: CameraAccessException) {
        Logger.w(TAG, "Can't read camera $cameraId", e)
        null
    } catch (e: IllegalArgumentException) {
        Logger.w(TAG, "Can't read camera $cameraId", e)
        null
    }

    private class CameraInfo(
        val controls: CameraControlCapabilities,
        val continuousVideoAf: Boolean
    )

    private companion object {
        const val TAG = "CameraTuner"
        const val OPEN_TIMEOUT_MS = 15_000L
        const val RETRY_MS = 250L
        const val CONFIRM_DELAY_MS = 500L
        const val DEFAULT_FPS = 30
    }
}
