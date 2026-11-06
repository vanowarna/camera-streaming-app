package io.github.vanowarna.afterlens.core.http

import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.security.AuthResult
import io.github.vanowarna.afterlens.core.security.AuthThrottle
import io.github.vanowarna.afterlens.core.security.DigestAuthenticator
import io.github.vanowarna.afterlens.core.security.RequestTooLargeException
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/** One HTTP viewer, for the clients list (F-15). */
data class HttpClientInfo(
    val id: Long,
    /** The viewer's IP address. */
    val address: String,
    /** `/snapshot.jpg` or `/mjpeg`. */
    val path: String,
    val connectedAtMillis: Long,
    val bytesSent: Long
)

/** Output settings and limits of [HttpServer] (doc 02 F-10, F-11; doc 07). */
data class HttpServerConfig(
    /** MJPEG frame rate, clamped to [MIN_MJPEG_FPS]..[MAX_MJPEG_FPS]. */
    val mjpegFps: Int = DEFAULT_MJPEG_FPS,
    /** Largest JPEG size; frames are scaled down to fit (720p, F-11). */
    val maxWidth: Int = 1280,
    val maxHeight: Int = 720,
    /** Connections served at once; more get 503. */
    val maxClients: Int = 4,
    /** Snapshots per second per client address; more get 429. */
    val snapshotsPerSecond: Int = 5,
    /** Time a client has to send its request head. */
    val headerTimeoutMillis: Long = 10_000,
    /** Time one write may block (a viewer that stopped reading) before the connection drops. */
    val writeTimeoutMillis: Long = 10_000
) {
    companion object {
        const val MIN_MJPEG_FPS = 5
        const val MAX_MJPEG_FPS = 15
        const val DEFAULT_MJPEG_FPS = 10
    }
}

/**
 * The snapshot and MJPEG server (F-10, F-11, ADR-0005): `GET /snapshot.jpg` returns one JPEG and
 * `GET /mjpeg` a `multipart/x-mixed-replace` stream. Everything else gets 404, and methods other
 * than GET get 405.
 *
 * Plain blocking java.net sockets with one thread per connection: at most
 * [HttpServerConfig.maxClients] connections, and one request per connection (`Connection:
 * close`), so there is no keep-alive state to get wrong.
 *
 * Security (doc 07): the same Digest login and [AuthThrottle] as RTSP (wrong login → 401,
 * throttled address → 403); Basic auth is never accepted. [acceptConnection] refuses viewers
 * that arrive over mobile data or a VPN, as for RTSP. The request head is limited in size and
 * time, a stalled viewer is dropped after [HttpServerConfig.writeTimeoutMillis], responses carry
 * `Cache-Control: no-store` and no CORS headers.
 *
 * @param port the TCP port (8080 by default in the app; 0 picks a free one, for tests).
 * @param authenticator Digest login; null means no password (debug test pattern only).
 * @param bindAddress the address to listen on; null means every interface (filtered per
 *   connection by [acceptConnection]).
 * @param clock wall-clock time for the snapshot rate limit and [HttpClientInfo.connectedAtMillis].
 * @param onClientsChanged called (on a server thread) when [clients] changes.
 */
class HttpServer(
    private val port: Int,
    private val source: JpegSource,
    private val authenticator: DigestAuthenticator?,
    private val throttle: AuthThrottle,
    private val acceptConnection: (local: InetAddress) -> Boolean = { true },
    private val config: HttpServerConfig = HttpServerConfig(),
    private val bindAddress: InetAddress? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onClientsChanged: () -> Unit = {}
) {
    private class Connection(
        val id: Long,
        val socket: Socket,
        val address: String,
        val connectedAtMillis: Long
    ) {
        val out: OutputStream = BufferedOutputStream(socket.getOutputStream(), OUTPUT_BUFFER_BYTES)
        val bytesSent = AtomicLong()
        val closed = AtomicBoolean(false)

        /** Monotonic time (ms) after which the reaper closes the connection; 0 = none. */
        @Volatile
        var deadline = 0L

        /** Set once the request passed the login and is being served. */
        @Volatile
        var path: String? = null
    }

    @Volatile
    private var serverSocket: ServerSocket? = null
    private val connections = ConcurrentHashMap<Long, Connection>()
    private val nextId = AtomicLong(1)
    private val mjpegViewers = AtomicInteger()
    private val snapshotLimiter = RateLimiter(config.snapshotsPerSecond, clock)
    private val fps = config.mjpegFps.coerceIn(
        HttpServerConfig.MIN_MJPEG_FPS,
        HttpServerConfig.MAX_MJPEG_FPS
    )

    /** The port actually listened on (useful with port 0), or -1 when stopped. */
    val localPort: Int get() = serverSocket?.localPort ?: -1

    /** Viewers whose request passed the login and is being served, oldest first. */
    val clients: List<HttpClientInfo>
        get() = connections.values
            .mapNotNull { c ->
                c.path?.let {
                    HttpClientInfo(c.id, c.address, it, c.connectedAtMillis, c.bytesSent.get())
                }
            }
            .sortedBy { it.id }

    /**
     * Starts listening. Throws [IOException] (a `BindException`) when the port is in use; the
     * caller keeps RTSP running and reports `NET_PORT_IN_USE`.
     */
    @Throws(IOException::class)
    fun start() {
        check(serverSocket == null) { "Already started" }
        val socket = ServerSocket()
        try {
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(bindAddress, port), BACKLOG)
        } catch (e: IOException) {
            runCatching { socket.close() }
            throw e
        }
        serverSocket = socket
        thread(name = "http-accept", isDaemon = true) { acceptLoop(socket) }
        thread(name = "http-reaper", isDaemon = true) { reapLoop(socket) }
        Logger.i(TAG, "HTTP server listening on port ${socket.localPort}")
    }

    /** Stops listening and closes every connection. */
    fun stop() {
        val socket = serverSocket ?: return
        serverSocket = null
        runCatching { socket.close() }
        connections.values.forEach(::close)
        Logger.i(TAG, "HTTP server stopped")
    }

    /** Closes viewer [id]'s connection now. False if it is not connected. */
    fun disconnect(id: Long): Boolean {
        val connection = connections[id] ?: return false
        Logger.i(TAG, "Disconnecting HTTP viewer ${connection.address}")
        close(connection)
        return true
    }

    private fun acceptLoop(server: ServerSocket) {
        while (!server.isClosed) {
            val socket = try {
                server.accept()
            } catch (_: IOException) {
                break // stop() closed the server socket
            }
            runCatching { onAccepted(socket) }.onFailure {
                Logger.w(TAG, "Accept error", it)
                runCatching { socket.close() }
            }
        }
    }

    private fun onAccepted(socket: Socket) {
        val address = socket.inetAddress.hostAddress ?: "?"
        if (!acceptConnection(socket.localAddress)) {
            Logger.w(TAG, "Refused $address: arrived over mobile data or a VPN")
            socket.close()
            return
        }
        if (connections.size >= config.maxClients) {
            Logger.w(TAG, "Refused $address: ${config.maxClients} HTTP connections already")
            socket.soTimeout = LINGER_MS.toInt()
            runCatching { socket.getOutputStream().write(simpleResponse(503, "Too many viewers")) }
            lingerClose(socket)
            return
        }
        val connection = Connection(nextId.getAndIncrement(), socket, address, clock())
        connection.deadline = monotonicMillis() + config.headerTimeoutMillis
        connections[connection.id] = connection
        thread(name = "http-client-${connection.id}", isDaemon = true) { serve(connection) }
    }

    private fun serve(connection: Connection) {
        var answered = false
        try {
            val socket = connection.socket
            socket.soTimeout = config.headerTimeoutMillis.toInt()
            socket.tcpNoDelay = true
            val reader = HttpRequestReader(BufferedInputStream(socket.getInputStream()))
            val request = try {
                reader.readRequest()
            } catch (_: RequestTooLargeException) {
                send(connection, simpleResponse(431, "Request too large"))
                answered = true
                return
            } catch (_: MalformedRequestException) {
                send(connection, simpleResponse(400, "Bad request"))
                answered = true
                return
            } ?: return
            connection.deadline = 0
            handle(connection, request)
            answered = true
        } catch (_: IOException) {
            // The viewer left, timed out or was disconnected: nothing to answer.
        } catch (e: RuntimeException) {
            Logger.w(TAG, "HTTP client error", e)
        } finally {
            close(connection, graceful = answered)
        }
    }

    private fun handle(connection: Connection, request: HttpRequest) {
        if (!loginAccepted(connection, request)) return
        if (request.method != "GET") {
            send(connection, simpleResponse(405, "Only GET is supported", "Allow: GET"))
            return
        }
        when (request.path) {
            SNAPSHOT_PATH -> serveSnapshot(connection)
            MJPEG_PATH -> serveMjpeg(connection)
            else -> send(connection, simpleResponse(404, "Not found"))
        }
    }

    /** Checks the Digest login; answers 401/403 itself and returns false when it fails. */
    private fun loginAccepted(connection: Connection, request: HttpRequest): Boolean {
        val auth = authenticator ?: return true
        val address = connection.address
        if (!throttle.isAllowed(address)) {
            Logger.w(TAG, "Refusing $address: too many wrong passwords")
            send(connection, simpleResponse(403, "Too many wrong passwords, try again later"))
            return false
        }
        val stale = when (
            auth.check(
                request.method,
                request.header("Authorization"),
                request.target
            )
        ) {
            AuthResult.OK -> {
                throttle.onSuccess(address)
                return true
            }

            AuthResult.MISSING -> false

            AuthResult.STALE -> true

            AuthResult.INVALID -> {
                Logger.w(TAG, "Wrong HTTP login from $address")
                throttle.onFailure(address)
                false
            }
        }
        val challenge = "WWW-Authenticate: ${auth.challenge(stale)}"
        send(connection, simpleResponse(401, "Login required", challenge))
        return false
    }

    private fun serveSnapshot(connection: Connection) {
        if (!snapshotLimiter.tryAcquire(connection.address)) {
            send(connection, simpleResponse(429, "Too many snapshots", "Retry-After: 1"))
            return
        }
        markServing(connection, SNAPSHOT_PATH)
        val jpeg = source.latestJpeg(config.maxWidth, config.maxHeight)
        if (jpeg == null) {
            send(connection, simpleResponse(503, "No frame yet", "Retry-After: 1"))
            return
        }
        val head = responseHead(
            200,
            listOf("Content-Type: image/jpeg", "Content-Length: ${jpeg.size}")
        )
        send(connection, head, jpeg)
    }

    private fun serveMjpeg(connection: Connection) {
        markServing(connection, MJPEG_PATH)
        if (mjpegViewers.incrementAndGet() == 1) source.onDemandChanged(true)
        try {
            val head = responseHead(
                200,
                listOf(
                    "Content-Type: multipart/x-mixed-replace; boundary=$BOUNDARY",
                    "Pragma: no-cache"
                )
            )
            send(connection, head)
            val intervalNanos = NANOS_PER_SECOND / fps
            var next = System.nanoTime()
            while (!connection.closed.get()) {
                val jpeg = source.latestJpeg(config.maxWidth, config.maxHeight)
                if (jpeg != null) {
                    val partHead = "--$BOUNDARY\r\nContent-Type: image/jpeg\r\n" +
                        "Content-Length: ${jpeg.size}\r\n\r\n"
                    send(connection, partHead.toByteArray(Charsets.ISO_8859_1), jpeg, CRLF)
                }
                next += intervalNanos
                val waitNanos = next - System.nanoTime()
                if (waitNanos > 0) {
                    Thread.sleep(waitNanos / NANOS_PER_MILLI, (waitNanos % NANOS_PER_MILLI).toInt())
                } else {
                    next = System.nanoTime() // fell behind (slow capture): don't burst to catch up
                }
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            if (mjpegViewers.decrementAndGet() == 0) source.onDemandChanged(false)
        }
    }

    private fun markServing(connection: Connection, path: String) {
        connection.path = path
        Logger.i(TAG, "HTTP viewer ${connection.address} on $path")
        onClientsChanged()
    }

    /** Writes and flushes [parts]; the reaper closes the connection if this blocks too long. */
    private fun send(connection: Connection, vararg parts: ByteArray) {
        connection.deadline = monotonicMillis() + config.writeTimeoutMillis
        try {
            parts.forEach {
                connection.out.write(it)
                connection.bytesSent.addAndGet(it.size.toLong())
            }
            connection.out.flush()
        } finally {
            connection.deadline = 0
        }
    }

    /**
     * Closes [connection] once. [graceful] (after a complete response) first lets the viewer read
     * it: closing a socket with unread request bytes makes TCP send a reset, which can destroy
     * the response before the viewer reads it (an oversized request, a body we ignore).
     */
    private fun close(connection: Connection, graceful: Boolean = false) {
        if (!connection.closed.compareAndSet(false, true)) return
        connections.remove(connection.id)
        if (connection.path != null) onClientsChanged()
        if (graceful) lingerClose(connection.socket) else runCatching { connection.socket.close() }
    }

    /** Closes connections that are too slow to send their request or to take our data. */
    private fun reapLoop(server: ServerSocket) {
        val interval = (config.headerTimeoutMillis / 2).coerceIn(1, MAX_REAP_INTERVAL_MS)
        while (!server.isClosed) {
            try {
                Thread.sleep(interval)
            } catch (_: InterruptedException) {
                return
            }
            val now = monotonicMillis()
            connections.values.forEach { connection ->
                val deadline = connection.deadline
                if (deadline != 0L && now > deadline) {
                    Logger.w(TAG, "Dropping slow HTTP client ${connection.address}")
                    close(connection)
                }
            }
        }
    }

    private fun responseHead(code: Int, headers: List<String>): ByteArray {
        val text = StringBuilder("HTTP/1.1 $code ${reason(code)}\r\n")
        (COMMON_HEADERS + headers).forEach { text.append(it).append("\r\n") }
        text.append("\r\n")
        return text.toString().toByteArray(Charsets.ISO_8859_1)
    }

    private fun simpleResponse(code: Int, message: String, vararg headers: String): ByteArray {
        val body = "$message\n".toByteArray(Charsets.UTF_8)
        val head = responseHead(
            code,
            headers.toList() + listOf(
                "Content-Type: text/plain; charset=utf-8",
                "Content-Length: ${body.size}"
            )
        )
        return head + body
    }

    /** At most [perSecond] events per key in any one-second window. */
    private class RateLimiter(private val perSecond: Int, private val clock: () -> Long) {
        private val windows = LinkedHashMap<String, ArrayDeque<Long>>()

        @Synchronized
        fun tryAcquire(key: String): Boolean {
            val now = clock()
            val times = windows.getOrPut(key) {
                if (windows.size >= MAX_TRACKED_ADDRESSES) windows.remove(windows.keys.first())
                ArrayDeque()
            }
            while (times.isNotEmpty() &&
                now - times.first() >= MILLIS_PER_SECOND
            ) {
                times.removeFirst()
            }
            if (times.size >= perSecond) return false
            times.addLast(now)
            return true
        }
    }

    companion object {
        const val SNAPSHOT_PATH = "/snapshot.jpg"
        const val MJPEG_PATH = "/mjpeg"

        /** The MJPEG part separator (`--afterlensframe` on the wire). */
        const val BOUNDARY = "afterlensframe"

        private const val TAG = "HttpServer"
        private const val BACKLOG = 16
        private const val OUTPUT_BUFFER_BYTES = 16 * 1024
        private const val LINGER_MS = 200L
        private const val LINGER_BUFFER_BYTES = 1_024
        private const val MAX_LINGER_BYTES = 16 * 1024
        private const val MAX_REAP_INTERVAL_MS = 500L
        private const val MAX_TRACKED_ADDRESSES = 256
        private const val MILLIS_PER_SECOND = 1_000L
        private const val NANOS_PER_MILLI = 1_000_000L
        private const val NANOS_PER_SECOND = 1_000_000_000L
        private val CRLF = "\r\n".toByteArray(Charsets.ISO_8859_1)
        private val COMMON_HEADERS = listOf(
            "Server: Afterlens",
            "Cache-Control: no-store",
            "Connection: close",
            "X-Content-Type-Options: nosniff"
        )

        private fun monotonicMillis(): Long = System.nanoTime() / NANOS_PER_MILLI

        /**
         * Sends FIN, then discards what the viewer still sends for at most [LINGER_MS] /
         * [MAX_LINGER_BYTES] before closing, so the close doesn't reset the connection.
         */
        private fun lingerClose(socket: Socket) {
            runCatching {
                socket.shutdownOutput()
                socket.soTimeout = LINGER_MS.toInt()
                val input = socket.getInputStream()
                val buffer = ByteArray(LINGER_BUFFER_BYTES)
                val end = monotonicMillis() + LINGER_MS
                var total = 0
                while (total < MAX_LINGER_BYTES && monotonicMillis() < end) {
                    val n = input.read(buffer)
                    if (n == -1) break
                    total += n
                }
            }
            runCatching { socket.close() }
        }

        private fun reason(code: Int): String = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            429 -> "Too Many Requests"
            431 -> "Request Header Fields Too Large"
            503 -> "Service Unavailable"
            else -> "Error"
        }
    }
}
