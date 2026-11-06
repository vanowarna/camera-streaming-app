package io.github.vanowarna.afterlens.core.model

/**
 * Names for mDNS / DNS-SD discovery (F-12, doc 04): the services are called
 * `Afterlens-<device name>`, for example "Afterlens-Kitchen" or "Afterlens-Pixel-7a".
 */
object MdnsNames {
    const val RTSP_SERVICE_TYPE = "_rtsp._tcp"
    const val HTTP_SERVICE_TYPE = "_http._tcp"
    private const val PREFIX = "Afterlens-"
    private const val FALLBACK = "Afterlens"

    /** DNS labels and DNS-SD instance names are at most 63 bytes (RFC 6763 §4.1.1). */
    const val MAX_LENGTH = 63

    /**
     * The service name for a phone called [deviceName] (the name set in Android's settings;
     * null or blank on some phones), falling back to [model]. Only ASCII letters, digits and
     * single hyphens are kept, so the name also works as a host name label.
     */
    fun serviceName(deviceName: String?, model: String?): String {
        val label = sanitize(deviceName).ifEmpty { sanitize(model) }
        if (label.isEmpty()) return FALLBACK
        return (PREFIX + label).take(MAX_LENGTH).trimEnd('-')
    }

    /** "Ana's Pixel 7a!" → "Anas-Pixel-7a". */
    fun sanitize(name: String?): String {
        if (name == null) return ""
        val kept = buildString {
            name.trim().forEach { c ->
                when {
                    c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' -> append(c)
                    c.isWhitespace() || c == '-' || c == '_' || c == '.' -> append('-')
                    // Apostrophes, emoji and other symbols are dropped ("Ana's" → "Anas").
                }
            }
        }
        return kept.replace(REPEATED_HYPHENS, "-").trim('-')
    }

    /** The TXT `path` value for the RTSP service, for example `/live`. */
    fun rtspTxtPath(path: String): String = "/" + path.trim('/')

    private val REPEATED_HYPHENS = Regex("-{2,}")
}
