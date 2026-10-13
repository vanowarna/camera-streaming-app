package io.github.vanowarna.afterlens.core.common

/** Removes secrets from text before it is logged or exported (doc 07 §2 T11, doc 11 §5). */
object Redactor {
    const val MASK = "***"

    // rtsp://user:secret@host → rtsp://user:***@host (any URL scheme).
    private val urlCredentials = Regex("""([A-Za-z][A-Za-z0-9+.-]*://[^\s:/@]+):[^\s@/]+@""")

    // Authorization: Basic xxx / Digest username="..", response=".." → whole value masked.
    private val authorizationHeader = Regex("""(?i)((?:proxy-)?authorization:\s*)[^\r\n]+""")

    // password=xxx, "password":"xxx", pass: xxx, pwd=xxx
    private val passwordField =
        Regex("""(?i)("?(?:password|passwd|pass|pwd)"?\s*[:=]\s*"?)([^"\s,;&}]+)""")

    fun redact(text: String): String = text
        .replace(urlCredentials, "$1:$MASK@")
        .replace(authorizationHeader, "$1$MASK")
        .replace(passwordField, "$1$MASK")
}
