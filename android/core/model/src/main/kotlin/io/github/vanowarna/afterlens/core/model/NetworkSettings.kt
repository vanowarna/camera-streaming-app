package io.github.vanowarna.afterlens.core.model

/**
 * The user's server settings (Settings → Network, P9): the RTSP port, the browser (snapshot and
 * MJPEG) port and how many viewers may watch at once. They are saved and used from the next
 * START; a running stream keeps its ports.
 */
data class NetworkSettings(
    val rtspPort: Int = ServerConfig.DEFAULT_RTSP_PORT,
    val httpPort: Int = ServerConfig.DEFAULT_HTTP_PORT,
    val maxViewers: Int = ServerConfig.DEFAULT_MAX_CLIENTS
) {
    /** Every rule these settings break; empty means they can be saved. */
    fun validate(): List<NetworkSettingsProblem> = buildList {
        // Ports below 1024 need root on Android (same rule as ServerConfig).
        if (rtspPort !in MIN_PORT..MAX_PORT) add(NetworkSettingsProblem.RTSP_PORT_OUT_OF_RANGE)
        if (httpPort !in MIN_PORT..MAX_PORT) add(NetworkSettingsProblem.HTTP_PORT_OUT_OF_RANGE)
        if (rtspPort == httpPort) add(NetworkSettingsProblem.PORTS_EQUAL)
        if (maxViewers !in 1..MAX_VIEWERS) add(NetworkSettingsProblem.VIEWERS_OUT_OF_RANGE)
    }

    val isValid: Boolean get() = validate().isEmpty()

    /** The server part of a [StreamConfig] for these settings (the path stays `live`). */
    fun toServerConfig(base: ServerConfig = ServerConfig()): ServerConfig =
        base.copy(rtspPort = rtspPort, httpPort = httpPort, maxClients = maxViewers)

    companion object {
        const val MIN_PORT = 1024
        const val MAX_PORT = 65535

        /** The Settings stepper goes from 1 to 8 viewers (ServerConfig allows up to 10). */
        const val MAX_VIEWERS = 8

        /** A port typed by the user ("8554"), or null if it is not a number in range. */
        fun parsePort(text: String): Int? = text.trim()
            .takeIf { it.length in 1..MAX_PORT_DIGITS && it.all { c -> c in '0'..'9' } }
            ?.toInt()
            ?.takeIf { it in MIN_PORT..MAX_PORT }

        private const val MAX_PORT_DIGITS = 5
    }
}

/** Why [NetworkSettings] cannot be saved; the Settings screen shows one message for each. */
enum class NetworkSettingsProblem {
    RTSP_PORT_OUT_OF_RANGE,
    HTTP_PORT_OUT_OF_RANGE,
    PORTS_EQUAL,
    VIEWERS_OUT_OF_RANGE
}
