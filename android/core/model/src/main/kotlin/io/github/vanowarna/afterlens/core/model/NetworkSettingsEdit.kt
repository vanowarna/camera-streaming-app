package io.github.vanowarna.afterlens.core.model

/** One editable value of Settings → Network (P9). */
enum class NetworkField { RTSP_PORT, HTTP_PORT, MAX_VIEWERS }

/** The outcome of typing a new value into one [NetworkField]. */
sealed interface NetworkEdit {
    /** The text is valid: save [settings]. */
    data class Valid(val settings: NetworkSettings) : NetworkEdit

    /** The text cannot be saved; show one message per problem (never empty). */
    data class Invalid(val problems: List<NetworkSettingsProblem>) : NetworkEdit
}

/** The current value of [field] as the editor shows it ("8554", "4"). */
fun NetworkSettings.text(field: NetworkField): String = when (field) {
    NetworkField.RTSP_PORT -> rtspPort.toString()
    NetworkField.HTTP_PORT -> httpPort.toString()
    NetworkField.MAX_VIEWERS -> maxViewers.toString()
}

/**
 * These settings with [field] set to the typed [text]. Text that is not a number, or a number out
 * of range, gives that field's range problem; a valid number can still clash with the other port
 * ([NetworkSettingsProblem.PORTS_EQUAL]).
 */
fun NetworkSettings.edit(field: NetworkField, text: String): NetworkEdit {
    val next = when (field) {
        NetworkField.RTSP_PORT -> NetworkSettings.parsePort(text)?.let { copy(rtspPort = it) }
            ?: return NetworkEdit.Invalid(listOf(NetworkSettingsProblem.RTSP_PORT_OUT_OF_RANGE))

        NetworkField.HTTP_PORT -> NetworkSettings.parsePort(text)?.let { copy(httpPort = it) }
            ?: return NetworkEdit.Invalid(listOf(NetworkSettingsProblem.HTTP_PORT_OUT_OF_RANGE))

        NetworkField.MAX_VIEWERS -> parseViewers(text)?.let { copy(maxViewers = it) }
            ?: return NetworkEdit.Invalid(listOf(NetworkSettingsProblem.VIEWERS_OUT_OF_RANGE))
    }
    val problems = next.validate()
    return if (problems.isEmpty()) NetworkEdit.Valid(next) else NetworkEdit.Invalid(problems)
}

/** A typed viewer limit ("4"), or null if it is not a whole number from 1 to MAX_VIEWERS. */
private fun parseViewers(text: String): Int? = text.trim()
    .takeIf { it.length in 1..2 && it.all { c -> c in '0'..'9' } }
    ?.toInt()
    ?.takeIf { it in 1..NetworkSettings.MAX_VIEWERS }
