package io.github.vanowarna.afterlens.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsModelTest {

    @Test
    fun defaultNetworkSettingsAreValidAndMatchTheServerDefaults() {
        val settings = NetworkSettings()
        assertTrue(settings.isValid)
        assertEquals(ServerConfig(), settings.toServerConfig())
    }

    @Test
    fun portsMustBeInRangeAndDifferent() {
        assertEquals(
            listOf(NetworkSettingsProblem.RTSP_PORT_OUT_OF_RANGE),
            NetworkSettings(rtspPort = 554).validate()
        )
        assertEquals(
            listOf(NetworkSettingsProblem.HTTP_PORT_OUT_OF_RANGE),
            NetworkSettings(httpPort = 65536).validate()
        )
        assertEquals(
            listOf(NetworkSettingsProblem.PORTS_EQUAL),
            NetworkSettings(rtspPort = 9000, httpPort = 9000).validate()
        )
        assertTrue(NetworkSettings(rtspPort = 1024, httpPort = 65535).isValid)
    }

    @Test
    fun viewersGoFromOneToEight() {
        assertTrue(NetworkSettings(maxViewers = 1).isValid)
        assertTrue(NetworkSettings(maxViewers = 8).isValid)
        assertEquals(
            listOf(NetworkSettingsProblem.VIEWERS_OUT_OF_RANGE),
            NetworkSettings(maxViewers = 0).validate()
        )
        assertEquals(
            listOf(NetworkSettingsProblem.VIEWERS_OUT_OF_RANGE),
            NetworkSettings(maxViewers = 9).validate()
        )
    }

    @Test
    fun validSettingsAlwaysMakeAValidServerConfig() {
        for (rtsp in listOf(1024, 8554, 65535)) {
            for (http in listOf(1025, 8080, 65534)) {
                for (viewers in 1..NetworkSettings.MAX_VIEWERS) {
                    val settings = NetworkSettings(rtsp, http, viewers)
                    if (settings.isValid) {
                        assertTrue(settings.toServerConfig().validate().isEmpty())
                    }
                }
            }
        }
        val config = NetworkSettings(9554, 9080, 2).toServerConfig()
        assertEquals(ServerConfig(rtspPort = 9554, maxClients = 2, httpPort = 9080), config)
    }

    @Test
    fun parsesTypedPorts() {
        assertEquals(8554, NetworkSettings.parsePort(" 8554 "))
        assertNull(NetworkSettings.parsePort(""))
        assertNull(NetworkSettings.parsePort("80"))
        assertNull(NetworkSettings.parsePort("70000"))
        assertNull(NetworkSettings.parsePort("85a4"))
        assertNull(NetworkSettings.parsePort("-8554"))
        assertNull(NetworkSettings.parsePort("0008554"))
    }

    @Test
    fun cameraNameFallsBackToThePhoneName() {
        assertEquals("Kitchen", CameraName.effective("  Kitchen ", "Ana's Pixel", "Pixel 7a"))
        assertEquals("Ana's Pixel", CameraName.effective("  ", "Ana's Pixel", "Pixel 7a"))
        assertEquals("Pixel 7a", CameraName.effective(null, null, "Pixel 7a"))
        assertEquals("Afterlens", CameraName.effective(null, " ", null))
    }

    @Test
    fun cameraNameIsTidiedAndCut() {
        assertEquals("Living room", CameraName.normalize(" Living \t room\n"))
        val long = "x".repeat(50)
        assertEquals(CameraName.MAX_LENGTH, CameraName.normalize(long).length)
        assertEquals("Afterlens-Living-room", MdnsNames.serviceName("Living room", "Pixel"))
    }

    @Test
    fun histogramCountsPixelsPerBrightnessBand() {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        val midGrey = 0xFF808080.toInt()
        val counts = LumaHistogram.fromArgb(intArrayOf(black, black, white, midGrey))
        assertEquals(LumaHistogram.BINS, counts.size)
        assertEquals(2, counts[0])
        assertEquals(1, counts[15])
        assertEquals(1, counts[8])
        assertEquals(4, counts.sum())
    }

    @Test
    fun lumaUsesBt601WeightsAndIgnoresAlpha() {
        assertEquals(0, LumaHistogram.luma(0x00000000))
        assertEquals(255, LumaHistogram.luma(0x00FFFFFF))
        // Green is brighter than red, red brighter than blue.
        val red = LumaHistogram.luma(0xFFFF0000.toInt())
        val green = LumaHistogram.luma(0xFF00FF00.toInt())
        val blue = LumaHistogram.luma(0xFF0000FF.toInt())
        assertTrue(green > red && red > blue)
        assertEquals(76, red)
    }

    @Test
    fun normalizedHistogramScalesToTheFullestBin() {
        assertArrayEquals(
            floatArrayOf(0.5f, 1f, 0f),
            LumaHistogram.normalized(intArrayOf(2, 4, 0)),
            0.0001f
        )
        assertArrayEquals(floatArrayOf(0f, 0f), LumaHistogram.normalized(IntArray(2)), 0f)
    }
}
