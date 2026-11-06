package io.github.vanowarna.afterlens.core.stream

import java.net.Inet4Address
import java.net.NetworkInterface

/** A local network interface address, reduced to what the endpoint rules need. */
data class LocalAddress(val interfaceName: String, val address: String, val isLoopback: Boolean)

/**
 * Builds the stream URLs to show to the user (doc 02 F-06, doc 04 §1).
 *
 * Lists IPv4 addresses on Wi-Fi, hotspot, USB and Ethernet interfaces. The server refuses
 * connections that arrive over mobile data or a VPN (doc 07 §5); VPN opt-in comes later.
 */
object Endpoints {
    // Interface name prefixes used for mobile data on Android devices (Qualcomm, MediaTek, others).
    private val cellularPrefixes =
        listOf("rmnet", "ccmni", "pdp", "wwan", "v4-rmnet", "clat", "seth")

    // VPN tunnels (WireGuard/OpenVPN/Tailscale use tun; legacy VPNs use ppp/ipsec).
    private val vpnPrefixes = listOf("tun", "ppp", "ipsec")

    fun isCellular(interfaceName: String): Boolean =
        cellularPrefixes.any { interfaceName.startsWith(it, ignoreCase = true) }

    fun isVpn(interfaceName: String): Boolean =
        vpnPrefixes.any { interfaceName.startsWith(it, ignoreCase = true) }

    /** Addresses that may be shown to users: no loopback, cellular or VPN. */
    fun shareable(addresses: List<LocalAddress>): List<LocalAddress> = addresses
        .filterNot { it.isLoopback || isCellular(it.interfaceName) || isVpn(it.interfaceName) }
        .distinctBy { it.address }

    /**
     * Whether the server should serve a viewer that reached the phone on [interfaceName]
     * (the interface owning the connection's local address). Loopback is allowed: only the phone
     * itself or `adb forward` can use it. An unknown interface is allowed so that phones that
     * hide interface names still work; the Wi-Fi-only listing keeps it rare.
     */
    fun acceptsConnection(interfaceName: String?, isLoopback: Boolean): Boolean = when {
        isLoopback -> true
        interfaceName == null -> true
        else -> !isCellular(interfaceName) && !isVpn(interfaceName)
    }

    fun rtspUrl(address: String, port: Int, path: String): String {
        val host = if (address.contains(':')) "[$address]" else address
        return "rtsp://$host:$port/$path"
    }

    /**
     * The HTTP URL of [file] (`snapshot.jpg`, `mjpeg`; F-10, F-11) on the same host as an
     * `rtsp://host:port/path` URL from [rtspUrl], or null if that is not an RTSP URL.
     */
    fun httpUrlFor(rtspUrl: String, port: Int, file: String): String? {
        val scheme = "rtsp://"
        if (!rtspUrl.startsWith(scheme)) return null
        val authority = rtspUrl.removePrefix(scheme).substringBefore('/').substringAfterLast('@')
        val host = if (authority.startsWith('[')) {
            authority.substringBefore(']') + "]"
        } else {
            authority.substringBefore(':')
        }
        if (host.isEmpty()) return null
        return "http://$host:$port/$file"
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
