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
     * hide interface names still work; the Wi-Fi-only listing keeps it rare. A connection to a
     * global IPv6 address of the phone ([isGlobalIpv6]) is refused: such an address can be
     * reachable from the internet, and global IPv6 stays off until it is a setting (doc 07 §5).
     */
    fun acceptsConnection(
        interfaceName: String?,
        isLoopback: Boolean,
        isGlobalIpv6: Boolean = false
    ): Boolean = when {
        isLoopback -> true
        isGlobalIpv6 -> false
        interfaceName == null -> true
        else -> !isCellular(interfaceName) && !isVpn(interfaceName)
    }

    /**
     * True for a 16-byte IPv6 address that is not loopback, link-local (fe80::/10), unique local
     * (fc00::/7), unspecified or IPv4-mapped: one that may be routable on the internet.
     */
    fun isGlobalIpv6(address: ByteArray): Boolean {
        if (address.size != 16) return false
        val first = address[0].toInt() and 0xFF
        val second = address[1].toInt() and 0xFF
        val allZeroPrefix = address.copyOfRange(0, 10).all { it.toInt() == 0 }
        val ipv4Mapped = allZeroPrefix &&
            (address[10].toInt() and 0xFF) == 0xFF && (address[11].toInt() and 0xFF) == 0xFF
        val loopbackOrUnspecified = address.copyOfRange(0, 15).all { it.toInt() == 0 }
        return when {
            loopbackOrUnspecified || ipv4Mapped -> false

            first == 0xFE && (second and 0xC0) == 0x80 -> false

            // link-local
            (first and 0xFE) == 0xFC -> false

            // unique local
            else -> true
        }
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
