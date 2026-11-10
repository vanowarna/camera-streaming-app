package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.CameraCapabilities
import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.DeviceCapabilities
import io.github.vanowarna.afterlens.core.model.HealthCheck
import io.github.vanowarna.afterlens.core.model.HealthItem
import io.github.vanowarna.afterlens.core.model.HealthStatus
import io.github.vanowarna.afterlens.core.model.Resolution
import io.github.vanowarna.afterlens.core.model.VideoCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class HealthRulesTest {

    private val back = CameraCapabilities(
        CameraFacing.BACK,
        listOf(Resolution(1280, 720), Resolution(1920, 1080), Resolution(3840, 2160)),
        maxFps = 30
    )
    private val front = CameraCapabilities(CameraFacing.FRONT, listOf(Resolution(1280, 720)), 30)

    @Test
    fun cameraShowsTheBackCameraAndItsBestMode() {
        val caps = DeviceCapabilities(listOf(front, back), encoderSupports = { true })
        assertEquals(
            HealthCheck(HealthItem.CAMERA, HealthStatus.OK, "back · up to 4K30"),
            HealthRules.camera(caps)
        )
        val frontOnly = DeviceCapabilities(listOf(front), encoderSupports = { true })
        assertEquals("front · up to 720p30", HealthRules.camera(frontOnly).detail)
        val none = DeviceCapabilities(emptyList(), encoderSupports = { true })
        assertEquals(HealthStatus.FAIL, HealthRules.camera(none).status)
        val smallEncoder = DeviceCapabilities(listOf(back), encoderSupports = { it.width <= 1920 })
        assertEquals("back · up to 1080p30", HealthRules.camera(smallEncoder).detail)
    }

    @Test
    fun encoderNeedsH264() {
        assertEquals(
            HealthCheck(HealthItem.ENCODER, HealthStatus.OK, "H.264 · H.265"),
            HealthRules.encoder(setOf(VideoCodec.H265, VideoCodec.H264))
        )
        assertEquals(HealthStatus.WARN, HealthRules.encoder(setOf(VideoCodec.H265)).status)
        assertEquals(HealthStatus.FAIL, HealthRules.encoder(emptySet()).status)
    }

    @Test
    fun networkShowsTheFirstShareableAddress() {
        val addresses = listOf(
            LocalAddress("lo", "127.0.0.1", isLoopback = true),
            LocalAddress("rmnet0", "10.20.30.40", isLoopback = false),
            LocalAddress("wlan0", "192.168.1.42", isLoopback = false)
        )
        assertEquals(
            HealthCheck(HealthItem.NETWORK, HealthStatus.OK, "Wi-Fi · 192.168.1.42"),
            HealthRules.network(addresses)
        )
        assertEquals(HealthStatus.FAIL, HealthRules.network(addresses.take(2)).status)
        assertEquals(NetworkKind.HOTSPOT, HealthRules.networkKind("swlan0"))
        assertEquals(NetworkKind.HOTSPOT, HealthRules.networkKind("ap0"))
        assertEquals(NetworkKind.USB, HealthRules.networkKind("rndis0"))
        assertEquals(NetworkKind.ETHERNET, HealthRules.networkKind("eth0"))
        assertEquals(NetworkKind.OTHER, HealthRules.networkKind("p2p0"))
    }

    @Test
    fun portsAreFreeBusyOrUsedByTheStream() {
        assertEquals(
            HealthCheck(HealthItem.PORTS, HealthStatus.OK, "8554 · 8080 free"),
            HealthRules.ports(8554, 8080, rtspFree = true, httpFree = true, streaming = false)
        )
        assertEquals(
            HealthCheck(HealthItem.PORTS, HealthStatus.FAIL, "8554 in use"),
            HealthRules.ports(8554, 8080, rtspFree = false, httpFree = true, streaming = false)
        )
        assertEquals(
            HealthCheck(HealthItem.PORTS, HealthStatus.WARN, "8080 in use"),
            HealthRules.ports(8554, 8080, rtspFree = true, httpFree = false, streaming = false)
        )
        assertEquals(
            HealthStatus.OK,
            HealthRules.ports(8554, 8080, rtspFree = false, httpFree = false, streaming = true)
                .status
        )
    }

    @Test
    fun batteryAndTemperature() {
        assertEquals(HealthStatus.OK, HealthRules.battery(ignoringOptimizations = true).status)
        assertEquals(
            HealthCheck(HealthItem.BATTERY, HealthStatus.WARN, "restricted"),
            HealthRules.battery(ignoringOptimizations = false)
        )
        assertEquals(
            HealthCheck(HealthItem.TEMPERATURE, HealthStatus.OK, "36 °C · normal"),
            HealthRules.temperature(ThermalLevel.NONE, 36.2f)
        )
        assertEquals(HealthStatus.WARN, HealthRules.temperature(ThermalLevel.MODERATE, 41f).status)
        assertEquals(HealthStatus.FAIL, HealthRules.temperature(ThermalLevel.SEVERE, null).status)
        assertEquals("normal", HealthRules.temperature(null, null).detail)
    }
}
