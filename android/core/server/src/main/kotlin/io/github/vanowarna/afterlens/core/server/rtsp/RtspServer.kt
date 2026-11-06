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
import com.pedro.common.AudioCodec
import com.pedro.common.ConnectChecker
import com.pedro.common.StreamingStatsReport
import com.pedro.common.VideoCodec
import com.pedro.common.onMainThread
import com.pedro.common.onMainThreadHandler
import com.pedro.common.socket.base.StreamSocket
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

/**
 * The RTSP server. Changes from the original: [ServerSecurity] decides who is served (Digest
 * login, viewer limit, no mobile data or VPN), each connection's own local address is used in
 * its URLs, only java.net sockets are used, and [viewers]/[disconnect] back the clients list
 * (F-15).
 */
class RtspServer(
    private val connectChecker: ConnectChecker,
    val port: Int,
    private val security: ServerSecurity
) : ClientListener {

    private val server = StreamServerSocket()
    private val clients = mutableListOf<ServerClient>()
    private val scope = CoroutineScope(Dispatchers.IO)
    private var job: Job? = null

    @Volatile
    private var running = false
    private var isEnableLogs = false
    private val semaphore = Semaphore(0)
    private val serverCommandManager = ServerCommandManager(security)
    private var clientListener: ClientListener? = null
    private var socketTimeout: Long = StreamSocket.DEFAULT_TIMEOUT
    private val nextClientId = AtomicInteger(1)

    val droppedAudioFrames: Long get() = sumOf { it.droppedAudioFrames }
    val droppedVideoFrames: Long get() = sumOf { it.droppedVideoFrames }
    val sentAudioFrames: Long get() = sumOf { it.sentAudioFrames }
    val sentVideoFrames: Long get() = sumOf { it.sentVideoFrames }
    val bytesSend: Long get() = sumOf { it.bytesSend }
    val queueBytesOut: Long get() = sumOf { it.queueBytesOut }
    val cacheSize: Int
        get() = synchronized(clients) {
            if (clients.isEmpty()) 0 else clients.sumOf { it.cacheSize } / clients.size
        }

    private fun sumOf(value: (ServerClient) -> Long): Long =
        synchronized(clients) { clients.sumOf(value) }

    fun setClientListener(clientListener: ClientListener?) {
        this.clientListener = clientListener
    }

    fun setSocketTimeout(timeout: Long) {
        require(timeout >= 0) { "Socket timeout must be >= 0" }
        socketTimeout = timeout
        forEachClient { it.setSocketTimeout(timeout) }
    }

    fun startServer() {
        running = true
        job = scope.launch {
            serverCommandManager.updateTimestamp()
            try {
                if (!serverCommandManager.videoDisabled) {
                    if (!serverCommandManager.videoInfoReady()) {
                        semaphore.drainPermits()
                        semaphore.tryAcquire(VIDEO_INFO_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    }
                    if (!serverCommandManager.videoInfoReady()) {
                        onMainThread { connectChecker.onConnectionFailed("Video info is null") }
                        return@launch
                    }
                }
                server.create(port)
                Logger.i(TAG, "Server listening on port $port")
            } catch (e: Exception) {
                Logger.e(TAG, "Server creation failed", e)
                onMainThread { connectChecker.onConnectionFailed("Server creation failed") }
                return@launch
            }
            while (running) {
                try {
                    val clientSocket = server.accept()
                    accept(clientSocket)
                } catch (_: IOException) {
                    break // server.close() was called
                } catch (e: Exception) {
                    Logger.w(TAG, "Accept error", e)
                }
            }
            Logger.i(TAG, "Server finished")
        }
    }

    private fun accept(clientSocket: ClientSocket) {
        if (!security.acceptConnection(clientSocket.localAddress)) {
            Logger.w(TAG, "Refused ${clientSocket.host}: arrived over mobile data or a VPN")
            runCatching { clientSocket.raw.close() }
            return
        }
        val full = synchronized(clients) { clients.size >= security.maxClients }
        if (full) {
            Logger.w(TAG, "Refused ${clientSocket.host}: ${security.maxClients} viewers already")
            runCatching {
                clientSocket.raw.getOutputStream().write(
                    "RTSP/1.0 503 Service Unavailable\r\nServer: Afterlens\r\n\r\n".toByteArray()
                )
                clientSocket.raw.close()
            }
            return
        }
        val serverIp = clientSocket.localAddress.hostAddress?.substringBefore('%') ?: "0.0.0.0"
        val client = ServerClient(
            "rtsp-${nextClientId.getAndIncrement()}",
            clientSocket,
            serverIp,
            port,
            socketTimeout,
            serverCommandManager,
            security,
            this
        )
        client.setLogs(isEnableLogs)
        synchronized(clients) { clients.add(client) }
        client.startClient()
    }

    fun getNumClients(): Int = synchronized(clients) { clients.size }

    /** Viewers that are watching (past PLAY), for the clients list (F-15). */
    fun viewers(): List<ViewerInfo> = synchronized(clients) {
        clients.filter { it.canSend }.map {
            ViewerInfo(
                id = it.id,
                address = it.getAddress(),
                protocol = if (it.usesUdp) ViewerInfo.RTSP_UDP else ViewerInfo.RTSP_TCP,
                connectedAtMillis = it.connectedAtMillis,
                bytesSent = it.bytesSend
            )
        }
    }

    /** Drops the viewer with this [ServerClient.id] (F-15); unknown ids are ignored. */
    fun disconnect(id: String) {
        synchronized(clients) { clients.firstOrNull { it.id == id } }?.disconnect()
    }

    fun stopServer() {
        synchronized(clients) {
            clients.forEach { it.stopClient() }
            clients.clear()
        }
        server.close()
        CoroutineScope(Dispatchers.IO).launch {
            job?.cancelAndJoin()
            job = null
            semaphore.release()
        }
        running = false
    }

    fun isRunning(): Boolean = running

    fun setOnlyAudio(onlyAudio: Boolean) {
        if (onlyAudio) {
            serverCommandManager.rtpTracks.trackAudio = 0
            serverCommandManager.rtpTracks.trackVideo = 1
        } else {
            serverCommandManager.rtpTracks.trackVideo = 0
            serverCommandManager.rtpTracks.trackAudio = 1
        }
        serverCommandManager.audioDisabled = false
        serverCommandManager.videoDisabled = onlyAudio
    }

    fun setOnlyVideo(onlyVideo: Boolean) {
        serverCommandManager.rtpTracks.trackVideo = 0
        serverCommandManager.rtpTracks.trackAudio = 1
        serverCommandManager.videoDisabled = false
        serverCommandManager.audioDisabled = onlyVideo
    }

    fun setLogs(enable: Boolean) {
        isEnableLogs = enable
        forEachClient { it.setLogs(enable) }
    }

    fun sendVideo(videoBuffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (serverCommandManager.videoDisabled) return
        forEachClient { if (it.isAlive() && it.canSend) it.sendVideoFrame(videoBuffer, info) }
    }

    fun sendAudio(audioBuffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (serverCommandManager.audioDisabled) return
        forEachClient { if (it.isAlive() && it.canSend) it.sendAudioFrame(audioBuffer, info) }
    }

    fun setVideoInfo(sps: ByteBuffer, pps: ByteBuffer?, vps: ByteBuffer?) {
        serverCommandManager.setVideoInfo(sps, pps, vps)
        semaphore.release()
    }

    fun setAudioInfo(sampleRate: Int, isStereo: Boolean) {
        serverCommandManager.setAudioInfo(sampleRate, isStereo)
    }

    fun setVideoCodec(videoCodec: VideoCodec) {
        check(!isRunning()) { "Set the video codec before startServer" }
        serverCommandManager.videoCodec = videoCodec
    }

    fun setAudioCodec(audioCodec: AudioCodec) {
        check(!isRunning()) { "Set the audio codec before startServer" }
        serverCommandManager.audioCodec = audioCodec
    }

    fun hasCongestion(percentUsed: Float): Boolean =
        synchronized(clients) { clients.any { it.hasCongestion(percentUsed) } }

    fun resizeCache(newSize: Int) = forEachClient { it.resizeCache(newSize) }

    fun clearCache() = forEachClient { it.clearCache() }

    fun getItemsInCache(): Int = synchronized(clients) { clients.sumOf { it.getItemsInCache() } }

    fun resetSentAudioFrames() = forEachClient { it.resetSentAudioFrames() }

    fun resetSentVideoFrames() = forEachClient { it.resetSentVideoFrames() }

    fun resetDroppedAudioFrames() = forEachClient { it.resetDroppedAudioFrames() }

    fun resetDroppedVideoFrames() = forEachClient { it.resetDroppedVideoFrames() }

    fun resetBytesSend() = forEachClient { it.resetBytesSend() }

    fun setBitrateExponentialFactor(factor: Float) =
        forEachClient { it.setBitrateExponentialFactor(factor) }

    fun getBitrateExponentialFactor(): Float = synchronized(clients) {
        if (clients.isEmpty()) {
            0f
        } else {
            clients.map {
                it.getBitrateExponentialFactor()
            }.average().toFloat()
        }
    }

    private inline fun forEachClient(action: (ServerClient) -> Unit) {
        synchronized(clients) { clients.forEach(action) }
    }

    override fun onClientConnected(client: ServerClient) {
        onMainThreadHandler { clientListener?.onClientConnected(client) }
    }

    override fun onClientDisconnected(client: ServerClient) {
        val removed = synchronized(clients) {
            client.stopClient()
            clients.remove(client)
        }
        // Called from both the read loop and the sender; report each viewer once.
        if (removed) onMainThreadHandler { clientListener?.onClientDisconnected(client) }
    }

    override fun onClientNewBitrate(bitrate: Long, client: ServerClient) {
        onMainThreadHandler { clientListener?.onClientNewBitrate(bitrate, client) }
    }

    override fun onClientStreamingStats(report: StreamingStatsReport, client: ServerClient) {
        onMainThreadHandler { clientListener?.onClientStreamingStats(report, client) }
    }

    private companion object {
        const val TAG = "RtspServer"

        // Time for the encoder's first SPS/PPS. Upstream waited 5 s, which a slow camera start
        // (old phones, the emulator's software encoder) can miss; see lessons L-017.
        const val VIDEO_INFO_TIMEOUT_MS = 20_000L
    }
}
