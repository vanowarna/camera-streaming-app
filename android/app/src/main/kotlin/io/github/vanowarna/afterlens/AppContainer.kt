package io.github.vanowarna.afterlens

import android.content.Context
import io.github.vanowarna.afterlens.core.server.RtspStreamEngine
import io.github.vanowarna.afterlens.core.stream.StreamController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency injection (ADR-0003): the app-wide objects, created once in
 * [AfterlensApplication]. In Phase 4 the controller moves into the foreground service.
 */
class AppContainer(context: Context) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val streamController = StreamController(
        engine = RtspStreamEngine(context),
        scope = appScope,
        // One worker thread: engine calls may block and must never run concurrently.
        worker = Dispatchers.IO.limitedParallelism(1)
    )
}
