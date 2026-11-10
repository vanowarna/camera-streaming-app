package io.github.vanowarna.afterlens.core.model

/** The rows of the Diagnostics "Checks" list (P9), in display order. */
enum class HealthItem { CAMERA, ENCODER, NETWORK, PORTS, BATTERY, TEMPERATURE }

/** OK = fine, WARN = works but could be better, FAIL = streaming will not work. */
enum class HealthStatus { OK, WARN, FAIL }

/**
 * One Diagnostics check, for example CAMERA · OK · "back · up to 4K30". The screen shows its own
 * localized name for [item]; [detail] is ready to show.
 */
data class HealthCheck(val item: HealthItem, val status: HealthStatus, val detail: String)
