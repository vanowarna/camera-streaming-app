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

import com.pedro.common.socket.base.SocketType
import com.pedro.library.util.streamclient.StreamBaseClient

/** RootEncoder's view of the server. Logins are set through [ServerSecurity], not here. */
class RtspServerStreamClient(private val rtspServer: RtspServer) : StreamBaseClient() {

    fun setClientListener(clientListener: ClientListener?) {
        rtspServer.setClientListener(clientListener)
    }

    fun getNumClients(): Int = rtspServer.getNumClients()

    override fun setAuthorization(user: String?, password: String?): Unit =
        throw UnsupportedOperationException("Use ServerSecurity: Basic auth is not supported")

    override fun setBitrateExponentialFactor(factor: Float) =
        rtspServer.setBitrateExponentialFactor(factor)

    override fun setReTries(reTries: Int) = Unit

    override fun setSocketType(type: SocketType) = Unit

    override fun reTry(delay: Long, reason: String, backupUrl: String?): Boolean = false

    override fun hasCongestion(percentUsed: Float): Boolean = rtspServer.hasCongestion(percentUsed)

    override fun setLogs(enabled: Boolean) = rtspServer.setLogs(enabled)

    override fun setCheckServerAlive(enabled: Boolean) = Unit

    override fun setDelay(millis: Long) = Unit

    override fun resizeCache(newSize: Int) = rtspServer.resizeCache(newSize)

    override fun clearCache() = rtspServer.clearCache()

    override fun getBitrateExponentialFactor(): Float = rtspServer.getBitrateExponentialFactor()

    override fun getCacheSize(): Int = rtspServer.cacheSize

    override fun getItemsInCache(): Int = rtspServer.getItemsInCache()

    override fun getQueueBytesOut(): Long = rtspServer.queueBytesOut

    override fun getSentAudioFrames(): Long = rtspServer.sentAudioFrames

    override fun getSentVideoFrames(): Long = rtspServer.sentVideoFrames

    override fun getBytesSend(): Long = rtspServer.bytesSend

    override fun getDroppedAudioFrames(): Long = rtspServer.droppedAudioFrames

    override fun getDroppedVideoFrames(): Long = rtspServer.droppedVideoFrames

    override fun resetSentAudioFrames() = rtspServer.resetSentAudioFrames()

    override fun resetSentVideoFrames() = rtspServer.resetSentVideoFrames()

    override fun resetDroppedAudioFrames() = rtspServer.resetDroppedAudioFrames()

    override fun resetDroppedVideoFrames() = rtspServer.resetDroppedVideoFrames()

    override fun resetBytesSend() = rtspServer.resetBytesSend()

    override fun setOnlyAudio(onlyAudio: Boolean) = rtspServer.setOnlyAudio(onlyAudio)

    override fun setOnlyVideo(onlyVideo: Boolean) = rtspServer.setOnlyVideo(onlyVideo)

    override fun setSocketTimeout(timeout: Long) = rtspServer.setSocketTimeout(timeout)
}
