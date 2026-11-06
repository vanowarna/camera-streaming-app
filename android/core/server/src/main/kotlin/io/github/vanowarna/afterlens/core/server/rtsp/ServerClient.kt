/*
 * Copyright (C) 2024 pedroSG94.
 * Copyright (C) 2026 The Afterlens authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Forked from pedroSG94/RTSP-Server 1.4.3 (commit 3b54a59). Changes are listed in
 * android/core/server/src/main/kotlin/io/github/vanowarna/afterlens/core/server/rtsp/README.md.
 */
package io.github.vanowarna.afterlens.core.server.rtsp

import android.media.MediaCodec
import com.pedro.common.ConnectChecker
import com.pedro.common.StreamingStatsReport
import com.pedro.common.frame.MediaFrame
import com.pedro.common.socket.base.SocketType
import com.pedro.rtsp.rtsp.Protocol
import com.pedro.rtsp.rtsp.RtspSender
import com.pedro.rtsp.rtsp.commands.Method
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.security.RtspRequestReader
import java.io.IOException
import java.nio.ByteBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * One connected viewer. Changes from the original: requests are read with size limits, the
 * handshake must finish within [HANDSHAKE_TIMEOUT_MS], each viewer gets its own session ID and the
 * login check comes from [ServerSecurity]. For the clients list (F-15) it knows its [id], transport
 * and start time, and can be dropped with [disconnect].
 */
class ServerClient internal constructor(
    /** Unique per server run, for the clients list (F-15). */
    val id: String,
    private val clientSocket: ClientSocket,
    private val serverIp: String,
    private val serverPort: Int,
    private var socketTimeout: Long,
    serverCommandManager: ServerCommandManager,
    security: ServerSecurity,
    private val listener: ClientListener
) {
    private val host = clientSocket.host
    private val socket = clientSocket.socket
    private val connectChecker = object : ConnectChecker {
        override fun onAuthError() {}
        override fun onAuthSuccess() {}
        override fun onConnectionStarted(url: String) {}
        override fun onConnectionSuccess() {}
        override fun onDisconnect() {}
        override fun onNewBitrate(bitrate: Long) {
            listener.onClientNewBitrate(bitrate, this@ServerClient)
        }
        override fun onStreamingStats(report: StreamingStatsReport) {
            listener.onClientStreamingStats(report, this@ServerClient)
        }
        override fun onConnectionFailed(reason: String) {
            listener.onClientDisconnected(this@ServerClient)
        }
    }
    private val commandManager = ServerCommandManager(security).apply {
        setServerInfo(serverIp, serverPort)
        setVideoInfo(
            requireNotNull(serverCommandManager.sps),
            serverCommandManager.pps,
            serverCommandManager.vps
        )
        setAudioInfo(serverCommandManager.sampleRate, serverCommandManager.isStereo)
        videoCodec = serverCommandManager.videoCodec
        audioCodec = serverCommandManager.audioCodec
        audioDisabled = serverCommandManager.audioDisabled
        videoDisabled = serverCommandManager.videoDisabled
        rtpTracks.trackVideo = serverCommandManager.rtpTracks.trackVideo
        rtpTracks.trackAudio = serverCommandManager.rtpTracks.trackAudio
        if (!findFreeServerPorts()) throw IllegalStateException("No free UDP port pair available")
    }
    private val rtspSender = RtspSender(connectChecker, commandManager)
    private val scope = CoroutineScope(Dispatchers.IO)
    private var job: Job? = null

    @Volatile
    var canSend = false
        private set

    /** Wall-clock time of PLAY; 0 until then. */
    @Volatile
    var connectedAtMillis = 0L
        private set

    // A few players need the stream to start at timestamp 0.
    private var startTs = 0L

    val droppedVideoFrames: Long get() = rtspSender.getDroppedVideoFrames()
    val droppedAudioFrames: Long get() = rtspSender.getDroppedAudioFrames()
    val sentVideoFrames: Long get() = rtspSender.getSentVideoFrames()
    val sentAudioFrames: Long get() = rtspSender.getSentAudioFrames()

    /** RTP + RTCP bytes sent (RootEncoder counts them in its send loop, for TCP and UDP). */
    val bytesSend: Long get() = rtspSender.getBytesSend()

    /** True when RTP goes over UDP; false for RTP interleaved in the RTSP TCP connection. */
    val usesUdp: Boolean get() = commandManager.protocol == Protocol.UDP
    val queueBytesOut: Long get() = rtspSender.getQueueBytesOut()
    val cacheSize: Int get() = rtspSender.getCacheSize()

    fun startClient() {
        job = scope.launch {
            startTs = 0L
            socket.connect()
            clientSocket.raw.soTimeout = HANDSHAKE_TIMEOUT_MS
            val reader = RtspRequestReader(clientSocket.raw.getInputStream().buffered())
            while (isActive) {
                try {
                    val request = commandManager.readRequest(reader)
                    if (request == null) {
                        listener.onClientDisconnected(this@ServerClient)
                        break
                    }
                    val cSeq = request.cSeq
                    if (cSeq == -1) {
                        socket.write(commandManager.createError(400, cSeq))
                        socket.flush()
                        continue
                    }
                    val response = commandManager.createResponse(
                        request.method,
                        request.text,
                        cSeq,
                        host
                    )
                    socket.write(response)
                    socket.flush()
                    val ok = response.startsWith("RTSP/1.0 200")
                    if (request.method == Method.PLAY && ok && !canSend) {
                        startSending()
                        // Viewers may stay silent while watching: no read timeout from now on.
                        clientSocket.raw.soTimeout = 0
                    } else if (request.method == Method.TEARDOWN) {
                        Logger.i(TAG, "Viewer $host left")
                        listener.onClientDisconnected(this@ServerClient)
                        break
                    }
                } catch (e: IOException) {
                    // Left, timed out in the handshake, or sent an oversized request.
                    Logger.i(TAG, "Viewer $host disconnected: ${e.javaClass.simpleName}")
                    listener.onClientDisconnected(this@ServerClient)
                    break
                } catch (e: Exception) {
                    Logger.w(TAG, "Unexpected error with $host", e)
                }
            }
        }
    }

    private suspend fun startSending() {
        if (!commandManager.videoDisabled) {
            rtspSender.setVideoInfo(
                requireNotNull(commandManager.sps),
                commandManager.pps,
                commandManager.vps
            )
        }
        if (!commandManager.audioDisabled) {
            rtspSender.setAudioInfo(commandManager.sampleRate, commandManager.isStereo)
        }
        val video = !commandManager.videoDisabled
        val audio = !commandManager.audioDisabled
        val none = arrayOf<Int?>(null, null)
        rtspSender.setSocketsInfo(
            SocketType.JAVA,
            commandManager.protocol,
            host,
            socketTimeout,
            if (video) commandManager.videoServerPorts else none,
            if (audio) commandManager.audioServerPorts else none,
            if (video) commandManager.videoPorts else none,
            if (audio) commandManager.audioPorts else none
        )
        rtspSender.setSocket(socket)
        rtspSender.start()
        connectedAtMillis = System.currentTimeMillis()
        listener.onClientConnected(this@ServerClient)
        canSend = true
    }

    fun stopClient() {
        CoroutineScope(Dispatchers.IO).launch {
            canSend = false
            startTs = 0L
            rtspSender.stop()
            job?.cancelAndJoin()
            job = null
            socket.close()
        }
    }

    /**
     * Drops this viewer (F-15 Disconnect). Closing the socket ends the blocking read at once, so
     * the connection is gone well within a second; the read loop then reports the disconnect.
     */
    fun disconnect() {
        Logger.i(TAG, "Disconnecting viewer $host")
        canSend = false
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { clientSocket.raw.close() }
            listener.onClientDisconnected(this@ServerClient)
        }
    }

    fun getAddress() = host

    fun isAlive(): Boolean = job?.isActive == true

    fun hasCongestion(percentUsed: Float): Boolean = rtspSender.hasCongestion(percentUsed)

    fun setLogs(enable: Boolean) = rtspSender.setLogs(enable)

    fun resizeCache(newSize: Int) = rtspSender.resizeCache(newSize)

    fun clearCache() = rtspSender.clearCache()

    fun getItemsInCache(): Int = rtspSender.getItemsInCache()

    fun resetSentAudioFrames() = rtspSender.resetSentAudioFrames()

    fun resetSentVideoFrames() = rtspSender.resetSentVideoFrames()

    fun resetDroppedAudioFrames() = rtspSender.resetDroppedAudioFrames()

    fun resetDroppedVideoFrames() = rtspSender.resetDroppedVideoFrames()

    fun resetBytesSend() = rtspSender.resetBytesSend()

    fun setBitrateExponentialFactor(factor: Float) = rtspSender.setBitrateExponentialFactor(factor)

    fun getBitrateExponentialFactor() = rtspSender.getBitrateExponentialFactor()

    fun setSocketTimeout(timeout: Long) {
        socketTimeout = timeout
    }

    fun sendVideoFrame(videoBuffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (canSend) {
            if (startTs == 0L) startTs = info.presentationTimeUs
            rtspSender.sendMediaFrame(
                videoBuffer,
                info.toMediaFrameInfo(startTs),
                MediaFrame.Type.VIDEO
            )
        }
    }

    fun sendAudioFrame(audioBuffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (canSend) {
            if (startTs == 0L) startTs = info.presentationTimeUs
            rtspSender.sendMediaFrame(
                audioBuffer,
                info.toMediaFrameInfo(startTs),
                MediaFrame.Type.AUDIO
            )
        }
    }

    private companion object {
        const val TAG = "RtspClient"

        // Long enough for a person to type the password into VLC's login dialog (owner report).
        const val HANDSHAKE_TIMEOUT_MS = 60_000
    }
}
