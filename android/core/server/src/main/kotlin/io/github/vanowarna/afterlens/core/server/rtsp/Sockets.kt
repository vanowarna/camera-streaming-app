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
import com.pedro.common.frame.MediaFrame
import com.pedro.common.isKeyframe
import com.pedro.common.socket.base.TcpStreamSocket
import com.pedro.common.socket.java.TcpStreamSocketJavaBase
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

/** An accepted viewer connection. */
internal class ClientSocket(
    val host: String,
    val localAddress: InetAddress,
    val socket: TcpStreamSocket,
    val raw: Socket
)

/** Plain java.net server socket (the Ktor variant of the original is dropped). */
internal class StreamServerSocket {
    private var server: ServerSocket? = null

    fun create(port: Int) {
        server = ServerSocket(port)
    }

    fun accept(): ClientSocket {
        val socket = server?.accept() ?: throw IllegalStateException("Server not available")
        return ClientSocket(
            host = socket.inetAddress.hostAddress ?: "0.0.0.0",
            localAddress = socket.localAddress,
            socket = TcpStreamClientSocketJava(socket),
            raw = socket
        )
    }

    fun close() {
        runCatching { server?.close() }
        server = null
    }
}

internal class TcpStreamClientSocketJava(private val socket: Socket) : TcpStreamSocketJavaBase() {
    override fun onConnectSocket(timeout: Long): Socket = socket
}

internal fun MediaCodec.BufferInfo.toMediaFrameInfo(startTs: Long) =
    MediaFrame.Info(offset, size, presentationTimeUs - startTs, isKeyframe())
