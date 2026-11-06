package io.github.vanowarna.afterlens.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** The outcome of checking one RTSP request's Authorization header. */
enum class AuthResult {
    OK,

    /** No Digest header: answer 401 with a challenge (normal for a client's first request). */
    MISSING,

    /** Wrong user, password or realm, or a malformed header. Counts as a failed attempt. */
    INVALID,

    /** Correct password but an expired or unknown nonce: answer 401 with `stale=true`. */
    STALE
}

/**
 * HTTP Digest authentication (RFC 2617 / RFC 7616, MD5) for RTSP, as VLC, ffmpeg and NVRs speak
 * it (doc 07 §3). Basic auth is never accepted: it sends the password in clear text.
 *
 * Nonces are stateless: `<timestamp>-<HMAC(timestamp)>` with a per-instance random key, so the
 * server keeps no per-client state, and a nonce can't be forged or used after
 * [nonceLifetimeMillis].
 */
class DigestAuthenticator(
    private val credentials: Credentials,
    val realm: String = DEFAULT_REALM,
    private val clock: () -> Long = System::currentTimeMillis,
    private val nonceLifetimeMillis: Long = DEFAULT_NONCE_LIFETIME_MILLIS,
    random: SecureRandom = SecureRandom()
) {
    private val nonceKey = ByteArray(KEY_BYTES).also(random::nextBytes)

    /** The value of a `WWW-Authenticate` header for a 401 response. */
    fun challenge(stale: Boolean = false): String {
        val staleParam = if (stale) ", stale=TRUE" else ""
        return "Digest realm=\"$realm\", nonce=\"${newNonce()}\", algorithm=MD5$staleParam"
    }

    /**
     * Checks the `Authorization` header (null if absent) of a request with [method] (RTSP or
     * HTTP). With [requestUri] set (HTTP), the header's `uri` must name the requested resource,
     * so a login captured for one URL can't be replayed for another. RTSP leaves it null: its
     * clients send absolute or relative URIs inconsistently.
     */
    fun check(method: String, authorization: String?, requestUri: String? = null): AuthResult {
        if (authorization == null) return AuthResult.MISSING
        val trimmed = authorization.trim()
        if (!trimmed.startsWith("Digest ", ignoreCase = true)) return AuthResult.MISSING
        val params = parseParams(trimmed.substring("Digest ".length))
        val username = params["username"] ?: return AuthResult.INVALID
        val nonce = params["nonce"] ?: return AuthResult.INVALID
        val uri = params["uri"] ?: return AuthResult.INVALID
        val response = params["response"] ?: return AuthResult.INVALID
        if (params["realm"] != realm) return AuthResult.INVALID
        if (requestUri != null && uri != requestUri) return AuthResult.INVALID
        val algorithm = params["algorithm"]
        if (algorithm != null && !algorithm.equals("MD5", ignoreCase = true)) {
            return AuthResult.INVALID
        }

        val expected = expectedResponse(
            username = credentials.username,
            realm = realm,
            password = credentials.password,
            method = method,
            uri = uri,
            nonce = nonce,
            qop = params["qop"],
            nc = params["nc"],
            cnonce = params["cnonce"]
        ) ?: return AuthResult.INVALID
        val userOk = constantTimeEquals(username, credentials.username)
        val responseOk = constantTimeEquals(response.lowercase(), expected)
        if (!userOk || !responseOk) return AuthResult.INVALID
        // Right password, but a nonce that expired or came from before a restart: the client
        // retries with a fresh one without asking the user again.
        val nonceAge = nonceAge(nonce)
        return if (nonceAge == null || nonceAge > nonceLifetimeMillis) {
            AuthResult.STALE
        } else {
            AuthResult.OK
        }
    }

    private fun newNonce(): String {
        val timestamp = clock().toString(16)
        return "$timestamp-${hmac(timestamp)}"
    }

    /** Age in ms of a nonce this instance issued, or null if it is not one of ours. */
    private fun nonceAge(nonce: String): Long? {
        val dash = nonce.indexOf('-')
        if (dash <= 0) return null
        val timestamp = nonce.substring(0, dash)
        if (!constantTimeEquals(nonce.substring(dash + 1), hmac(timestamp))) return null
        val issuedAt = timestamp.toLongOrNull(16) ?: return null
        val age = clock() - issuedAt
        return if (age < 0) null else age
    }

    private fun hmac(text: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(nonceKey, "HmacSHA256"))
        return mac.doFinal(text.toByteArray()).toHex()
    }

    companion object {
        const val DEFAULT_REALM = "Afterlens"
        const val DEFAULT_NONCE_LIFETIME_MILLIS = 5 * 60_000L
        private const val KEY_BYTES = 32

        /**
         * The Digest `response` a client must send, or null for an unsupported `qop`
         * (only none and `auth` exist for RTSP).
         */
        fun expectedResponse(
            username: String,
            realm: String,
            password: String,
            method: String,
            uri: String,
            nonce: String,
            qop: String? = null,
            nc: String? = null,
            cnonce: String? = null
        ): String? {
            val ha1 = md5("$username:$realm:$password")
            val ha2 = md5("$method:$uri")
            return when {
                qop == null -> md5("$ha1:$nonce:$ha2")

                qop == "auth" && nc != null && cnonce != null ->
                    md5("$ha1:$nonce:$nc:$cnonce:$qop:$ha2")

                else -> null
            }
        }

        /** Parses `key="value", key=value` pairs; quoted values may contain commas. */
        internal fun parseParams(text: String): Map<String, String> {
            val result = mutableMapOf<String, String>()
            var i = 0
            while (i < text.length) {
                while (i < text.length && (text[i] == ',' || text[i].isWhitespace())) i++
                val eq = text.indexOf('=', i)
                if (eq < 0) break
                val key = text.substring(i, eq).trim().lowercase()
                i = eq + 1
                val value: String
                if (i < text.length && text[i] == '"') {
                    val end = text.indexOf('"', i + 1)
                    if (end < 0) break
                    value = text.substring(i + 1, end)
                    i = end + 1
                } else {
                    val end = text.indexOf(',', i).let { if (it < 0) text.length else it }
                    value = text.substring(i, end).trim()
                    i = end
                }
                if (key.isNotEmpty()) result[key] = value
            }
            return result
        }

        private fun md5(text: String): String =
            MessageDigest.getInstance("MD5").digest(text.toByteArray()).toHex()

        private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

        private fun constantTimeEquals(a: String, b: String): Boolean =
            MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
    }
}
