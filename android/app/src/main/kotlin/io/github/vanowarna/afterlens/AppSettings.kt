package io.github.vanowarna.afterlens

import android.content.Context
import android.os.Build
import android.provider.Settings
import io.github.vanowarna.afterlens.core.model.CameraName
import io.github.vanowarna.afterlens.core.model.NetworkSettings
import io.github.vanowarna.afterlens.core.model.NetworkSettingsProblem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The Settings screen's values (P9), kept across launches in SharedPreferences (like
 * [CameraSettings]; small and synchronous on purpose):
 *
 * - **Name**: [cameraName], the phone's name until the user picks one.
 * - **Go live when the app opens**: [goLiveOnOpen], off by default.
 * - **Dim after 30 s while live**: [dimWhenLive], on by default.
 * - **Network**: [network] ports and viewer limit, used from the next START.
 */
class AppSettings(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    /** The phone's name (Settings → About phone), read once per launch; not set on every phone. */
    private val deviceName: String? = runCatching {
        Settings.Global.getString(appContext.contentResolver, Settings.Global.DEVICE_NAME)
    }.getOrNull()

    private val _savedCameraName = MutableStateFlow(
        CameraName.normalize(prefs.getString(KEY_CAMERA_NAME, null))
    )

    /** What the user typed in Settings → Name; "" = use the phone's name. For the text field. */
    val savedCameraName: StateFlow<String> = _savedCameraName.asStateFlow()

    private val _cameraName = MutableStateFlow(effectiveName(_savedCameraName.value))

    /**
     * The camera name in use (never blank), for example "Kitchen": the Live screen title, the
     * notification title, the mDNS name and the default on-screen-text name.
     */
    val cameraName: StateFlow<String> = _cameraName.asStateFlow()

    /** The name used when the user has not chosen one (the phone's name). */
    val defaultCameraName: String get() = effectiveName("")

    private val _goLiveOnOpen = MutableStateFlow(prefs.getBoolean(KEY_GO_LIVE_ON_OPEN, false))
    val goLiveOnOpen: StateFlow<Boolean> = _goLiveOnOpen.asStateFlow()

    private val _dimWhenLive = MutableStateFlow(prefs.getBoolean(KEY_DIM_WHEN_LIVE, true))
    val dimWhenLive: StateFlow<Boolean> = _dimWhenLive.asStateFlow()

    private val _network = MutableStateFlow(loadNetwork())
    val network: StateFlow<NetworkSettings> = _network.asStateFlow()

    /** Saves a new name; a blank one goes back to the phone's name. */
    fun setCameraName(name: String) {
        val saved = CameraName.normalize(name)
        _savedCameraName.value = saved
        _cameraName.value = effectiveName(saved)
        prefs.edit().putString(KEY_CAMERA_NAME, saved).apply()
    }

    fun setGoLiveOnOpen(on: Boolean) {
        _goLiveOnOpen.value = on
        prefs.edit().putBoolean(KEY_GO_LIVE_ON_OPEN, on).apply()
    }

    fun setDimWhenLive(on: Boolean) {
        _dimWhenLive.value = on
        prefs.edit().putBoolean(KEY_DIM_WHEN_LIVE, on).apply()
    }

    /**
     * Saves [next] if it is valid and returns an empty list; otherwise saves nothing and returns
     * the problems to show. Used from the next START.
     */
    fun updateNetwork(next: NetworkSettings): List<NetworkSettingsProblem> {
        val problems = next.validate()
        if (problems.isNotEmpty()) return problems
        _network.value = next
        prefs.edit()
            .putInt(KEY_RTSP_PORT, next.rtspPort)
            .putInt(KEY_HTTP_PORT, next.httpPort)
            .putInt(KEY_MAX_VIEWERS, next.maxViewers)
            .apply()
        return emptyList()
    }

    private fun effectiveName(saved: String): String =
        CameraName.effective(saved, deviceName, Build.MODEL)

    private fun loadNetwork(): NetworkSettings {
        val defaults = NetworkSettings()
        val saved = NetworkSettings(
            rtspPort = prefs.getInt(KEY_RTSP_PORT, defaults.rtspPort),
            httpPort = prefs.getInt(KEY_HTTP_PORT, defaults.httpPort),
            maxViewers = prefs.getInt(KEY_MAX_VIEWERS, defaults.maxViewers)
        )
        return saved.takeIf { it.isValid } ?: defaults
    }

    private companion object {
        const val KEY_CAMERA_NAME = "camera_name"
        const val KEY_GO_LIVE_ON_OPEN = "go_live_on_open"
        const val KEY_DIM_WHEN_LIVE = "dim_when_live"
        const val KEY_RTSP_PORT = "rtsp_port"
        const val KEY_HTTP_PORT = "http_port"
        const val KEY_MAX_VIEWERS = "max_viewers"
    }
}
