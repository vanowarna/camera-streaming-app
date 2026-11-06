package io.github.vanowarna.afterlens.core.http

import io.github.vanowarna.afterlens.core.security.AuthThrottle
import io.github.vanowarna.afterlens.core.security.Credentials
import io.github.vanowarna.afterlens.core.security.DigestAuthenticator
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpServerTest {

    private class FakeSource(@Volatile var frame: ByteArray? = JPEG) : JpegSource {
        val demand = LinkedBlockingQueue<Boolean>()

        @Volatile
        var lastSize: Pair<Int, Int>? = null

        override fun latestJpeg(maxWidth: Int, maxHeight: Int): ByteArray? {
            lastSize = maxWidth to maxHeight
            return frame
        }

        override fun onDemandChanged(active: Boolean) {
            demand.put(active)
        }
    }

    private class Response(val status: Int, val headers: Map<String, String>, val body: ByteArray) {
        fun header(name: String): String? = headers[name.lowercase()]
    }

    private val credentials = Credentials("afterlens", "k7mq-x2pd-9fhw-3tna")
    private val source = FakeSource()
    private var now = 1_000_000L
    private val servers = mutableListOf<HttpServer>()
    private val sockets = mutableListOf<Socket>()

    @After
    fun tearDown() {
        sockets.forEach { runCatching { it.close() } }
        servers.forEach { it.stop() }
    }

    private fun server(
        authenticator: DigestAuthenticator? = DigestAuthenticator(credentials),
        throttle: AuthThrottle = AuthThrottle(),
        config: HttpServerConfig = HttpServerConfig(mjpegFps = 15),
        acceptConnection: (InetAddress) -> Boolean = { true },
        port: Int = 0
    ): HttpServer = HttpServer(
        port = port,
        source = source,
        authenticator = authenticator,
        throttle = throttle,
        acceptConnection = acceptConnection,
        config = config,
        bindAddress = InetAddress.getLoopbackAddress(),
        clock = { now }
    ).also {
        it.start()
        servers += it
    }

    private fun connect(server: HttpServer): Socket =
        Socket(InetAddress.getLoopbackAddress(), server.localPort).also {
            it.soTimeout = TIMEOUT_MS
            sockets += it
        }

    private fun open(
        server: HttpServer,
        path: String,
        extraHeaders: String = "",
        method: String = "GET"
    ): Socket {
        val socket = connect(server)
        socket.getOutputStream().write(
            "$method $path HTTP/1.1\r\nHost: test\r\n$extraHeaders\r\n".toByteArray(
                Charsets.ISO_8859_1
            )
        )
        return socket
    }

    /** Sends one request and reads the whole response (the server always closes). */
    private fun request(
        server: HttpServer,
        path: String,
        extraHeaders: String = "",
        method: String = "GET"
    ): Response {
        val input = open(server, path, extraHeaders, method).getInputStream()
        val (status, headers) = readHead(input)
        return Response(status, headers, input.readBytes())
    }

    private fun readHead(input: InputStream): Pair<Int, Map<String, String>> {
        val status = readLine(input).split(' ')[1].toInt()
        val headers = mutableMapOf<String, String>()
        while (true) {
            val line = readLine(input)
            if (line.isEmpty()) break
            headers[line.substringBefore(':').lowercase()] = line.substringAfter(':').trim()
        }
        return status to headers
    }

    private fun readLine(input: InputStream): String {
        val bytes = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) throw IOException("EOF")
            if (b == '\n'.code) break
            bytes.write(b)
        }
        return bytes.toString(Charsets.ISO_8859_1).removeSuffix("\r")
    }

    private fun digestHeader(
        challenge: String,
        path: String,
        password: String = credentials.password
    ): String {
        val nonce = Regex("nonce=\"([^\"]+)\"").find(challenge)!!.groupValues[1]
        val response = DigestAuthenticator.expectedResponse(
            credentials.username,
            DigestAuthenticator.DEFAULT_REALM,
            password,
            "GET",
            path,
            nonce,
            qop = "auth",
            nc = "00000001",
            cnonce = "abc123"
        )
        return "Authorization: Digest username=\"${credentials.username}\", " +
            "realm=\"${DigestAuthenticator.DEFAULT_REALM}\", nonce=\"$nonce\", uri=\"$path\", " +
            "qop=auth, nc=00000001, cnonce=\"abc123\", response=\"$response\", algorithm=MD5\r\n"
    }

    /** Like curl --digest: a first request for the challenge, then the real one. */
    private fun loggedIn(
        server: HttpServer,
        path: String,
        password: String = credentials.password
    ): Response {
        val challenge = request(server, path).header("WWW-Authenticate")!!
        return request(server, path, digestHeader(challenge, path, password))
    }

    @Test
    fun snapshotWithoutPasswordServesTheJpeg() {
        val response = request(server(authenticator = null), "/snapshot.jpg")
        assertEquals(200, response.status)
        assertEquals("image/jpeg", response.header("Content-Type"))
        assertEquals("no-store", response.header("Cache-Control"))
        assertNull("no CORS", response.header("Access-Control-Allow-Origin"))
        assertArrayEquals(JPEG, response.body)
        assertEquals(1280 to 720, source.lastSize)
    }

    @Test
    fun rejectsRequestWithoutCredentials() {
        val response = request(server(), "/snapshot.jpg")
        assertEquals(401, response.status)
        assertTrue(response.header("WWW-Authenticate")!!.startsWith("Digest realm=\"Afterlens\""))
        assertFalse(response.body.contentEquals(JPEG))
    }

    @Test
    fun acceptsDigestLogin() {
        val response = loggedIn(server(), "/snapshot.jpg")
        assertEquals(200, response.status)
        assertArrayEquals(JPEG, response.body)
    }

    @Test
    fun rejectsBasicAuth() {
        val basic = java.util.Base64.getEncoder()
            .encodeToString("${credentials.username}:${credentials.password}".toByteArray())
        val response = request(server(), "/snapshot.jpg", "Authorization: Basic $basic\r\n")
        assertEquals(401, response.status)
    }

    @Test
    fun loginForOneUrlDoesNotUnlockAnother() {
        val server = server()
        val challenge = request(server, "/snapshot.jpg").header("WWW-Authenticate")!!
        val response = request(server, "/mjpeg", digestHeader(challenge, "/snapshot.jpg"))
        assertEquals(401, response.status)
    }

    @Test
    fun throttledAddressGets403() {
        val server = server(
            throttle = AuthThrottle(
                clock = { now },
                maxFailures = 2,
                windowMillis = 60_000,
                blockMillis = 60_000
            )
        )
        assertEquals(401, loggedIn(server, "/snapshot.jpg", password = "wrong").status)
        assertEquals(401, loggedIn(server, "/snapshot.jpg", password = "wrong").status)
        // Blocked now, even with the right password.
        assertEquals(403, request(server, "/snapshot.jpg").status)
        now += 61_000
        assertEquals(200, loggedIn(server, "/snapshot.jpg").status)
    }

    @Test
    fun unknownPathIs404AndOtherMethodsAre405() {
        val server = server(authenticator = null)
        assertEquals(404, request(server, "/live").status)
        assertEquals(404, request(server, "/../etc/passwd").status)
        val post = request(server, "/snapshot.jpg", method = "POST")
        assertEquals(405, post.status)
        assertEquals("GET", post.header("Allow"))
        assertEquals(405, request(server, "/snapshot.jpg", method = "HEAD").status)
    }

    @Test
    fun snapshotsAreLimitedTo5PerSecondPerClient() {
        val server = server(authenticator = null)
        repeat(5) { assertEquals(200, request(server, "/snapshot.jpg").status) }
        assertEquals(429, request(server, "/snapshot.jpg").status)
        now += 1_000
        assertEquals(200, request(server, "/snapshot.jpg").status)
    }

    @Test
    fun noFrameYetIs503() {
        source.frame = null
        assertEquals(503, request(server(authenticator = null), "/snapshot.jpg").status)
    }

    @Test
    fun mjpegSendsMultipartFramesOnlyWhileWatched() {
        val server = server()
        val challenge = request(server, "/mjpeg").header("WWW-Authenticate")!!
        val input = open(server, "/mjpeg", digestHeader(challenge, "/mjpeg")).getInputStream()
        val (status, headers) = readHead(input)
        assertEquals(200, status)
        assertEquals(
            "multipart/x-mixed-replace; boundary=${HttpServer.BOUNDARY}",
            headers["content-type"]
        )
        assertEquals(true, source.demand.poll(TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS))
        repeat(2) { assertArrayEquals(JPEG, readPart(input)) }

        val client = server.clients.single()
        assertEquals("/mjpeg", client.path)
        assertEquals("127.0.0.1", client.address)
        assertEquals(now, client.connectedAtMillis)
        assertTrue(client.bytesSent > 2L * JPEG.size)

        assertTrue(server.disconnect(client.id))
        assertEquals(-1, drain(input))
        assertEquals(false, source.demand.poll(TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS))
        assertTrue(server.clients.isEmpty())
        assertFalse(server.disconnect(client.id))
    }

    @Test
    fun moreViewersThanTheLimitGet503() {
        val server =
            server(authenticator = null, config = HttpServerConfig(mjpegFps = 15, maxClients = 1))
        val input = open(server, "/mjpeg").getInputStream()
        assertEquals(200, readHead(input).first)
        assertArrayEquals(JPEG, readPart(input))
        assertEquals(503, request(server, "/snapshot.jpg").status)
    }

    @Test
    fun oversizedAndMalformedRequestsAreRefused() {
        val server = server(authenticator = null)
        assertEquals(431, request(server, "/" + "a".repeat(3_000)).status)
        val socket = connect(server)
        socket.getOutputStream().write("HELLO\r\n\r\n".toByteArray())
        assertEquals(400, readHead(socket.getInputStream()).first)
    }

    @Test
    fun slowRequestHeadIsDropped() {
        val server =
            server(authenticator = null, config = HttpServerConfig(headerTimeoutMillis = 300))
        val socket = connect(server)
        socket.getOutputStream().write("GET /snap".toByteArray())
        // The server closes the connection without waiting for the rest.
        assertEquals(-1, drain(socket.getInputStream()))
    }

    @Test
    fun connectionsFromRefusedInterfacesAreClosed() {
        val server = server(authenticator = null, acceptConnection = { false })
        val socket = open(server, "/snapshot.jpg")
        assertEquals(-1, drain(socket.getInputStream()))
    }

    @Test(expected = IOException::class)
    fun busyPortThrows() {
        val first = server(authenticator = null)
        server(authenticator = null, port = first.localPort)
    }

    /** Reads one multipart part and returns its body. */
    private fun readPart(input: InputStream): ByteArray {
        var line = readLine(input)
        while (line.isEmpty()) line = readLine(input)
        assertEquals("--${HttpServer.BOUNDARY}", line)
        val headers = mutableMapOf<String, String>()
        while (true) {
            val header = readLine(input)
            if (header.isEmpty()) break
            headers[header.substringBefore(':').lowercase()] = header.substringAfter(':').trim()
        }
        assertEquals("image/jpeg", headers["content-type"])
        val length = headers.getValue("content-length").toInt()
        val body = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(body, read, length - read)
            if (n == -1) throw IOException("EOF in part")
            read += n
        }
        return body
    }

    /** Reads until the server closes; returns -1 then (a read timeout throws instead). */
    private fun drain(input: InputStream): Int {
        val buffer = ByteArray(4_096)
        while (true) {
            val n = try {
                input.read(buffer)
            } catch (_: java.net.SocketException) {
                -1 // reset by the server's close
            }
            if (n == -1) return -1
        }
    }

    private companion object {
        const val TIMEOUT_MS = 5_000
        val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())
    }
}
