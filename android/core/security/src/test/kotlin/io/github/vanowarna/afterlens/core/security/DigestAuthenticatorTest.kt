package io.github.vanowarna.afterlens.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DigestAuthenticatorTest {

    private val credentials = Credentials("afterlens", "k7mq-x2pd-9fhw-3tna")
    private var now = 1_000_000L
    private val auth = DigestAuthenticator(credentials, clock = { now })
    private val uri = "rtsp://192.168.1.50:8554/live"

    private fun nonceFrom(challenge: String): String =
        DigestAuthenticator.parseParams(challenge.removePrefix("Digest "))["nonce"]!!

    private fun header(
        nonce: String,
        password: String = credentials.password,
        username: String = credentials.username,
        method: String = "DESCRIBE",
        realm: String = auth.realm
    ): String {
        val response = DigestAuthenticator.expectedResponse(
            username,
            realm,
            password,
            method,
            uri,
            nonce
        )
        return "Digest username=\"$username\", realm=\"$realm\", nonce=\"$nonce\", " +
            "uri=\"$uri\", response=\"$response\""
    }

    @Test
    fun matchesTheRfc2617Example() {
        val response = DigestAuthenticator.expectedResponse(
            username = "Mufasa",
            realm = "testrealm@host.com",
            password = "Circle Of Life",
            method = "GET",
            uri = "/dir/index.html",
            nonce = "dcd98b7102dd2f0e8b11d0f600bfb0c093",
            qop = "auth",
            nc = "00000001",
            cnonce = "0a4f113b"
        )
        assertEquals("6629fae49393a05397450978507c4ef1", response)
    }

    @Test
    fun acceptsTheRightPassword() {
        val nonce = nonceFrom(auth.challenge())
        assertEquals(AuthResult.OK, auth.check("DESCRIBE", header(nonce)))
    }

    @Test
    fun acceptsQopAuthLikeFfmpeg() {
        val nonce = nonceFrom(auth.challenge())
        val response = DigestAuthenticator.expectedResponse(
            credentials.username,
            auth.realm,
            credentials.password,
            "SETUP",
            uri,
            nonce,
            qop = "auth",
            nc = "00000001",
            cnonce = "abc123"
        )
        val header = "Digest username=\"afterlens\", realm=\"Afterlens\", nonce=\"$nonce\", " +
            "uri=\"$uri\", response=\"$response\", algorithm=MD5, qop=auth, nc=00000001, " +
            "cnonce=\"abc123\""
        assertEquals(AuthResult.OK, auth.check("SETUP", header))
    }

    @Test
    fun rejectsWrongPasswordUserRealmAndMethod() {
        val nonce = nonceFrom(auth.challenge())
        assertEquals(AuthResult.INVALID, auth.check("DESCRIBE", header(nonce, password = "nope")))
        assertEquals(AuthResult.INVALID, auth.check("DESCRIBE", header(nonce, username = "admin")))
        assertEquals(AuthResult.INVALID, auth.check("DESCRIBE", header(nonce, realm = "Other")))
        // A response computed for DESCRIBE must not unlock PLAY.
        assertEquals(AuthResult.INVALID, auth.check("PLAY", header(nonce)))
    }

    @Test
    fun missingOrBasicHeaderAsksForDigest() {
        assertEquals(AuthResult.MISSING, auth.check("DESCRIBE", null))
        assertEquals(
            AuthResult.MISSING,
            auth.check("DESCRIBE", "Basic YWZ0ZXJsZW5zOmstN21x")
        )
        assertTrue(auth.challenge().startsWith("Digest realm=\"Afterlens\", nonce=\""))
    }

    @Test
    fun malformedHeaderIsInvalid() {
        assertEquals(AuthResult.INVALID, auth.check("DESCRIBE", "Digest username=\"afterlens\""))
    }

    @Test
    fun expiredNonceIsStale() {
        val nonce = nonceFrom(auth.challenge())
        now += DigestAuthenticator.DEFAULT_NONCE_LIFETIME_MILLIS + 1
        assertEquals(AuthResult.STALE, auth.check("DESCRIBE", header(nonce)))
        assertTrue(auth.challenge(stale = true).endsWith("stale=TRUE"))
    }

    @Test
    fun nonceFromAnotherServerInstanceIsStaleNotOk() {
        val other = DigestAuthenticator(credentials, clock = { now })
        val foreignNonce = nonceFrom(other.challenge())
        assertEquals(AuthResult.STALE, auth.check("DESCRIBE", header(foreignNonce)))
        assertEquals(AuthResult.STALE, auth.check("DESCRIBE", header("forged-nonce")))
    }

    @Test
    fun parsesQuotedValuesWithCommas() {
        val params = DigestAuthenticator.parseParams(
            "username=\"a,b\", realm=\"R\", nc=00000001, qop=auth"
        )
        assertEquals("a,b", params["username"])
        assertEquals("00000001", params["nc"])
        assertEquals("auth", params["qop"])
    }
}
