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
    fun suggestedBitrateForH265IsAbout60PercentOfH264() {
        val h265 = VideoCodec.H265
        assertEquals(3_000_000, VideoChoices.suggestedBitrate(1920, 1080, 25, h265))
        assertEquals(1_500_000, VideoChoices.suggestedBitrate(1280, 720, 30, h265))
        assertEquals(2_000_000, VideoChoices.suggestedBitrate(1280, 720, 30))
        assertEquals(12_000_000, VideoChoices.suggestedBitrate(3840, 2160, 30, h265))
        assertEquals(20_000_000, VideoChoices.suggestedBitrate(3840, 2160, 30))
        assertEquals(
            VideoChoices.suggestedBitrate(1920, 1080, 30),
            VideoChoices.suggestedBitrate(1920, 1080, 30, VideoCodec.H264)
        )
    }

    @Test
    fun presetsGetALowerBitrateWithH265() {
        assertEquals(
            listOf(1_000_000, 3_000_000, 4_000_000, 10_000_000),
            QualityPreset.entries.map { it.videoFor(VideoCodec.H265).bitrateBps }
        )
        QualityPreset.entries.forEach { preset ->
            assertEquals(preset.video, preset.videoFor(VideoCodec.H264))
            val h265 = preset.videoFor(VideoCodec.H265)
            assertEquals(VideoCodec.H265, h265.codec)
            assertEquals(preset.video.copy(codec = h265.codec, bitrateBps = h265.bitrateBps), h265)
        }
    }

    @Test
    fun switchingCodecKeepsSizeAndFpsTheEncoderAllows() {
        val video = VideoConfig(1920, 1080, 25, 4_000_000, 2)
        val sizes = listOf(Resolution(1920, 1080), Resolution(1280, 720))
        val moved = VideoChoices.withCodec(video, VideoCodec.H265, sizes) { VideoChoices.fps }
        assertEquals(video.copy(codec = VideoCodec.H265, bitrateBps = 3_000_000), moved)
    }

    @Test
    fun switchingCodecFallsBackToASmallerSizeAndLowerFps() {
        val video = VideoConfig(3840, 2160, 30, 20_000_000, 1)
        val sizes = listOf(Resolution(1920, 1080), Resolution(1280, 720))
        val moved = VideoChoices.withCodec(video, VideoCodec.H265, sizes) { size ->
            if (size.width > 1280) listOf(15, 24, 25) else listOf(15, 30)
        }
        assertEquals(
            VideoConfig(1920, 1080, 25, 3_000_000, 1, VideoCodec.H265),
            moved
        )
        // Back to H.264 with every size allowed: the bitrate goes up again.
        val back = VideoChoices.withCodec(moved, VideoCodec.H264, sizes) { listOf(25, 30) }
        assertEquals(moved.copy(codec = VideoCodec.H264, bitrateBps = 4_000_000), back)
    }

    @Test
    fun switchingCodecUsesTheSmallestSizeWhenAllAreBigger() {
        val video = VideoConfig(640, 480, 5, 500_000, 2)
        val sizes = listOf(Resolution(1920, 1080), Resolution(1280, 720))
        val moved = VideoChoices.withCodec(video, VideoCodec.H265, sizes) { listOf(15) }
        assertEquals(Resolution(1280, 720), Resolution(moved.width, moved.height))
        assertEquals(15, moved.fps)
    }

    @Test
    fun labelsReadLikeCameraApps() {
        assertEquals("1080p", Resolution(1920, 1080).label)
        assertEquals("4K", Resolution(3840, 2160).label)
        assertEquals("1440×1080", Resolution(1440, 1080).label)
    }
}
