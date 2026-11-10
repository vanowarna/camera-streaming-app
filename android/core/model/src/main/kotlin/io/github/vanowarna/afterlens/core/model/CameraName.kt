package io.github.vanowarna.afterlens.core.model

/**
 * The camera's name (Settings → Name, P9), for example "Kitchen". It is the Live screen title,
 * the notification title, the mDNS name (`Afterlens-Kitchen`, through [MdnsNames]) and the
 * default name in the on-screen text. Until the user picks one it is the phone's name.
 */
object CameraName {
    /** Same limit as the on-screen text, so the whole name always fits there. */
    const val MAX_LENGTH = OsdSettings.MAX_NAME_LENGTH

    private const val FALLBACK = "Afterlens"
    private val WHITESPACE = Regex("\\s+")

    /** A typed name, tidied: control characters removed, trimmed, inner spaces collapsed. */
    fun normalize(input: String?): String = input.orEmpty()
        .filterNot { it.isISOControl() }
        .trim()
        .replace(WHITESPACE, " ")
        .take(MAX_LENGTH)
        .trimEnd()

    /**
     * The name to use: the [saved] one if it is not blank, else the phone's [deviceName]
     * (Settings → About phone), else its [model], else "Afterlens".
     */
    fun effective(saved: String?, deviceName: String?, model: String?): String =
        listOf(saved, deviceName, model)
            .map(::normalize)
            .firstOrNull { it.isNotEmpty() } ?: FALLBACK
}
