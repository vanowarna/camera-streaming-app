package io.github.vanowarna.afterlens

import android.content.Context
import io.github.vanowarna.afterlens.core.model.DeviceCapabilities
import io.github.vanowarna.afterlens.core.security.AuthThrottle
import io.github.vanowarna.afterlens.core.server.CapabilityProbe
import io.github.vanowarna.afterlens.core.server.RtspStreamEngine
import io.github.vanowarna.afterlens.core.stream.StreamController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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
}
