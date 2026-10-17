package io.github.vanowarna.afterlens.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoChoicesTest {

    private val back = CameraCapabilities(
        CameraFacing.BACK,
        listOf(
            Resolution(3840, 2160),
            Resolution(1920, 1080),
            Resolution(1440, 1080),
            Resolution(1280, 720),
            Resolution(1280, 720),
            Resolution(720, 720),
            Resolution(320, 240),
            Resolution(4000, 3000)
        ),
        maxFps = 30
    )

    @Test
    fun offersLargestFirstAndOnlyUsefulShapes() {
        val device = DeviceCapabilities(listOf(back)) { true }
        assertEquals(
            listOf(
                Resolution(4000, 3000),
                Resolution(3840, 2160),
                Resolution(1920, 1080),
                Resolution(1440, 1080),
                Resolution(1280, 720)
            ),
            device.resolutionsFor(CameraFacing.BACK)
        )
    }

    @Test
    fun hidesSizesTheEncoderRejects() {
        val device = DeviceCapabilities(listOf(back)) { it.width <= 1920 }
        assertFalse(Resolution(3840, 2160) in device.resolutionsFor(CameraFacing.BACK))
        assertTrue(Resolution(1920, 1080) in device.resolutionsFor(CameraFacing.BACK))
    }

    @Test
    fun fpsStopsAtTheCameraLimitAndEncoderLimit() {
        val device = DeviceCapabilities(listOf(back)) { it.fps <= 25 || it.width <= 1280 }
        assertEquals(
            listOf(5, 10, 15, 20, 24, 25),
            device.fpsFor(CameraFacing.BACK, Resolution(1920, 1080))
        )
        assertEquals(
            listOf(5, 10, 15, 20, 24, 25, 30),
            device.fpsFor(CameraFacing.BACK, Resolution(1280, 720))
        )
    }

    @Test
    fun customConfigsAreCheckedLikePresets() {
        val device = DeviceCapabilities(listOf(back)) { true }
        val ok = VideoConfig(1440, 1080, 24, 3_000_000, 2)
        assertTrue(device.supports(ok, CameraFacing.BACK))
        assertFalse(device.supports(ok.copy(fps = 60), CameraFacing.BACK))
        assertFalse(device.supports(ok.copy(width = 1366, height = 768), CameraFacing.BACK))
    }

    @Test
    fun suggestedBitrateGrowsWithPixelsAndRoundsUpToAChoice() {
        assertEquals(1_000_000, VideoChoices.suggestedBitrate(1280, 720, 15))
        assertEquals(4_000_000, VideoChoices.suggestedBitrate(1920, 1080, 25))
        assertEquals(20_000_000, VideoChoices.suggestedBitrate(3840, 2160, 60))
        assertTrue(VideoChoices.suggestedBitrate(640, 360, 5) in VideoChoices.bitratesBps)
    }

    @Test
    fun labelsReadLikeCameraApps() {
        assertEquals("1080p", Resolution(1920, 1080).label)
        assertEquals("4K", Resolution(3840, 2160).label)
        assertEquals("1440×1080", Resolution(1440, 1080).label)
    }
}
