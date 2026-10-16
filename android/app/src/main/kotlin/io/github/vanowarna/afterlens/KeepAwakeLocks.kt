package io.github.vanowarna.afterlens

import android.content.Context
import android.net.wifi.WifiManager
import android.os.PowerManager
import io.github.vanowarna.afterlens.core.common.Logger

/**
 * Keeps the CPU and Wi-Fi awake while streaming with the screen off (doc 08 §4, P4-T03).
 * Both locks are held only between [acquire] and [release]; both calls are idempotent.
 */
class KeepAwakeLocks(context: Context) {
    private val wakeLock = context.getSystemService(PowerManager::class.java)
        ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "afterlens:stream")
        ?.apply { setReferenceCounted(false) }

    // HIGH_PERF keeps Wi-Fi out of power save with the screen off. It is deprecated on
    // Android 14 but still honoured; LOW_LATENCY only works while the app is on screen.
    @Suppress("DEPRECATION")
    private val wifiLock = context.applicationContext.getSystemService(WifiManager::class.java)
        ?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "afterlens:stream")
        ?.apply { setReferenceCounted(false) }

    fun acquire() {
        // No timeout: the stream may run for days. The service releases the lock when it ends.
        if (wakeLock?.isHeld == false) wakeLock.acquire()
        if (wifiLock?.isHeld == false) wifiLock.acquire()
        Logger.i(TAG, "Wake and Wi-Fi locks held")
    }

    fun release() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock.release() }
        Logger.i(TAG, "Wake and Wi-Fi locks released")
    }

    private companion object {
        const val TAG = "KeepAwake"
    }
}
