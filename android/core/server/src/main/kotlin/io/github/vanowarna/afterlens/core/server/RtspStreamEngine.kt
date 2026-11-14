package io.github.vanowarna.afterlens.core.server

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import android.view.Surface
import com.pedro.common.ConnectChecker
import com.pedro.common.VideoCodec as PedroVideoCodec
import com.pedro.encoder.input.sources.audio.AudioSource
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.audio.NoAudioSource
import com.pedro.encoder.input.sources.video.Camera2Source
import com.pedro.encoder.input.sources.video.VideoSource
import com.pedro.encoder.input.video.CameraCallbacks
import com.pedro.encoder.input.video.CameraHelper
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.http.HttpClientInfo
import io.github.vanowarna.afterlens.core.http.HttpServer
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.LumaHistogram
import io.github.vanowarna.afterlens.core.model.MdnsNames
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.model.StreamRotation
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import io.github.vanowarna.afterlens.core.security.AuthThrottle
import io.github.vanowarna.afterlens.core.security.Credentials
import io.github.vanowarna.afterlens.core.security.DigestAuthenticator
import io.github.vanowarna.afterlens.core.server.rtsp.ClientListener
import io.github.vanowarna.afterlens.core.server.rtsp.ServerClient
import io.github.vanowarna.afterlens.core.server.rtsp.ServerSecurity
import io.github.vanowarna.afterlens.core.stream.AudioPolicy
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
 * Audio (F-09, P7) is off by default (D-07). Off: an AAC encoder is prepared because RootEncoder
 * always starts it, but the server is video-only and no microphone is opened. On (camera streams
 * only): the microphone feeds AAC-LC 48 kHz mono 64 kb/s and the SDP gets an audio track. The
 * app checks the RECORD_AUDIO permission before it asks for audio.
 *
 * Viewers must log in with [credentials] (Digest, doc 07 §3); null means no password, which the
 * app allows only for the debug test pattern. Wrong logins count in [throttle], which the app
 * shares with every server so a block applies to all of them (doc 07 §3 lockout).
 *
 * While live, the stream is announced over mDNS as `Afterlens-<device name>` (F-12, [mdns]), and
 * [viewers] lists who is watching (F-15).
 *
 * Threading: [start], [stop] and [switchCamera] run on the stream controller's worker. The preview
 * calls come from the main thread; [lock] guards the hand-over between the two.
 */
class RtspStreamEngine(
    context: Context,
    private val throttle: AuthThrottle = AuthThrottle(),
    private val credentials: (VideoSourceKind) -> Credentials?
) : StreamEngine {

    private val appContext = context.applicationContext
    private val lock = Any()
    private var stream: AfterlensRtspStream? = null
    private var camera: Camera2Source? = null
    private var preview: PreviewTarget? = null
    private var httpServer: HttpServer? = null

    /** The on-screen text of the running stream (F-13); null when not streaming. */
    private var osd: OsdOverlay? = null

    /** Edits the running camera's capture request (stabilization, Pro controls) on one thread. */
    private val tuner = CameraTuner(appContext) { synchronized(lock) { camera } }

    @Volatile
    private var events: ((EngineEvent) -> Unit)? = null

    /** The camera name from Settings (P9); null until the app sets it (then the phone's name). */
    @Volatile
    private var cameraName: String? = null

    private val mdns = MdnsAdvertiser(appContext, cameraName = { cameraName })

    /** The addresses the mDNS announcement was made for; a change means announcing again. */
    @Volatile
    private var announcedAddresses: Set<String> = emptySet()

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
                rotation = config.rotationDegrees
            }
        }

        val login = credentials(source)
        if (login == null) Logger.w(TAG, "Streaming WITHOUT a password ($source)")
        // One login and one throttle for RTSP and HTTP: guesses on either port count together.
        val authenticator = login?.let { DigestAuthenticator(it) }
        val security = ServerSecurity(
            authenticator = authenticator,
            path = config.server.path,
            throttle = throttle,
            maxClients = config.server.maxClients,
            acceptConnection = ::acceptsConnection
        )
        val video = config.video
        val withAudio = AudioPolicy.usesMicrophone(config, source)
        val audioSource: AudioSource = if (withAudio) MicrophoneSource() else NoAudioSource()
        val newStream = AfterlensRtspStream(
            context = appContext,
            port = port,
            connectChecker = Checker(onEvent),
            videoSource = videoSource,
            audioSource = audioSource,
            audioEnabled = withAudio,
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
                // With audio on, prepareMicrophone below opens the real microphone instead.
                (withAudio || newStream.prepareAudio(AUDIO_SAMPLE_RATE, false, AUDIO_BITRATE))
        } catch (e: IllegalArgumentException) {
            Logger.e(TAG, "Encoder or camera rejected $video", e)
            false
        }
        if (!prepared) {
            newStream.release()
            return failed(StreamErrorCode.ENC_UNSUPPORTED_CONFIG, "Can't stream $video")
        }
        if (withAudio) prepareMicrophone(newStream)?.let { return it }
        newStream.getStreamClient().setClientListener(ClientEvents(onEvent))
        newStream.setFpsListener { fps -> onEvent(EngineEvent.Fps(fps)) }
        try {
            newStream.startStream()
        } catch (e: RuntimeException) {
            // Camera2 throws when the camera is missing or held by another app; the microphone
            // throws when another app records (a phone call) or the permission was taken away.
            Logger.e(TAG, "Start failed", e)
            runCatching { newStream.release() }
            val code = if (withAudio && e.isFromMicrophone()) {
                StreamErrorCode.MIC_UNAVAILABLE
            } else {
                StreamErrorCode.CAM_UNAVAILABLE
            }
            return failed(code, e.message.orEmpty())
        }
        // The GL filters work in stream pixels: the encoder size after rotation.
        val portrait = StreamRotation.isPortrait(rotation)
        val overlay = OsdOverlay(
            gl = newStream.getGlInterface(),
            frameWidth = if (portrait) video.height else video.width,
            frameHeight = if (portrait) video.width else video.height,
            defaultName = cameraName ?: deviceName()
        )
        synchronized(lock) {
            stream = newStream
            camera = videoSource as? Camera2Source
            osd = overlay
            preview?.let { showPreview(newStream, it) }
        }
        startHttp(config.server.httpPort, authenticator, throttle)
        if (config.stabilization) applyStabilization()
        announce(config)
        if (config.osd.enabled) applyOsd(config.osd)
        Logger.i(
            TAG,
            "Streaming $source ${video.width}x${video.height}@${video.fps} ${video.codec} " +
                "rotation $rotation audio ${if (withAudio) "on" else "off"} on $endpoints"
        )
        return StartResult.Started(endpoints)
    }

    /**
     * Opens the microphone and the AAC encoder (F-09). Returns the failure to report, or null when
     * audio is ready. RootEncoder throws IllegalArgumentException when the microphone can't be
     * opened (no permission, or another app holds it).
     */
    private fun prepareMicrophone(target: AfterlensRtspStream): StartResult.Failed? {
        val ready = try {
            target.prepareAudio(
                AudioPolicy.SAMPLE_RATE_HZ,
                AudioPolicy.STEREO,
                AudioPolicy.BITRATE_BPS
            )
        } catch (e: RuntimeException) {
            Logger.e(TAG, "Microphone unavailable", e)
            runCatching { target.release() }
            return failed(StreamErrorCode.MIC_UNAVAILABLE, e.message ?: "Microphone unavailable")
        }
        if (ready) return null
        runCatching { target.release() }
        return failed(StreamErrorCode.ENC_UNSUPPORTED_CONFIG, "No AAC encoder for 48 kHz mono")
    }

    /**
     * Starts the snapshot/MJPEG server (F-10, F-11) next to RTSP. A busy port is logged and
     * skipped: RTSP keeps running without it.
     */
    private fun startHttp(port: Int, authenticator: DigestAuthenticator?, throttle: AuthThrottle) {
        val server = HttpServer(
            port = port,
            source = GlJpegSource { synchronized(lock) { stream } },
            authenticator = authenticator,
            throttle = throttle,
            acceptConnection = ::acceptsConnection
        )
        try {
            server.start()
        } catch (e: IOException) {
            Logger.w(TAG, "${StreamErrorCode.NET_PORT_IN_USE}: HTTP port $port is in use", e)
            return
        }
        synchronized(lock) { httpServer = server }
    }

    /** Viewers of the snapshot/MJPEG server (for the clients list, F-15). */
    val httpClients: List<HttpClientInfo>
        get() = synchronized(lock) { httpServer }?.clients.orEmpty()

    /** Closes HTTP viewer [id]. False if it is not connected. */
    fun disconnectHttpClient(id: Long): Boolean =
        synchronized(lock) { httpServer }?.disconnect(id) ?: false

    override fun stop() {
        mdns.stop()
        synchronized(lock) { httpServer.also { httpServer = null } }?.stop()
        val current = synchronized(lock) {
            val current = stream ?: return
            stream = null
            camera = null
            osd?.release()
            osd = null
            runCatching { if (current.isOnPreview) current.stopPreview() }
            current
        }
        runCatching {
            if (current.isStreaming) current.stopStream()
            current.release()
        }.onFailure { Logger.w(TAG, "Error while stopping", it) }
        Logger.i(TAG, "Stopped")
    }

    /**
     * Announces RTSP and the HTTP server (snapshot/MJPEG, started with the stream on
     * `config.server.httpPort`) over mDNS under one name (F-12). The TXT `path` tells clients
     * the stream path.
     */
    private fun announce(config: StreamConfig) {
        announcedAddresses = shareableAddresses()
        mdns.start(
            listOf(
                MdnsAdvertiser.Service(
                    type = MdnsNames.RTSP_SERVICE_TYPE,
                    port = config.server.rtspPort,
                    txt = mapOf("path" to MdnsNames.rtspTxtPath(config.server.path))
                ),
                MdnsAdvertiser.Service(
                    type = MdnsNames.HTTP_SERVICE_TYPE,
                    port = config.server.httpPort
                )
            )
        )
    }

    /**
     * Call when networks change (any thread). Announces the stream again if the phone's
     * addresses changed, so viewers on a new Wi-Fi find it; ignored when not streaming.
     */
    fun onNetworkChanged() {
        if (synchronized(lock) { stream } == null) return
        val addresses = shareableAddresses()
        if (addresses == announcedAddresses) return
        announcedAddresses = addresses
        mdns.refresh()
    }

    private fun shareableAddresses(): Set<String> =
        Endpoints.shareable(Endpoints.systemIpv4Addresses()).map { it.address }.toSet()

    /** Viewers of every server: RTSP and HTTP (snapshot/MJPEG). */
    override fun viewers(): List<ViewerInfo> {
        val current = synchronized(lock) { stream } ?: return emptyList()
        return current.viewers() + httpViewers()
    }

    override fun disconnectViewer(id: String) {
        val current = synchronized(lock) { stream } ?: return
        when {
            id.startsWith(RTSP_ID_PREFIX) -> current.disconnectViewer(id)
            else -> disconnectHttpViewer(id)
        }
    }

    private fun httpViewers(): List<ViewerInfo> = httpClients.map {
        ViewerInfo(
            id = HTTP_ID_PREFIX + it.id,
            address = it.address,
            protocol = ViewerInfo.HTTP,
            connectedAtMillis = it.connectedAtMillis,
            bytesSent = it.bytesSent
        )
    }

    /** Drops an HTTP viewer; ids that are not `rtsp-…` end up here. */
    private fun disconnectHttpViewer(id: String) {
        val number = id.removePrefix(HTTP_ID_PREFIX).toLongOrNull()
        if (number == null || !disconnectHttpClient(number)) Logger.d(TAG, "No viewer $id")
    }

    /** Turns on video stabilization once the camera runs (RootEncoder needs an open camera). */
    private fun applyStabilization() {
        val cameraSource = synchronized(lock) { camera } ?: return
        // The camera opens asynchronously; try for a few seconds. On the tuning thread, so it
        // never edits the capture request at the same time as the Pro controls.
        tuner.execute {
            repeat(STABILIZATION_TRIES) {
                if (cameraSource.isRunning()) {
                    val on = runCatching {
                        cameraSource.enableOpticalVideoStabilization() ||
                            cameraSource.enableVideoStabilization()
                    }.getOrDefault(false)
                    Logger.i(TAG, if (on) "Stabilization on" else "Stabilization not supported")
                    return@execute
                }
                Thread.sleep(STABILIZATION_RETRY_MS)
            }
        }
    }

    /** Pro camera values (F-08): applied on the tuning thread once the camera is ready. */
    override fun applyControls(settings: CameraControlSettings) = tuner.apply(settings)

    /** Date-time / name text (F-13): shown, changed or hidden on the running stream. */
    override fun applyOsd(settings: OsdSettings) {
        val overlay = synchronized(lock) { osd } ?: return
        overlay.apply(settings)
        Logger.i(
            TAG,
            if (settings.enabled) {
                "OSD on ${settings.position} time ${settings.showTime} name ${settings.showName}"
            } else {
                "OSD off"
            }
        )
    }

    /**
     * The camera name from the app's Settings (P9): the mDNS name and the default on-screen-text
     * name. Any thread. A running stream is announced again under the new name at once; its
     * on-screen text picks the name up at the next start.
     */
    fun setCameraName(name: String?) {
        val next = name?.takeIf { it.isNotBlank() }
        if (next == cameraName) return
        cameraName = next
        if (synchronized(lock) { stream } != null) mdns.refresh()
    }

    /**
     * The brightness histogram of the running stream (Pro panel, P9): one frame from the GL
     * pipeline, shrunk to [HISTOGRAM_WIDTH] pixels wide, counted in [LumaHistogram.BINS] bands.
     * Null when not streaming or no frame arrived. Blocks up to a second: call it from a
     * background thread, about once a second at most (each call reads a full frame back).
     */
    fun sampleHistogram(): IntArray? {
        val target = synchronized(lock) { stream }?.takeIf { it.isStreaming } ?: return null
        val frame = GlFrameCapture.capture(target) ?: return null
        var small: Bitmap? = null
        return try {
            val height = (frame.height.toLong() * HISTOGRAM_WIDTH / frame.width.coerceAtLeast(1))
                .toInt().coerceAtLeast(1)
            // May return the same bitmap when the size already matches.
            val scaled = Bitmap.createScaledBitmap(frame, HISTOGRAM_WIDTH, height, false)
            small = scaled
            val pixels = IntArray(scaled.width * scaled.height)
            scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
            LumaHistogram.fromArgb(pixels)
        } catch (e: RuntimeException) {
            Logger.w(TAG, "Histogram failed", e)
            null
        } finally {
            small?.takeIf { it !== frame }?.recycle()
            frame.recycle()
        }
    }

    /** The phone's name as set by the user (Settings > About), else the model. */
    private fun deviceName(): String = runCatching {
        Settings.Global.getString(appContext.contentResolver, Settings.Global.DEVICE_NAME)
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: Build.MODEL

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

    /** No viewers over mobile data, a VPN or a global IPv6 address (doc 07 §5). */
    private fun acceptsConnection(local: java.net.InetAddress): Boolean {
        val name = runCatching { NetworkInterface.getByInetAddress(local)?.name }.getOrNull()
        return Endpoints.acceptsConnection(
            interfaceName = name,
            isLoopback = local.isLoopbackAddress,
            isGlobalIpv6 = Endpoints.isGlobalIpv6(local.address)
        )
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

        /** Histogram frames are shrunk to this width (64 × 36 for 16:9): plenty for 16 bands. */
        const val HISTOGRAM_WIDTH = 64

        /** HTTP viewers are listed as `http-1`, `http-2`… (never `rtsp-`). */
        const val HTTP_ID_PREFIX = "http-"

        /** RtspServer names its viewers `rtsp-1`, `rtsp-2`… */
        const val RTSP_ID_PREFIX = "rtsp-"

        /** RootEncoder's microphone classes (MicrophoneManager and friends). */
        const val MICROPHONE_PACKAGE = "com.pedro.encoder.input.audio."

        /** True when RootEncoder's microphone code threw this (not the camera). */
        fun Throwable.isFromMicrophone(): Boolean = stackTrace.any {
            it.className.startsWith(MICROPHONE_PACKAGE) ||
                it.className == MicrophoneSource::class.java.name
        }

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
