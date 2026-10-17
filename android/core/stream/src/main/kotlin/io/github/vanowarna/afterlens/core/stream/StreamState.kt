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

    /** No encoded frames for a while although the stream is live (P6 watchdog). */
    ENC_STALLED,

    /** Audio is on but the microphone could not be opened (P7, F-09); another app may hold it. */
    MIC_UNAVAILABLE,
    UNKNOWN;

    /** Worth restarting automatically: the hardware or network may come back. */
    val isRecoverable: Boolean
        get() = this == CAM_UNAVAILABLE || this == SERVER_FAILED || this == ENC_STALLED ||
            this == NET_NO_INTERFACE || this == NET_PORT_IN_USE || this == MIC_UNAVAILABLE ||
            this == UNKNOWN
}

data class StreamError(val code: StreamErrorCode, val detail: String = "")

/** A connected viewer. */
data class ClientInfo(val address: String, val connectedAtMillis: Long)

/**
 * The stream state machine (doc 03 §5). Recovering is the P6 watchdog: a live stream that failed
 * is restarted with backoff until it works again or the user stops it.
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
        val fps: Int = 0,
        /** How many automatic restarts led to this session (0 = started by the user). */
        val recoveries: Int = 0
    ) : StreamState

    /** A live stream failed; the next restart is at [retryAtMillis]. */
    data class Recovering(
        val config: StreamConfig,
        val source: VideoSourceKind,
        val attempt: Int,
        val error: StreamError,
        val retryAtMillis: Long
    ) : StreamState

    data object Stopping : StreamState

    data class Error(val error: StreamError) : StreamState
}
