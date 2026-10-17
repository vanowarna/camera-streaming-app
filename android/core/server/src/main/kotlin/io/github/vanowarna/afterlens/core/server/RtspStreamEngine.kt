package io.github.vanowarna.afterlens.core.server

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import com.pedro.common.ConnectChecker
import com.pedro.common.VideoCodec as PedroVideoCodec
import com.pedro.encoder.input.sources.audio.NoAudioSource
import com.pedro.encoder.input.sources.video.Camera2Source
import com.pedro.encoder.input.sources.video.VideoSource
import com.pedro.encoder.input.video.CameraCallbacks
import com.pedro.encoder.input.video.CameraHelper
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.model.StreamOrientation
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.security.AuthThrottle
import io.github.vanowarna.afterlens.core.security.Credentials
import io.github.vanowarna.afterlens.core.security.DigestAuthenticator
import io.github.vanowarna.afterlens.core.server.rtsp.ClientListener
import io.github.vanowarna.afterlens.core.server.rtsp.ServerClient
import io.github.vanowarna.afterlens.core.server.rtsp.ServerSecurity
import io.github.vanowarna.afterlens.core.stream.Endpoints
import io.github.vanowarna.afterlens.core.stream.EngineEvent
import io.github.vanowarna.afterlens.core.stream.StartResult
import io.github.vanowarna.afterlens.core.stream.StreamEngine
import io.github.vanowarna.afterlens.core.stream.StreamError
import io.github.vanowarna.afterlens.core.stream.StreamErrorCode
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import java.io.IOException
import java.net.NetworkInterface
import java.net.ServerSocket

/**
 * [StreamEngine] backed by RootEncoder + RTSP-Server (ADR-0002).
 *
 * Video comes from the camera (Camera2) or the synthetic test pattern. RootEncoder's GL pipeline
 * draws each frame to the encoder and, when attached, to an on-screen preview surface.
 * Audio stays off (D-07): an AAC encoder is prepared because RootEncoder always starts it, but the
 * server is video-only and no microphone is opened.
 *
 * Viewers must log in with [credentials] (Digest, doc 07 §3); null means no password, which the
 * app allows only for the debug test pattern.
 *
 * Threading: [start], [stop] and [switchCamera] run on the stream controller's worker. The preview
 * calls come from the main thread; [lock] guards the hand-over between the two.
 */
class RtspStreamEngine(
    context: Context,
    private val credentials: (VideoSourceKind) -> Credentials?
) : StreamEngine {

    private val appContext = context.applicationContext
    private val lock = Any()
    private var stream: AfterlensRtspStream? = null
    private var camera: Camera2Source? = null
    private var preview: PreviewTarget? = null

    @Volatile
    private var events: ((EngineEvent) -> Unit)? = null

    override fun start(
        config: StreamConfig,
        source: VideoSourceKind,
        onEvent: (EngineEvent) -> Unit
    ): StartResult {
        if (stream != null) stop()
        events = onEvent
        val port = config.server.rtspPort
        if (!isPortFree(port)) {
            return failed(StreamErrorCode.NET_PORT_IN_USE, "Port $port is in use")
        }

        val endpoints = currentEndpoints(config)
        if (endpoints.isEmpty()) {
            return failed(StreamErrorCode.NET_NO_INTERFACE, "No Wi-Fi, hotspot or USB network")
        }

        val videoSource: VideoSource
        val rotation: Int
        when (source) {
            VideoSourceKind.SYNTHETIC -> {
                videoSource = SyntheticVideoSource()
                rotation = 0
            }

            VideoSourceKind.CAMERA -> {
                val cameraSource = Camera2Source(appContext)
                if (config.camera.toPedro() != cameraSource.getCameraFacing()) {
                    // Not running yet, so this only selects the camera to open.
                    cameraSource.switchCamera()
                }
                cameraSource.setCameraCallback(CameraEvents(onEvent))
                videoSource = cameraSource
                rotation = cameraRotation(config.orientation)
            }
        }

        val login = credentials(source)
        if (login == null) Logger.w(TAG, "Streaming WITHOUT a password ($source)")
        val security = ServerSecurity(
            authenticator = login?.let { DigestAuthenticator(it) },
            path = config.server.path,
            throttle = AuthThrottle(),
            maxClients = config.server.maxClients,
            acceptConnection = ::acceptsConnection
        )
        val video = config.video
        val newStream = AfterlensRtspStream(
            context = appContext,
            port = port,
            connectChecker = Checker(onEvent),
            videoSource = videoSource,
            audioSource = NoAudioSource(),
            audioEnabled = false,
            security = security
        )
        newStream.setVideoCodec(
            when (video.codec) {
                VideoCodec.H264 -> PedroVideoCodec.H264
                VideoCodec.H265 -> PedroVideoCodec.H265
            }
        )
        val prepared = try {
            newStream.prepareVideo(
                width = video.width,
                height = video.height,
                bitrate = video.bitrateBps,
                fps = video.fps,
                iFrameInterval = video.keyframeIntervalSeconds,
                rotation = rotation
            ) &&
                newStream.prepareAudio(AUDIO_SAMPLE_RATE, false, AUDIO_BITRATE)
        } catch (e: IllegalArgumentException) {
            Logger.e(TAG, "Encoder or camera rejected $video", e)
            false
        }
        if (!prepared) {
            newStream.release()
            return failed(StreamErrorCode.ENC_UNSUPPORTED_CONFIG, "Can't stream $video")
        }
        newStream.getStreamClient().setClientListener(ClientEvents(onEvent))
        newStream.setFpsListener { fps -> onEvent(EngineEvent.Fps(fps)) }
        try {
            newStream.startStream()
        } catch (e: RuntimeException) {
            // Camera2 throws when the camera is missing or held by another app.
            Logger.e(TAG, "Start failed", e)
            runCatching { newStream.release() }
            return failed(StreamErrorCode.CAM_UNAVAILABLE, e.message.orEmpty())
        }
        synchronized(lock) {
            stream = newStream
            camera = videoSource as? Camera2Source
            preview?.let { showPreview(newStream, it) }
        }
        if (config.stabilization) applyStabilization()
        Logger.i(
            TAG,
            "Streaming $source ${video.width}x${video.height}@${video.fps} rotation $rotation " +
                "on $endpoints"
        )
        return StartResult.Started(endpoints)
    }

    override fun stop() {
        val current = synchronized(lock) {
            val current = stream ?: return
            stream = null
            camera = null
            runCatching { if (current.isOnPreview) current.stopPreview() }
            current
        }
        runCatching {
            if (current.isStreaming) current.stopStream()
            current.release()
        }.onFailure { Logger.w(TAG, "Error while stopping", it) }
        Logger.i(TAG, "Stopped")
    }

    /** Turns on video stabilization once the camera runs (RootEncoder needs an open camera). */
    private fun applyStabilization() {
        val cameraSource = synchronized(lock) { camera } ?: return
        // The camera opens asynchronously; try for a few seconds.
        Thread({
            repeat(STABILIZATION_TRIES) {
                if (cameraSource.isRunning()) {
                    val on = runCatching {
                        cameraSource.enableOpticalVideoStabilization() ||
                            cameraSource.enableVideoStabilization()
                    }.getOrDefault(false)
                    Logger.i(TAG, if (on) "Stabilization on" else "Stabilization not supported")
                    return@Thread
                }
                Thread.sleep(STABILIZATION_RETRY_MS)
            }
        }, "stabilization").start()
    }

    /**
     * Debug builds and tests only: reports a server failure as if the camera or socket had died,
     * so the watchdog can be tested (P6-T01 fault injection).
     */
    fun injectFailure() {
        Logger.w(TAG, "Injecting a failure (debug)")
        events?.invoke(
            EngineEvent.Failed(StreamError(StreamErrorCode.SERVER_FAILED, "Injected failure"))
        )
    }

    override fun currentEndpoints(config: StreamConfig): List<String> =
        Endpoints.shareable(Endpoints.systemIpv4Addresses())
            .map { Endpoints.rtspUrl(it.address, config.server.rtspPort, config.server.path) }

    override fun switchCamera(): CameraFacing? {
        val cameraSource = synchronized(lock) { camera } ?: return null
        return try {
            cameraSource.switchCamera()
            val facing = cameraSource.getCameraFacing().toModel()
            Logger.i(TAG, "Switched to the $facing camera")
            facing
        } catch (e: RuntimeException) {
            Logger.w(TAG, "Camera switch failed", e)
            null
        }
    }

    /**
     * Shows the stream on [surface] (a SurfaceView's surface, from the main thread). The preview
     * appears while a stream runs and comes back by itself after the next start.
     */
    fun attachPreview(surface: Surface, width: Int, height: Int) {
        synchronized(lock) {
            val target = PreviewTarget(surface, width, height)
            preview = target
            stream?.let { showPreview(it, target) }
        }
    }

    /** Call when the preview surface is destroyed. Streaming continues without it. */
    fun detachPreview(surface: Surface) {
        synchronized(lock) {
            if (preview?.surface != surface) return
            preview = null
            stream?.let { if (it.isOnPreview) runCatching { it.stopPreview() } }
        }
    }

    private fun showPreview(target: AfterlensRtspStream, preview: PreviewTarget) {
        if (!preview.surface.isValid) return
        runCatching {
            if (target.isOnPreview) target.stopPreview()
            target.startPreview(preview.surface, preview.width, preview.height)
        }.onFailure { Logger.w(TAG, "Preview failed", it) }
    }

    /**
     * RootEncoder rotation for the chosen stream [orientation], independent of how the phone is
     * held (the app UI is locked to portrait; upside-down screens are corrected).
     */
    private fun cameraRotation(orientation: StreamOrientation): Int {
        val displayRotation = appContext.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
        return when (orientation) {
            StreamOrientation.PORTRAIT -> if (displayRotation == Surface.ROTATION_180) 270 else 90
            StreamOrientation.LANDSCAPE -> if (displayRotation == Surface.ROTATION_270) 180 else 0
        }
    }

    /** No viewers over mobile data or a VPN (doc 07 §5). */
    private fun acceptsConnection(local: java.net.InetAddress): Boolean {
        val name = runCatching { NetworkInterface.getByInetAddress(local)?.name }.getOrNull()
        return Endpoints.acceptsConnection(name, local.isLoopbackAddress)
    }

    private fun isPortFree(port: Int): Boolean = try {
        ServerSocket(port).use { true }
    } catch (_: IOException) {
        false
    }

    private fun failed(code: StreamErrorCode, detail: String): StartResult.Failed {
        Logger.w(TAG, "Start failed: $code $detail")
        return StartResult.Failed(StreamError(code, detail))
    }

    private class PreviewTarget(val surface: Surface, val width: Int, val height: Int)

    /** RootEncoder callbacks. For a server, only failures matter here. */
    private class Checker(private val onEvent: (EngineEvent) -> Unit) : ConnectChecker {
        override fun onConnectionStarted(url: String) = Unit
        override fun onConnectionSuccess() = Unit
        override fun onConnectionFailed(reason: String) {
            onEvent(EngineEvent.Failed(StreamError(StreamErrorCode.SERVER_FAILED, reason)))
        }
        override fun onDisconnect() = Unit
        override fun onAuthError() = Unit
        override fun onAuthSuccess() = Unit
    }

    /** Losing the camera (another app took it, or the system cut it off) ends the stream. */
    private class CameraEvents(private val onEvent: (EngineEvent) -> Unit) : CameraCallbacks {
        override fun onCameraChanged(facing: CameraHelper.Facing) = Unit
        override fun onCameraOpened() = Unit
        override fun onCameraError(error: String) {
            Logger.w(TAG, "Camera error: $error")
            onEvent(EngineEvent.Failed(StreamError(StreamErrorCode.CAM_UNAVAILABLE, error)))
        }
        override fun onCameraDisconnected() {
            Logger.w(TAG, "Camera disconnected by the system")
            onEvent(
                EngineEvent.Failed(
                    StreamError(StreamErrorCode.CAM_UNAVAILABLE, "Camera disconnected")
                )
            )
        }
    }

    private class ClientEvents(private val onEvent: (EngineEvent) -> Unit) : ClientListener {
        override fun onClientConnected(client: ServerClient) {
            onEvent(EngineEvent.ClientConnected(client.getAddress()))
        }
        override fun onClientDisconnected(client: ServerClient) {
            onEvent(EngineEvent.ClientDisconnected(client.getAddress()))
        }
        override fun onClientNewBitrate(bitrate: Long, client: ServerClient) = Unit
    }

    private companion object {
        const val TAG = "RtspEngine"
        const val AUDIO_SAMPLE_RATE = 44_100
        const val AUDIO_BITRATE = 64_000
        const val STABILIZATION_TRIES = 20
        const val STABILIZATION_RETRY_MS = 250L

        fun CameraFacing.toPedro() = when (this) {
            CameraFacing.BACK -> CameraHelper.Facing.BACK
            CameraFacing.FRONT -> CameraHelper.Facing.FRONT
        }

        fun CameraHelper.Facing.toModel() = when (this) {
            CameraHelper.Facing.BACK -> CameraFacing.BACK
            CameraHelper.Facing.FRONT -> CameraFacing.FRONT
        }
    }
}
