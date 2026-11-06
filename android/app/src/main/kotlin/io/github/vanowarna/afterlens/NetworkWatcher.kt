package io.github.vanowarna.afterlens

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkRequest
import io.github.vanowarna.afterlens.core.stream.StreamController

/**
 * Tells the stream controller when networks come, go or change address (P5-T03), so the Live
 * screen and notification always show the address that works now. [onChange] also runs (on a
 * system thread), for example to announce the stream over mDNS again (F-12).
 */
class NetworkWatcher(
    context: Context,
    private val controller: StreamController,
    private val onChange: () -> Unit = {}
) {
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = changed()

        override fun onLost(network: Network) = changed()

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) =
            changed()
    }

    private fun changed() {
        controller.refreshEndpoints()
        onChange()
    }

    init {
        // The default-network callback misses hotspot and USB tethering; this one sees all.
        context.getSystemService(ConnectivityManager::class.java)
            ?.registerNetworkCallback(
                NetworkRequest.Builder().build(),
                callback
            )
    }
}
