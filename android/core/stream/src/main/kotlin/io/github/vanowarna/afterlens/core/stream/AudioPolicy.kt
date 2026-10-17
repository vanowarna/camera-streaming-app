package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.StreamConfig

/** What START does about sound (doc 02 F-09). */
enum class AudioAtStart {
    /** Audio is off in the settings: a video-only stream, as before P7. */
    OFF,

    /** Audio is on and the microphone is allowed. */
    ON,

    /** Audio is on but not allowed yet: ask, then start with or without sound. */
    ASK,

    /** Audio is on but the microphone is blocked: start without sound and say so. */
    WITHOUT_AUDIO
}

/** Microphone audio rules shared by the app, the engine and the Live screen (F-09). */
object AudioPolicy {
    /** AAC-LC 48 kHz mono 64 kb/s (F-09). */
    const val SAMPLE_RATE_HZ = 48_000
    const val STEREO = false
    const val BITRATE_BPS = 64_000

    fun atStart(wanted: Boolean, granted: Boolean, canAsk: Boolean): AudioAtStart = when {
        !wanted -> AudioAtStart.OFF
        granted -> AudioAtStart.ON
        canAsk -> AudioAtStart.ASK
        else -> AudioAtStart.WITHOUT_AUDIO
    }

    /** True when the engine opens the microphone. The test pattern never has sound. */
    fun usesMicrophone(config: StreamConfig, source: VideoSourceKind): Boolean =
        config.audioEnabled && source == VideoSourceKind.CAMERA

    /**
     * True when the foreground service may claim the microphone type. Android throws if it is
     * claimed without the RECORD_AUDIO permission, so both must hold.
     */
    fun foregroundMicrophone(streamHasAudio: Boolean, granted: Boolean): Boolean =
        streamHasAudio && granted
}
