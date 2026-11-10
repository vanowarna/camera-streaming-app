package io.github.vanowarna.afterlens

import io.github.vanowarna.afterlens.core.server.RtspStreamEngine
import io.github.vanowarna.afterlens.core.stream.StreamController
import io.github.vanowarna.afterlens.core.stream.StreamState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The Pro panel's brightness histogram (P9): about once a second, one small frame from the
 * stream's GL pipeline, counted in 16 bands ([RtspStreamEngine.sampleHistogram]).
 *
 * It runs only while the Pro panel is open ([setPanelOpen]) AND the app is on screen
 * ([setVisible], from MainActivity's onStart/onStop) AND the stream is live; otherwise nothing
 * is read back and [histogram] is null.
 */
class HistogramMonitor(
    private val engine: RtspStreamEngine,
    private val controller: StreamController,
    private val scope: CoroutineScope
) {
    private val _histogram = MutableStateFlow<IntArray?>(null)

    /** 16 counts, darkest first ([io.github.vanowarna.afterlens.core.model.LumaHistogram]). */
    val histogram: StateFlow<IntArray?> = _histogram.asStateFlow()

    private var panelOpen = false
    private var visible = false
    private var job: Job? = null

    @Synchronized
    fun setPanelOpen(open: Boolean) {
        panelOpen = open
        update()
    }

    @Synchronized
    fun setVisible(onScreen: Boolean) {
        visible = onScreen
        update()
    }

    private fun update() {
        val wanted = panelOpen && visible
        if (wanted && job == null) {
            job = scope.launch(Dispatchers.IO) {
                while (isActive) {
                    val sample = if (controller.state.value is StreamState.Live) {
                        engine.sampleHistogram()
                    } else {
                        null
                    }
                    // Closed while the frame was being read: keep the cleared value.
                    if (isActive) _histogram.value = sample
                    delay(INTERVAL_MS)
                }
            }
        } else if (!wanted && job != null) {
            job?.cancel()
            job = null
            _histogram.value = null
        }
    }

    private companion object {
        const val INTERVAL_MS = 1_000L
    }
}
