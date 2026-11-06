package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.model.ViewerInfo

/** Things the engine reports after it has started. */
sealed interface EngineEvent {
    data class ClientConnected(val address: String) : EngineEvent
    data class ClientDisconnected(val address: String) : EngineEvent
    data class Failed(val error: StreamError) : EngineEvent

    /** Frames the encoder produced in the last second. */
    data class Fps(val fps: Int) : EngineEvent
}

sealed interface StartResult {
    data class Started(val endpoints: List<String>) : StartResult
    data class Failed(val error: StreamError) : StartResult
}

/**
 * The capture → encode → serve pipeline behind one interface (ADR-0002). The Android
 * implementation (`RtspStreamEngine` in `:core:server`) wraps RootEncoder + RTSP-Server;
 * tests use a fake.
 *
 * Calls come only from [StreamController]'s single worker, never concurrently.
 */
interface StreamEngine {
    /** Starts streaming. May block (encoder and socket setup). Events go to [onEvent]. */
    fun start(
        config: StreamConfig,
        source: VideoSourceKind,
        onEvent: (EngineEvent) -> Unit
    ): StartResult

    /** Stops streaming and releases the camera, encoder and sockets. Safe to call twice. */
    fun stop()

    /**
     * Switches a running camera stream to the other camera. Returns the camera now in use, or
     * null if switching is not possible (not streaming, test pattern, or no such camera).
     */
    fun switchCamera(): CameraFacing?

    /**
     * Applies the Pro camera values (F-08) to the running camera, clamped to what it supports.
     * Must not block: the camera may still be opening, so the engine applies them as soon as it
     * can. Engines without a camera ignore it.
     */
    fun applyControls(settings: CameraControlSettings) = Unit

    /**
     * The viewers watching right now (F-15 clients list). Unlike the other calls, this and
     * [disconnectViewer] may come from any thread (the Live screen polls it) and never block.
     */
    fun viewers(): List<ViewerInfo> = emptyList()

    /** Drops the viewer with this [ViewerInfo.id]; its socket closes within a second. */
    fun disconnectViewer(id: String) = Unit

    /**
     * Shows, changes or hides the text burned into the running stream (F-13) without a restart.
     * Must not block. Engines without a video pipeline ignore it.
     */
    fun applyOsd(settings: OsdSettings) = Unit

    /** The stream URLs for the current network addresses (they change when Wi-Fi changes). */
    fun currentEndpoints(config: StreamConfig): List<String>
}
