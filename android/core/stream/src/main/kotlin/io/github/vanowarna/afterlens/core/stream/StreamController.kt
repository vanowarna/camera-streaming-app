package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.CameraControlSettings
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.StreamConfig
import io.github.vanowarna.afterlens.core.model.VideoConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** How the watchdog restarts a failed live stream (P6-T01). */
data class RecoveryPolicy(
    /** Waits before each restart attempt; the last value repeats. */
    val backoffMillis: List<Long> = listOf(1_000, 2_000, 5_000, 10_000, 30_000),
    /** A stream that ran this long counts as healthy again: the backoff starts over. */
    val healthyAfterMillis: Long = 60_000,
    /** No encoder output for this long while live counts as a stall. */
    val stallAfterMillis: Long = 15_000,
    val checkEveryMillis: Long = 5_000
) {
    fun backoff(attempt: Int): Long =
        backoffMillis[(attempt - 1).coerceIn(0, backoffMillis.lastIndex)]
}

/**
 * Owns the stream state (doc 03 §4–5). All commands and engine events are queued and handled
 * one at a time on [worker], so only this class ever changes [state].
 *
 * When a live stream fails with a recoverable error (camera taken, server error, encoder stall),
 * the controller restarts it with backoff and keeps doing so until it works or the user stops it
 * (P6 watchdog). Failures while starting from Idle are shown to the user instead.
 *
 * @param worker a single-threaded dispatcher; [StreamEngine.start] may block on it.
 */
class StreamController(
    private val engine: StreamEngine,
    private val scope: CoroutineScope,
    private val worker: CoroutineDispatcher,
    private val clock: () -> Long = System::currentTimeMillis,
    private val recovery: RecoveryPolicy = RecoveryPolicy()
) {
    private val _state = MutableStateFlow<StreamState>(StreamState.Idle)
    val state: StateFlow<StreamState> = _state.asStateFlow()

    private val inbox = Channel<Message>(Channel.UNLIMITED)

    /** Bumped on every start and stop, so stale timers are ignored. */
    private var session = 0
    private var timer: Job? = null
    private var lastFrameAtMillis = 0L
    private var engineRun = 0

    /** The latest Pro camera values (F-08); re-applied after every start, restart and flip. */
    private var controls: CameraControlSettings? = null
    private var controlsWindow: Job? = null
    private var controlsPending = false

    init {
        scope.launch(worker) {
            for (message in inbox) handle(message)
        }
    }

    fun start(config: StreamConfig, source: VideoSourceKind) {
        inbox.trySend(Message.Start(config, source))
    }

    fun stop() {
        inbox.trySend(Message.Stop)
    }

    /** Re-reads the network addresses, for example after Wi-Fi reconnects. */
    fun refreshEndpoints() {
        inbox.trySend(Message.RefreshEndpoints)
    }

    /**
     * Restarts a live stream with [video] (for example a cooler setting when the phone is hot).
     * Viewers reconnect by themselves. Ignored unless live.
     */
    fun reconfigure(video: VideoConfig) {
        inbox.trySend(Message.Reconfigure(video))
    }

    /** Flips between the back and front camera while a camera stream is live. */
    fun switchCamera() {
        inbox.trySend(Message.SwitchCamera)
    }

    /**
     * Sets the Pro camera values (F-08). They reach a live camera stream at most
     * [CONTROLS_INTERVAL_MS] apart (doc 05 D-19: ≤ 30 Hz; the newest value always wins), and are
     * kept and applied again after every start, watchdog restart and camera flip.
     */
    fun applyControls(settings: CameraControlSettings) {
        inbox.trySend(Message.ApplyControls(settings))
    }

    /**
     * Changes the on-screen text (F-13) of a live stream at once; it is kept for watchdog
     * restarts. Ignored unless live: the next START reads the saved settings.
     */
    fun applyOsd(settings: OsdSettings) {
        inbox.trySend(Message.ApplyOsd(settings))
    }

    private fun handle(message: Message) {
        when (message) {
            is Message.Start -> onStart(message.config, message.source)
            Message.Stop -> onStop()
            Message.SwitchCamera -> onSwitchCamera()
            Message.RefreshEndpoints -> onRefreshEndpoints()
            is Message.Engine -> if (message.run == engineRun) onEngineEvent(message.event)
            is Message.Retry -> if (message.session == session) onRetry()
            is Message.Reconfigure -> onReconfigure(message.video)
            is Message.WatchdogCheck -> if (message.session == session) onWatchdogCheck()
            is Message.ApplyControls -> onApplyControls(message.settings)
            Message.ControlsWindowEnd -> onControlsWindowEnd()
            is Message.ApplyOsd -> onApplyOsd(message.settings)
        }
    }

    private fun onApplyControls(settings: CameraControlSettings) {
        controls = settings
        if (controlsWindow != null) {
            // Applied less than an interval ago: send the newest value when the window ends.
            controlsPending = true
            return
        }
        pushControls()
        controlsWindow = scope.launch(worker) {
            delay(CONTROLS_INTERVAL_MS)
            inbox.trySend(Message.ControlsWindowEnd)
        }
    }

    private fun onControlsWindowEnd() {
        controlsWindow = null
        if (controlsPending) {
            controlsPending = false
            controls?.let(::onApplyControls)
        }
    }

    /** Hands the latest Pro values to a live camera stream; otherwise they wait for the start. */
    private fun pushControls() {
        val settings = controls ?: return
        val live = _state.value as? StreamState.Live ?: return
        if (live.source != VideoSourceKind.CAMERA) return
        try {
            engine.applyControls(settings)
        } catch (e: RuntimeException) {
            Logger.w(TAG, "Applying camera controls failed", e)
        }
    }

    private fun onStart(config: StreamConfig, source: VideoSourceKind) {
        val current = _state.value
        if (current !is StreamState.Idle && current !is StreamState.Error) {
            Logger.w(TAG, "Start ignored in state ${current::class.simpleName}")
            return
        }
        val problems = config.validate()
        if (problems.isNotEmpty()) {
            transition(
                StreamState.Error(StreamError(StreamErrorCode.CONFIG_INVALID, problems.toString()))
            )
            return
        }
        session++
        transition(StreamState.Starting(config, source))
        when (val result = startEngine(config, source)) {
            is StartResult.Started -> goLive(config, source, result.endpoints, attempt = 0)

            is StartResult.Failed -> {
                engine.stop()
                transition(StreamState.Error(result.error))
            }
        }
    }

    private fun startEngine(config: StreamConfig, source: VideoSourceKind): StartResult = try {
        // Events from an engine run that has since been stopped (late callbacks) are ignored.
        val run = ++engineRun
        engine.start(config, source) { event -> inbox.trySend(Message.Engine(event, run)) }
    } catch (e: Exception) {
        Logger.e(TAG, "Engine start threw", e)
        StartResult.Failed(StreamError(StreamErrorCode.UNKNOWN, e.message.orEmpty()))
    }

    private fun goLive(
        config: StreamConfig,
        source: VideoSourceKind,
        endpoints: List<String>,
        attempt: Int
    ) {
        val now = clock()
        lastFrameAtMillis = now
        transition(
            StreamState.Live(
                config = config,
                source = source,
                endpoints = endpoints,
                clients = emptyList(),
                startedAtMillis = now,
                recoveries = attempt
            )
        )
        startWatchdog()
        // A new engine run starts with a fresh camera: put the user's Pro values back.
        pushControls()
    }

    private fun onStop() {
        when (_state.value) {
            StreamState.Idle, StreamState.Stopping -> return

            is StreamState.Error -> transition(StreamState.Idle)

            is StreamState.Recovering -> {
                cancelTimers()
                transition(StreamState.Idle)
            }

            is StreamState.Starting, is StreamState.Live -> {
                cancelTimers()
                transition(StreamState.Stopping)
                engine.stop()
                transition(StreamState.Idle)
            }
        }
    }

    /** A live stream failed: restart it later, or give up for errors that won't go away. */
    private fun onFailure(live: StreamState.Live, error: StreamError) {
        Logger.w(TAG, "Engine failed: ${error.code} ${error.detail}")
        cancelTimers()
        engine.stop()
        if (!error.code.isRecoverable) {
            transition(StreamState.Error(error))
            return
        }
        val healthy = clock() - live.startedAtMillis >= recovery.healthyAfterMillis
        val attempt = if (healthy) 1 else live.recoveries + 1
        scheduleRetry(live.config, live.source, attempt, error)
    }

    private fun scheduleRetry(
        config: StreamConfig,
        source: VideoSourceKind,
        attempt: Int,
        error: StreamError
    ) {
        val wait = recovery.backoff(attempt)
        Logger.i(TAG, "Restarting in ${wait / 1000} s (attempt $attempt)")
        transition(StreamState.Recovering(config, source, attempt, error, clock() + wait))
        val mySession = session
        timer = scope.launch(worker) {
            delay(wait)
            inbox.trySend(Message.Retry(mySession))
        }
    }

    private fun onRetry() {
        val recovering = _state.value as? StreamState.Recovering ?: return
        when (val result = startEngine(recovering.config, recovering.source)) {
            is StartResult.Started -> {
                Logger.i(TAG, "Recovered after ${recovering.attempt} attempt(s)")
                goLive(recovering.config, recovering.source, result.endpoints, recovering.attempt)
            }

            is StartResult.Failed -> {
                engine.stop()
                if (result.error.code.isRecoverable) {
                    scheduleRetry(
                        recovering.config,
                        recovering.source,
                        recovering.attempt + 1,
                        result.error
                    )
                } else {
                    transition(StreamState.Error(result.error))
                }
            }
        }
    }

    private fun onReconfigure(video: VideoConfig) {
        val live = _state.value as? StreamState.Live ?: return
        if (live.config.video == video) return
        Logger.i(TAG, "Restarting with ${video.width}x${video.height}@${video.fps}")
        cancelTimers()
        transition(StreamState.Stopping)
        engine.stop()
        val config = live.config.copy(video = video)
        transition(StreamState.Starting(config, live.source))
        when (val result = startEngine(config, live.source)) {
            is StartResult.Started -> goLive(config, live.source, result.endpoints, live.recoveries)

            is StartResult.Failed -> {
                engine.stop()
                transition(StreamState.Error(result.error))
            }
        }
    }

    private fun startWatchdog() {
        val mySession = session
        timer = scope.launch(worker) {
            while (true) {
                delay(recovery.checkEveryMillis)
                inbox.trySend(Message.WatchdogCheck(mySession))
            }
        }
    }

    private fun onWatchdogCheck() {
        val live = _state.value as? StreamState.Live ?: return
        val silent = clock() - lastFrameAtMillis
        if (silent >= recovery.stallAfterMillis) {
            onFailure(
                live,
                StreamError(StreamErrorCode.ENC_STALLED, "No frames for ${silent / 1000} s")
            )
        }
    }

    private fun cancelTimers() {
        session++
        timer?.cancel()
        timer = null
    }

    private fun onRefreshEndpoints() {
        val live = _state.value as? StreamState.Live ?: return
        val endpoints = engine.currentEndpoints(live.config)
        if (endpoints != live.endpoints) {
            Logger.i(TAG, "Addresses changed: ${endpoints.size} now")
            transition(live.copy(endpoints = endpoints))
        }
    }

    private fun onApplyOsd(settings: OsdSettings) {
        val live = _state.value as? StreamState.Live ?: return
        if (live.config.osd == settings) return
        transition(live.copy(config = live.config.copy(osd = settings)))
        try {
            engine.applyOsd(settings)
        } catch (e: RuntimeException) {
            Logger.w(TAG, "Applying the on-screen text failed", e)
        }
    }

    private fun onSwitchCamera() {
        val live = _state.value as? StreamState.Live ?: return
        if (live.source != VideoSourceKind.CAMERA) return
        val facing = engine.switchCamera() ?: return
        transition(live.copy(config = live.config.copy(camera = facing)))
        // The other camera opens with automatic settings; the engine clamps to its limits.
        pushControls()
    }

    private fun onEngineEvent(event: EngineEvent) {
        val live = _state.value as? StreamState.Live ?: return
        when (event) {
            is EngineEvent.ClientConnected -> transition(
                live.copy(clients = live.clients + ClientInfo(event.address, clock()))
            )

            is EngineEvent.ClientDisconnected -> {
                val index = live.clients.indexOfFirst { it.address == event.address }
                if (index >= 0) {
                    transition(
                        live.copy(
                            clients = live.clients.filterIndexed { i, _ ->
                                i != index
                            }
                        )
                    )
                }
            }

            is EngineEvent.Failed -> onFailure(live, event.error)

            is EngineEvent.Fps -> {
                if (event.fps > 0) lastFrameAtMillis = clock()
                if (live.fps != event.fps) transition(live.copy(fps = event.fps))
            }
        }
    }

    private fun transition(next: StreamState) {
        val previous = _state.value
        _state.value = next
        if (previous::class != next::class) {
            Logger.i(TAG, "${previous::class.simpleName} -> ${next::class.simpleName}")
        }
    }

    private sealed interface Message {
        data class Start(val config: StreamConfig, val source: VideoSourceKind) : Message
        data object Stop : Message
        data object SwitchCamera : Message
        data object RefreshEndpoints : Message
        data class Engine(val event: EngineEvent, val run: Int) : Message
        data class Retry(val session: Int) : Message
        data class Reconfigure(val video: VideoConfig) : Message
        data class WatchdogCheck(val session: Int) : Message
        data class ApplyControls(val settings: CameraControlSettings) : Message
        data object ControlsWindowEnd : Message
        data class ApplyOsd(val settings: OsdSettings) : Message
    }

    companion object {
        private const val TAG = "StreamController"

        /** Shortest gap between two Pro control updates: at most 30 per second (D-19). */
        const val CONTROLS_INTERVAL_MS = 34L
    }
}
