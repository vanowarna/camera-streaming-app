package io.github.vanowarna.afterlens

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import io.github.vanowarna.afterlens.core.stream.Endpoints
import io.github.vanowarna.afterlens.core.stream.ThermalLevel
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The phone's thermal status and battery temperature, for the Live screen (P9). */
internal data class PhoneHeat(val level: ThermalLevel? = null, val celsius: Int? = null)

/**
 * True while the phone has a Wi-Fi, hotspot, USB or Ethernet address viewers could use (the same
 * rule as the stream links). Re-checked on every network change and every few seconds.
 */
@Composable
internal fun rememberLocalNetwork(context: Context): Boolean {
    val onNetwork by produceState(initialValue = true, context) {
        val changed = Channel<Unit>(Channel.CONFLATED)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                changed.trySend(Unit)
            }

            override fun onLost(network: Network) {
                changed.trySend(Unit)
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                changed.trySend(Unit)
            }
        }
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        runCatching {
            connectivity?.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
        }
        try {
            // Off the composition's dispatcher: an endless loop there keeps UI tests from idling.
            withContext(Dispatchers.IO) {
                while (true) {
                    value = Endpoints.shareable(Endpoints.systemIpv4Addresses()).isNotEmpty()
                    withTimeoutOrNull(NETWORK_RECHECK_MILLIS) { changed.receive() }
                }
            }
        } finally {
            runCatching { connectivity?.unregisterNetworkCallback(callback) }
        }
    }
    return onNetwork
}

/** Reads the temperature every few seconds while [active] (the stream is live). */
@Composable
internal fun rememberPhoneHeat(context: Context, active: Boolean): PhoneHeat {
    val heat by produceState(initialValue = PhoneHeat(), context, active) {
        value = PhoneHeat()
        if (!active) return@produceState
        withContext(Dispatchers.IO) {
            while (true) {
                value = readHeat(context)
                delay(HEAT_POLL_MILLIS)
            }
        }
    }
    return heat
}

private fun readHeat(context: Context): PhoneHeat {
    val level = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.getSystemService(PowerManager::class.java)?.currentThermalStatus?.let {
            ThermalLevel.entries.getOrElse(it) { ThermalLevel.SHUTDOWN }
        }
    } else {
        null
    }
    // The sticky battery broadcast; no receiver is kept.
    val battery: Intent? =
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val tenths = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        ?: Int.MIN_VALUE
    val celsius = if (tenths == Int.MIN_VALUE) null else (tenths / TENTHS).roundToInt()
    return PhoneHeat(level, celsius)
}

/** "Wi-Fi settings" on the No Wi-Fi card. */
internal fun openWifiPanel(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: RuntimeException) {
        // No Wi-Fi settings screen on this device (rare); nothing else to open.
    }
}

private const val NETWORK_RECHECK_MILLIS = 5_000L
private const val HEAT_POLL_MILLIS = 5_000L
private const val TENTHS = 10f
