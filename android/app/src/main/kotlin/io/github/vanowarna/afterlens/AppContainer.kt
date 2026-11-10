package io.github.vanowarna.afterlens

import android.content.Context
import io.github.vanowarna.afterlens.core.model.BlockedAddress
import io.github.vanowarna.afterlens.core.model.DeviceCapabilities
import io.github.vanowarna.afterlens.core.security.AuthThrottle
import io.github.vanowarna.afterlens.core.server.CapabilityProbe
import io.github.vanowarna.afterlens.core.server.RtspStreamEngine
import io.github.vanowarna.afterlens.core.stream.IdleDimmer
import io.github.vanowarna.afterlens.core.stream.StreamController
import io.github.vanowarna.afterlens.core.stream.StreamState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Manual dependency injection (ADR-0003): the app-wide objects, created once in
 * [AfterlensApplication]. The controller lives here, not in [StreamingService]; the service
 * follows its state (D-83).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val credentialStore = CredentialStore(appContext)

    /**
     * Wrong-login lockout (doc 07 §3), shared by every server (RTSP and HTTP) so a block from one
     * applies to all.
     */
    val authThrottle = AuthThrottle()

    /** The engine is also the preview target for the Live screen. Every stream needs the login. */
    val engine = RtspStreamEngine(appContext, authThrottle) { credentialStore.credentials.value }

    val streamController = StreamController(
        engine = engine,
        scope = appScope,
        // One worker thread: engine calls may block and must never run concurrently.
        worker = Dispatchers.IO.limitedParallelism(1)
    )

    init {
        NetworkWatcher(appContext, streamController, onChange = engine::onNetworkChanged)
        ThermalMonitor(appContext, streamController).start()
    }

    val cameraSettings = CameraSettings(appContext)

    init {
        // The saved Pro camera values apply to every camera stream from the start (P7).
        streamController.applyControls(cameraSettings.controls.value)
    }

    val sessionRecord = SessionRecord(appContext)

    /** Set at launch if the system ended the previous stream (P4-T05); null otherwise. */
    var unexpectedStopReason: String? = sessionRecord.takeUnexpectedStop()

    /** Camera and encoder limits, read once (no camera is opened). */
    val capabilities: DeviceCapabilities by lazy { CapabilityProbe.probe(appContext) }

    /** Settings screen values (P9): camera name, go live on open, dim, ports and viewers. */
    val appSettings = AppSettings(appContext)

    /** "Start as soon as the Live screen shows" (go live on open, Quick Settings tile). */
    val startRequests = StartRequests()

    /** "Dim after 30 s while live" (P9); MainActivity reports touches, the UI reads `dimmed`. */
    val idleDimmer = IdleDimmer(appScope)

    /** Pro panel histogram (P9); runs only while the panel is open and the app is visible. */
    val histogramMonitor = HistogramMonitor(engine, streamController, appScope)

    /** Diagnostics "Checks" list (P9). */
    val healthChecker = HealthChecker(appContext, { capabilities }, streamController, appSettings)

    init {
        // The camera name is the mDNS name and the default on-screen-text name (P9).
        engine.setCameraName(appSettings.cameraName.value)
        appScope.launch { appSettings.cameraName.collect { engine.setCameraName(it) } }
        appScope.launch { appSettings.dimWhenLive.collect { idleDimmer.setEnabled(it) } }
        appScope.launch {
            streamController.state
                .map { it is StreamState.Live }
                .distinctUntilChanged()
                .collect { idleDimmer.setLive(it) }
        }
    }

    /** The newest [count] log lines (redacted), oldest first, for the Diagnostics log view. */
    fun recentLogLines(count: Int = DIAGNOSTICS_LOG_LINES): List<String> =
        (appContext as AfterlensApplication).recentLogs.last(count)

    /** Wrong-login lockouts in force now (Viewers sheet, P9). */
    fun blockedAddresses(): List<BlockedAddress> = authThrottle.blockedAddresses()

    companion object {
        /** The Diagnostics mock-up shows "last 200 lines". */
        const val DIAGNOSTICS_LOG_LINES = 200
    }
}
