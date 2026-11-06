package io.github.vanowarna.afterlens.core.server

import android.content.Context
import android.media.MediaCodec
import com.pedro.common.AudioCodec
import com.pedro.common.ConnectChecker
import com.pedro.common.VideoCodec
import com.pedro.encoder.input.sources.audio.AudioSource
import com.pedro.encoder.input.sources.video.VideoSource
import com.pedro.library.base.StreamBase
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import io.github.vanowarna.afterlens.core.server.rtsp.RtspServer
import io.github.vanowarna.afterlens.core.server.rtsp.RtspServerStreamClient
import io.github.vanowarna.afterlens.core.server.rtsp.ServerSecurity
import java.nio.ByteBuffer

/**
 * RootEncoder stream that serves RTSP from the phone with our forked server (`rtsp` package). It
 * mirrors RTSP-Server's `RtspServerStream`, plus video-only mode (no audio track in the SDP while
 * audio is off, ADR-0002) and [ServerSecurity].
 */
internal class AfterlensRtspStream(
    context: Context,
    port: Int,
    connectChecker: ConnectChecker,
    videoSource: VideoSource,
    audioSource: AudioSource,
    audioEnabled: Boolean,
    security: ServerSecurity
) : StreamBase(context, videoSource, audioSource) {

    private val rtspServer = RtspServer(connectChecker, port, security).apply {
        setOnlyVideo(!audioEnabled)
    }

    fun startStream() = super.startStream("")

    /** Viewers past PLAY, for the clients list (F-15). */
    fun viewers(): List<ViewerInfo> = rtspServer.viewers()

    fun disconnectViewer(id: String) = rtspServer.disconnect(id)

    override fun onAudioInfoImp(sampleRate: Int, isStereo: Boolean) {
        rtspServer.setAudioInfo(sampleRate, isStereo)
    }

    override fun startStreamImp(endPoint: String) = rtspServer.startServer()

    override fun stopStreamImp() = rtspServer.stopServer()

    override fun getAudioDataImp(audioBuffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        rtspServer.sendAudio(audioBuffer, info)
    }

    override fun onVideoInfoImp(sps: ByteBuffer, pps: ByteBuffer?, vps: ByteBuffer?) {
        rtspServer.setVideoInfo(sps.duplicate(), pps?.duplicate(), vps?.duplicate())
    }

    override fun getVideoDataImp(videoBuffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        rtspServer.sendVideo(videoBuffer, info)
    }

    override fun getStreamClient(): RtspServerStreamClient = RtspServerStreamClient(rtspServer)

    override fun setVideoCodecImp(codec: VideoCodec) = rtspServer.setVideoCodec(codec)

    override fun setAudioCodecImp(codec: AudioCodec) = rtspServer.setAudioCodec(codec)
}
