package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.StreamConfig

/** Where the video frames come from. */
enum class VideoSourceKind {
    /** Generated test pattern; used in CI and the debug menu (D-11). */
    SYNTHETIC,

    /** The phone camera. */
    CAMERA
}

/** Error codes from doc 03 §9. Shown in diagnostics and mapped to user messages in the UI. */
enum class StreamErrorCode {
    CONFIG_INVALID,
    CAM_UNAVAILABLE,
    ENC_UNSUPPORTED_CONFIG,
    NET_PORT_IN_USE,
    NET_NO_INTERFACE,
    SERVER_FAILED,
    UNKNOWN
}

data class StreamError(val code: StreamErrorCode, val detail: String = "")

/** A connected viewer. */
data class ClientInfo(val address: String, val connectedAtMillis: Long)

/**
 * The stream state machine (doc 03 §5). Degraded and Recovering arrive with the watchdog
 * and thermal ladder in Phase 6.
 */
sealed interface StreamState {
    data object Idle : StreamState

    data class Starting(val config: StreamConfig, val source: VideoSourceKind) : StreamState

    data class Live(
        val config: StreamConfig,
        val source: VideoSourceKind,
        val endpoints: List<String>,
        val clients: List<ClientInfo>,
        val startedAtMillis: Long,
        /** Encoder output frame rate over the last second; 0 until the first report. */
        val fps: Int = 0
    ) : StreamState

    data object Stopping : StreamState

    data class Error(val error: StreamError) : StreamState
}
