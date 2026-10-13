package io.github.vanowarna.afterlens.core.server

import android.content.Context
import com.pedro.common.ConnectChecker
import com.pedro.common.VideoCodec as PedroVideoCodec
import com.pedro.encoder.input.sources.audio.NoAudioSource
import com.pedro.rtspserver.server.ClientListener
import com.pedro.rtspserver.server.ServerClient
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.stream.Endpoints
import io.github.vanowarna.afterlens.core.stream.EngineEvent
import io.github.vanowarna.afterlens.core.stream.StartResult
import io.github.vanowarna.afterlens.core.stream.StreamEngine
import io.github.vanowarna.afterlens.core.stream.StreamError
import io.github.vanowarna.afterlens.core.stream.StreamErrorCode
import io.github.vanowarna.afterlens.core.stream.VideoSourceKind
import java.io.IOException
import java.net.ServerSocket

/**
 * [StreamEngine] backed by RootEncoder + RTSP-Server (ADR-0002).
 *
 * Phase 2 supports the synthetic test pattern only; the camera source arrives in Phase 3.
 * Audio stays off (D-07): an AAC encoder is prepared because RootEncoder always starts it, but the
 * server is video-only and no microphone is opened.
 */
class RtspStreamEngine(context: Context) : StreamEngine {

    private val appContext = context.applicationContext
    private var stream: AfterlensRtspStream? = null

    override fun start(
        config: StreamConfig,
        source: VideoSourceKind,
        onEvent: (EngineEvent) -> Unit
    ): StartResult {
        if (stream != null) stop()
        if (source != VideoSourceKind.SYNTHETIC) {
            return failed(StreamErrorCode.CAM_UNAVAILABLE, "Camera source arrives in Phase 3")
        }
        val port = config.server.rtspPort
        if (!isPortFree(
                port
            )
        ) {
            return failed(StreamErrorCode.NET_PORT_IN_USE, "Port $port is in use")
        }

        val endpoints = Endpoints.shareable(Endpoints.systemIpv4Addresses())
            .map { Endpoints.rtspUrl(it.address, port, config.server.path) }
        if (endpoints.isEmpty()) {
            return failed(StreamErrorCode.NET_NO_INTERFACE, "No Wi-Fi, hotspot or USB network")
        }

        val video = config.video
        val newStream = AfterlensRtspStream(
            context = appContext,
            port = port,
            connectChecker = Checker(onEvent),
            videoSource = SyntheticVideoSource(),
            audioSource = NoAudioSource(),
            audioEnabled = false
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
                rotation = 0
            ) &&
                newStream.prepareAudio(AUDIO_SAMPLE_RATE, false, AUDIO_BITRATE)
        } catch (e: IllegalArgumentException) {
            Logger.e(TAG, "Encoder rejected $video", e)
            false
        }
        if (!prepared) {
            newStream.release()
            return failed(StreamErrorCode.ENC_UNSUPPORTED_CONFIG, "Encoder can't do $video")
        }
        newStream.getStreamClient().setClientListener(ClientEvents(onEvent))
        newStream.startStream()
        stream = newStream
        Logger.i(
            TAG,
            "Streaming test pattern ${video.width}x${video.height}@${video.fps} on $endpoints"
        )
        return StartResult.Started(endpoints)
    }

    override fun stop() {
        val current = stream ?: return
        stream = null
        runCatching {
            if (current.isStreaming) current.stopStream()
            current.release()
        }.onFailure { Logger.w(TAG, "Error while stopping", it) }
        Logger.i(TAG, "Stopped")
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
    }
}
