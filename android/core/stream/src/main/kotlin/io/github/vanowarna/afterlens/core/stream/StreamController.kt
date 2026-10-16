package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.StreamConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the stream state (doc 03 §4–5). All commands and engine events are queued and handled
 * one at a time on [worker], so only this class ever changes [state].
 *
 * @param worker a single-threaded dispatcher; [StreamEngine.start] may block on it.
 */
class StreamController(
    private val engine: StreamEngine,
    scope: CoroutineScope,
    worker: CoroutineDispatcher,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val _state = MutableStateFlow<StreamState>(StreamState.Idle)
    val state: StateFlow<StreamState> = _state.asStateFlow()

    private val inbox = Channel<Message>(Channel.UNLIMITED)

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

    /** Flips between the back and front camera while a camera stream is live. */
    fun switchCamera() {
        inbox.trySend(Message.SwitchCamera)
    }

    private fun handle(message: Message) {
        when (message) {
            is Message.Start -> onStart(message.config, message.source)
            Message.Stop -> onStop()
            Message.SwitchCamera -> onSwitchCamera()
            Message.RefreshEndpoints -> onRefreshEndpoints()
            is Message.Engine -> onEngineEvent(message.event)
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
        transition(StreamState.Starting(config, source))
        val result = try {
            engine.start(config, source) { event -> inbox.trySend(Message.Engine(event)) }
        } catch (e: Exception) {
            Logger.e(TAG, "Engine start threw", e)
            StartResult.Failed(StreamError(StreamErrorCode.UNKNOWN, e.message.orEmpty()))
        }
        when (result) {
            is StartResult.Started -> transition(
                StreamState.Live(
                    config = config,
                    source = source,
                    endpoints = result.endpoints,
                    clients = emptyList(),
                    startedAtMillis = clock()
                )
            )

            is StartResult.Failed -> {
                engine.stop()
                transition(StreamState.Error(result.error))
            }
        }
    }

    private fun onStop() {
        when (_state.value) {
            StreamState.Idle, StreamState.Stopping -> return

            is StreamState.Error -> transition(StreamState.Idle)

            is StreamState.Starting, is StreamState.Live -> {
                transition(StreamState.Stopping)
                engine.stop()
                transition(StreamState.Idle)
            }
        }
    }

    private fun onRefreshEndpoints() {
        val live = _state.value as? StreamState.Live ?: return
        val endpoints = engine.currentEndpoints(live.config)
        if (endpoints != live.endpoints) {
            Logger.i(TAG, "Addresses changed: ${endpoints.size} now")
            transition(live.copy(endpoints = endpoints))
        }
    }

    private fun onSwitchCamera() {
        val live = _state.value as? StreamState.Live ?: return
        if (live.source != VideoSourceKind.CAMERA) return
        val facing = engine.switchCamera() ?: return
        transition(live.copy(config = live.config.copy(camera = facing)))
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

            is EngineEvent.Failed -> {
                Logger.w(TAG, "Engine failed: ${event.error.code} ${event.error.detail}")
                engine.stop()
                transition(StreamState.Error(event.error))
            }

            is EngineEvent.Fps -> if (live.fps != event.fps) transition(live.copy(fps = event.fps))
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
        data class Engine(val event: EngineEvent) : Message
    }

    private companion object {
        const val TAG = "StreamController"
    }
}
