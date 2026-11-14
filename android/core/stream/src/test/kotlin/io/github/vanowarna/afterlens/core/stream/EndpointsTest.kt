package io.github.vanowarna.afterlens.core.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EndpointsTest {

    @Test
    fun cellularInterfacesAreDetected() {
        listOf("rmnet_data0", "ccmni1", "pdp0", "wwan0", "v4-rmnet_data2", "clat4", "seth_lte0")
            .forEach { assertTrue(it, Endpoints.isCellular(it)) }
        listOf("wlan0", "ap0", "swlan0", "rndis0", "eth0", "tun0", "lo")
            .forEach { assertFalse(it, Endpoints.isCellular(it)) }
    }

    @Test
    fun shareableDropsLoopbackCellularAndDuplicates() {
        val addresses = listOf(
            LocalAddress("lo", "127.0.0.1", isLoopback = true),
            LocalAddress("rmnet_data0", "10.64.12.3", isLoopback = false),
            LocalAddress("wlan0", "192.168.1.50", isLoopback = false),
            LocalAddress("swlan0", "192.168.1.50", isLoopback = false),
            LocalAddress("rndis0", "192.168.42.129", isLoopback = false)
        )
        assertEquals(
            listOf("192.168.1.50", "192.168.42.129"),
            Endpoints.shareable(addresses).map { it.address }
        )
    }

    @Test
    fun rtspUrlFormatsIpv4AndIpv6() {
        assertEquals(
            "rtsp://192.168.1.50:8554/live",
            Endpoints.rtspUrl("192.168.1.50", 8554, "live")
        )
        assertEquals("rtsp://[fd00::1]:8554/live", Endpoints.rtspUrl("fd00::1", 8554, "live"))
    }

    @Test
    fun vpnAddressesAreNotShared() {
        val shared = Endpoints.shareable(
            listOf(
                LocalAddress("wlan0", "192.168.1.50", false),
                LocalAddress("tun0", "100.64.0.2", false)
            )
        )
        assertEquals(listOf("192.168.1.50"), shared.map { it.address })
    }

    @Test
    fun refusesViewersArrivingOverMobileDataOrVpn() {
        assertTrue(Endpoints.acceptsConnection("wlan0", isLoopback = false))
        assertTrue(Endpoints.acceptsConnection("ap0", isLoopback = false))
        assertTrue(Endpoints.acceptsConnection("lo", isLoopback = true))
        assertTrue(Endpoints.acceptsConnection(null, isLoopback = false))
        assertFalse(Endpoints.acceptsConnection("rmnet_data0", isLoopback = false))
        assertFalse(Endpoints.acceptsConnection("ccmni1", isLoopback = false))
        assertFalse(Endpoints.acceptsConnection("tun0", isLoopback = false))
        assertFalse(Endpoints.acceptsConnection("wlan0", isLoopback = false, isGlobalIpv6 = true))
        assertFalse(Endpoints.acceptsConnection(null, isLoopback = false, isGlobalIpv6 = true))
    }

    @Test
    fun httpUrlsUseTheRtspHost() {
        assertEquals(
            "http://192.168.1.50:8080/snapshot.jpg",
            Endpoints.httpUrlFor("rtsp://192.168.1.50:8554/live", 8080, "snapshot.jpg")
        )
        assertEquals(
            "http://[fd00::1]:8080/mjpeg",
            Endpoints.httpUrlFor("rtsp://[fd00::1]:8554/live", 8080, "mjpeg")
        )
        assertEquals(null, Endpoints.httpUrlFor("http://x/y", 8080, "mjpeg"))
    }

    @Test
    fun globalIpv6IsDetected() {
        fun v6(text: String) = java.net.InetAddress.getByName(text).address
        assertTrue(Endpoints.isGlobalIpv6(v6("2001:db8::1")))
        assertTrue(Endpoints.isGlobalIpv6(v6("2a02:1810::42")))
        assertFalse(Endpoints.isGlobalIpv6(v6("fe80::1")))
        assertFalse(Endpoints.isGlobalIpv6(v6("fd12:3456::1")))
        assertFalse(Endpoints.isGlobalIpv6(v6("::1")))
        assertFalse(Endpoints.isGlobalIpv6(v6("::")))
        assertFalse(Endpoints.isGlobalIpv6(v6("192.168.1.42")))
    }
}
