package io.github.vanowarna.afterlens.core.stream

import java.net.Inet4Address
import java.net.NetworkInterface

/** A local network interface address, reduced to what the endpoint rules need. */
data class LocalAddress(val interfaceName: String, val address: String, val isLoopback: Boolean)

/**
 * Builds the stream URLs to show to the user (doc 02 F-06, doc 04 §1).
 *
 * Phase 2 lists IPv4 addresses on non-cellular interfaces. Phase 5 adds VPN opt-in and binds
 * the server to the same set (doc 07 §5).
 */
object Endpoints {
    // Interface name prefixes used for mobile data on Android devices (Qualcomm, MediaTek, others).
    private val cellularPrefixes =
        listOf("rmnet", "ccmni", "pdp", "wwan", "v4-rmnet", "clat", "seth")

    fun isCellular(interfaceName: String): Boolean =
        cellularPrefixes.any { interfaceName.startsWith(it, ignoreCase = true) }

    /** Addresses that may be shown to users: no loopback, no cellular. */
    fun shareable(addresses: List<LocalAddress>): List<LocalAddress> = addresses
        .filterNot { it.isLoopback || isCellular(it.interfaceName) }
        .distinctBy { it.address }

    fun rtspUrl(address: String, port: Int, path: String): String {
        val host = if (address.contains(':')) "[$address]" else address
        return "rtsp://$host:$port/$path"
    }

    /** Reads IPv4 addresses from the device's network interfaces. */
    fun systemIpv4Addresses(): List<LocalAddress> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp }
            .flatMap { nic ->
                nic.inetAddresses.toList()
                    .filterIsInstance<Inet4Address>()
                    .map { LocalAddress(nic.name, it.hostAddress.orEmpty(), it.isLoopbackAddress) }
            }
    }.getOrDefault(emptyList())
}
