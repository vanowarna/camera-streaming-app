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

import com.pedro.common.AudioCodec
import com.pedro.common.VideoCodec
import com.pedro.rtsp.rtsp.Protocol
import com.pedro.rtsp.rtsp.commands.Command
import com.pedro.rtsp.rtsp.commands.CommandParser
import com.pedro.rtsp.rtsp.commands.CommandsManager
import com.pedro.rtsp.rtsp.commands.Method
import com.pedro.rtsp.rtsp.commands.SdpBody
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.security.AuthResult
import io.github.vanowarna.afterlens.core.security.RtspRequestReader
import java.security.SecureRandom
import java.util.regex.Pattern

/**
 * Builds the server's RTSP responses. Changes from the original (see README.md here):
 * Digest authentication before any request but OPTIONS is served (instead of Basic on DESCRIBE
 * only), a login that holds for the rest of the TCP connection, a login throttle, one random
 * session ID per viewer, GET_PARAMETER keep-alives, and size-limited request parsing.
 */
internal class ServerCommandManager(private val security: ServerSecurity) : CommandsManager() {

    private var serverIp: String = ""
    private val urlServer: String
        get() = if (serverIp.contains(":")) "[$serverIp]" else serverIp
    private var serverPort: Int = 0
    private val parser = CommandParser()

    /** Random per viewer; the original used one fixed ID for everybody. */
    val sessionId: String = ByteArray(8).also { SecureRandom().nextBytes(it) }
        .joinToString("") { "%02x".format(it) }

    /**
     * Set after the first accepted login on this connection. Later requests on the same TCP
     * connection (SETUP, PLAY, keep-alives hours later) need no new nonce.
     */
    private var authenticated = false

    val audioPorts = arrayOf<Int?>(null, null)
    val videoPorts = arrayOf<Int?>(null, null)

    fun setServerInfo(serverIp: String, serverPort: Int) {
        this.serverIp = serverIp
        this.serverPort = serverPort
    }

    /** Reads the next request; null when the viewer closed the connection. */
    fun readRequest(reader: RtspRequestReader): Command? =
        reader.readRequest()?.let { parser.parseCommand(it) }

    fun createResponse(method: Method, request: String, cSeq: Int, clientIp: String): String {
        if (method != Method.OPTIONS) {
            checkAccess(request, cSeq, clientIp)?.let { return it }
        }
        return when (method) {
            Method.OPTIONS -> createOptions(cSeq)

            Method.DESCRIBE -> if (pathMatches(request)) {
                createDescribe(cSeq, clientIp)
            } else {
                createError(404, cSeq)
            }

            Method.SETUP -> {
                val track = getTrack(request)
                if (track != null) {
                    protocol = getProtocol(request, track)
                    when (protocol) {
                        Protocol.TCP -> createSetup(cSeq, track, clientIp)

                        Protocol.UDP -> if (loadPorts(request, track)) {
                            createSetup(cSeq, track, clientIp)
                        } else {
                            createError(500, cSeq)
                        }
                    }
                } else {
                    createError(500, cSeq)
                }
            }

            Method.PLAY -> createPlay(cSeq)

            Method.PAUSE -> createPause(cSeq)

            Method.TEARDOWN -> createTeardown(cSeq)

            Method.GET_PARAMETER -> createPause(cSeq)

            else -> createError(400, cSeq)
        }
    }

    /** Null if the request may proceed, else the error response to send. */
    private fun checkAccess(request: String, cSeq: Int, clientIp: String): String? {
        val authenticator = security.authenticator ?: return null
        if (authenticated) return null
        if (!security.throttle.isAllowed(clientIp)) {
            Logger.w(TAG, "Refusing $clientIp: too many wrong passwords")
            return createError(403, cSeq)
        }
        val requestMethod = request.substringBefore(' ').trim()
        return when (authenticator.check(requestMethod, header(request, "Authorization"))) {
            AuthResult.OK -> {
                security.throttle.onSuccess(clientIp)
                authenticated = true
                null
            }

            AuthResult.MISSING -> createUnauthorized(cSeq, stale = false)

            AuthResult.STALE -> createUnauthorized(cSeq, stale = true)

            AuthResult.INVALID -> {
                Logger.w(TAG, "Wrong login from $clientIp")
                security.throttle.onFailure(clientIp)
                createUnauthorized(cSeq, stale = false)
            }
        }
    }

    /** `DESCRIBE rtsp://host:port/live RTSP/1.0` → is `/live` our path? */
    private fun pathMatches(request: String): Boolean {
        val uri = request.lineSequence().firstOrNull()?.split(' ')?.getOrNull(1) ?: return false
        val path = uri.substringAfter("://", uri).substringAfter('/', "").trimEnd('/')
        return path == security.path.trim('/')
    }

    private fun header(request: String, name: String): String? = request.lineSequence()
        .firstOrNull { it.startsWith("$name:", ignoreCase = true) }
        ?.substringAfter(':')
        ?.trim()

    private fun getProtocol(request: String, track: Int): Protocol =
        if (request.contains("UDP", true) || loadPorts(request, track)) {
            Protocol.UDP
        } else {
            Protocol.TCP
        }

    private fun loadPorts(request: String, track: Int): Boolean {
        val ports = ArrayList<Int>()
        val portsMatcher = Pattern.compile(
            "client_port=(\\d+)(?:-(\\d+))?",
            Pattern.CASE_INSENSITIVE
        )
            .matcher(request)
        if (portsMatcher.find()) {
            portsMatcher.group(1)?.toIntOrNull()?.let { ports.add(it) }
            portsMatcher.group(2)?.toIntOrNull()?.let { ports.add(it) }
        }
        if (ports.size < 2) return false
        val target = if (track == rtpTracks.trackAudio) audioPorts else videoPorts
        target[0] = ports[0]
        target[1] = ports[1]
        return true
    }

    private fun getTrack(request: String): Int? {
        val trackMatcher = Pattern.compile("streamid=(\\d+)", Pattern.CASE_INSENSITIVE)
            .matcher(request)
        return if (trackMatcher.find()) trackMatcher.group(1)?.toIntOrNull() else null
    }

    private fun createStatus(code: Int): String = when (code) {
        200 -> "200 OK"
        400 -> "400 Bad Request"
        401 -> "401 Unauthorized"
        403 -> "403 Forbidden"
        404 -> "404 Not Found"
        503 -> "503 Service Unavailable"
        else -> "500 Internal Server Error"
    }

    fun createError(code: Int, cSeq: Int): String =
        "RTSP/1.0 ${createStatus(code)}\r\nServer: $SERVER_NAME\r\nCSeq: $cSeq\r\n\r\n"

    private fun createUnauthorized(cSeq: Int, stale: Boolean): String {
        val challenge = security.authenticator?.challenge(stale).orEmpty()
        return "RTSP/1.0 ${createStatus(401)}\r\nServer: $SERVER_NAME\r\nCSeq: $cSeq\r\n" +
            "WWW-Authenticate: $challenge\r\n\r\n"
    }

    private fun createHeader(cSeq: Int): String =
        "RTSP/1.0 ${createStatus(200)}\r\nServer: $SERVER_NAME\r\nCSeq: $cSeq\r\n"

    private fun createOptions(cSeq: Int): String =
        "${createHeader(cSeq)}Public: DESCRIBE,SETUP,TEARDOWN,PLAY,PAUSE,GET_PARAMETER\r\n\r\n"

    private fun createDescribe(cSeq: Int, clientIp: String): String {
        val body = createBody(clientIp)
        return "${createHeader(cSeq)}Content-Length: ${body.length}\r\n" +
            "Content-Base: rtsp://$urlServer:$serverPort/\r\n" +
            "Content-Type: application/sdp\r\n\r\n$body"
    }

    private fun createBody(clientIp: String): String {
        var audioBody = ""
        if (!audioDisabled) {
            audioBody = when (audioCodec) {
                AudioCodec.AAC -> SdpBody.createAacBody(
                    rtpTracks.trackAudio,
                    sampleRate,
                    isStereo,
                    false
                )

                AudioCodec.HE_AAC -> SdpBody.createAacBody(
                    rtpTracks.trackAudio,
                    sampleRate,
                    isStereo,
                    true
                )

                AudioCodec.G711 -> SdpBody.createG711Body(rtpTracks.trackAudio)

                AudioCodec.OPUS -> SdpBody.createOpusBody(
                    rtpTracks.trackAudio,
                    sampleRate,
                    isStereo
                )
            }
        }
        var videoBody = ""
        if (!videoDisabled) {
            val sps = this.sps
            val pps = this.pps
            val vps = this.vps
            videoBody = when (videoCodec) {
                VideoCodec.H264 -> {
                    requireNotNull(sps) { "sps can't be null with h264" }
                    requireNotNull(pps) { "pps can't be null with h264" }
                    SdpBody.createH264Body(rtpTracks.trackVideo, sps, pps)
                }

                VideoCodec.H265 -> {
                    requireNotNull(sps) { "sps can't be null with h265" }
                    requireNotNull(pps) { "pps can't be null with h265" }
                    requireNotNull(vps) { "vps can't be null with h265" }
                    SdpBody.createH265Body(rtpTracks.trackVideo, sps, pps, vps)
                }

                VideoCodec.VP8 -> SdpBody.createVp8Body(rtpTracks.trackVideo)

                VideoCodec.VP9 -> SdpBody.createVp9Body(rtpTracks.trackVideo)

                VideoCodec.AV1 -> {
                    requireNotNull(sps) { "header can't be null with av1" }
                    SdpBody.createAV1Body(rtpTracks.trackVideo, sps)
                }
            }
        }
        val ipVersion = if (serverIp.contains(":")) "IP6" else "IP4"
        return "v=0\r\no=- 0 0 IN $ipVersion $serverIp\r\ns=Afterlens\r\ni=N/A\r\n" +
            "c=IN $ipVersion $clientIp\r\nt=0 0\r\na=recvonly\r\n$videoBody$audioBody\r\n"
    }

    private fun createSetup(cSeq: Int, track: Int, clientIp: String): String {
        val protocolSetup = if (protocol == Protocol.UDP) {
            val clientPorts = if (track == rtpTracks.trackAudio) audioPorts else videoPorts
            val serverPorts = if (track ==
                rtpTracks.trackAudio
            ) {
                audioServerPorts
            } else {
                videoServerPorts
            }
            "UDP;unicast;destination=$clientIp;client_port=${clientPorts[0]}-${clientPorts[1]};" +
                "server_port=${serverPorts[0]}-${serverPorts[1]}"
        } else {
            "TCP;unicast;interleaved=" + (2 * track) + "-" + (2 * track + 1)
        }
        return "${createHeader(
            cSeq
        )}Content-Length: 0\r\nTransport: RTP/AVP/$protocolSetup;mode=play\r\n" +
            "Session: $sessionId;timeout=60\r\nCache-Control: no-cache\r\n\r\n"
    }

    private fun createPlay(cSeq: Int): String {
        var info = ""
        if (!videoDisabled) {
            info +=
                "url=rtsp://$urlServer:$serverPort/streamid=${rtpTracks.trackVideo};seq=1;rtptime=0"
        }
        if (!audioDisabled) {
            if (!videoDisabled) info += ","
            info +=
                "url=rtsp://$urlServer:$serverPort/streamid=${rtpTracks.trackAudio};seq=1;rtptime=0"
        }
        return "${createHeader(
            cSeq
        )}Content-Length: 0\r\nRTP-Info: $info\r\nSession: $sessionId\r\n\r\n"
    }

    private fun createPause(cSeq: Int): String = "${createHeader(cSeq)}Content-Length: 0\r\n\r\n"

    private fun createTeardown(cSeq: Int): String = "${createHeader(cSeq)}\r\n"

    private companion object {
        const val TAG = "RtspCommands"
        const val SERVER_NAME = "Afterlens"
    }
}
