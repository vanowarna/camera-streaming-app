package io.github.vanowarna.afterlens

import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/**
 * "Start streaming as soon as the Live screen is on screen" (P9): set by "Go live when the app
 * opens" and by the Quick Settings tile. The Live screen consumes it once it is resumed and runs
 * the same path as the START button (permission checks, foreground service first), because
 * Android only lets a visible app start a camera foreground service.
 */
class StartRequests {
    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    fun request() {
        _pending.value = true
    }

    /** True once per request. */
    fun consume(): Boolean = _pending.getAndUpdate { false }

    /**
     * A random value known only inside this app's process. The tile puts it in its start intent;
     * MainActivity is exported (it is the launcher activity), so a start intent from another app
     * without this token is ignored and cannot make the camera go live.
     */
    val token: String = UUID.randomUUID().toString()

    /** True if [candidate] is this process's [token]. */
    fun isValidToken(candidate: String?): Boolean = candidate == token
}
