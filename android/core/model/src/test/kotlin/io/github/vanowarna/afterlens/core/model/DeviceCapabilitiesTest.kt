package io.github.vanowarna.afterlens.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCapabilitiesTest {

    private val hd = Resolution(1280, 720)
    private val fullHd = Resolution(1920, 1080)
    private val uhd = Resolution(3840, 2160)

    private val back = CameraCapabilities(CameraFacing.BACK, listOf(hd, fullHd, uhd), maxFps = 30)
    private val front = CameraCapabilities(CameraFacing.FRONT, listOf(hd, fullHd), maxFps = 30)

    private fun device(
        vararg cameras: CameraCapabilities,
        encoder: (VideoConfig) -> Boolean = { true }
    ) = DeviceCapabilities(cameras.toList(), encoderSupports = encoder)

    @Test
    fun offersEveryPresetTheCameraAndEncoderCanDo() {
        assertEquals(QualityPreset.entries, device(back, front).presetsFor(CameraFacing.BACK))
        assertEquals(
            listOf(QualityPreset.LOW, QualityPreset.STANDARD, QualityPreset.HIGH),
            device(back, front).presetsFor(CameraFacing.FRONT)
        )
    }

    @Test
    fun hidesPresetsTheEncoderRejects() {
        val noUhdEncoder = device(back) { it.width <= 1920 }
        assertFalse(noUhdEncoder.supports(QualityPreset.ULTRA, CameraFacing.BACK))
        assertTrue(noUhdEncoder.supports(QualityPreset.HIGH, CameraFacing.BACK))
    }

    @Test
    fun hidesPresetsAboveTheCameraFrameRate() {
        val slow = device(back.copy(maxFps = 24))
        assertEquals(listOf(QualityPreset.LOW), slow.presetsFor(CameraFacing.BACK))
    }

    @Test
    fun missingCameraSupportsNothing() {
        val backOnly = device(back)
        assertTrue(backOnly.presetsFor(CameraFacing.FRONT).isEmpty())
        assertNull(backOnly.bestPreset(QualityPreset.LOW, CameraFacing.FRONT))
    }

    @Test
    fun bestPresetFallsBackToTheNextLowerOne() {
        val caps = device(back, front)
        assertEquals(QualityPreset.ULTRA, caps.bestPreset(QualityPreset.ULTRA, CameraFacing.BACK))
        assertEquals(QualityPreset.HIGH, caps.bestPreset(QualityPreset.ULTRA, CameraFacing.FRONT))
    }

    @Test
    fun bestPresetUsesTheLowestWhenNothingBelowWorks() {
        val onlyFullHd = device(back.copy(sizes = listOf(fullHd)))
        assertEquals(
            QualityPreset.STANDARD,
            onlyFullHd.bestPreset(QualityPreset.LOW, CameraFacing.BACK)
        )
    }

    @Test
    fun h265IsHiddenWithoutAnHevcEncoder() {
        // The encoder check alone would say yes; without an HEVC encoder H.265 is still off.
        val caps = device(back, front)
        assertFalse(caps.h265Available)
        assertEquals(listOf(VideoCodec.H264), caps.codecsFor(CameraFacing.BACK))
        assertTrue(caps.resolutionsFor(CameraFacing.BACK, VideoCodec.H265).isEmpty())
        assertTrue(caps.presetsFor(CameraFacing.BACK, VideoCodec.H265).isEmpty())
        val h265 = QualityPreset.LOW.videoFor(VideoCodec.H265)
        assertFalse(caps.supports(h265, CameraFacing.BACK))
        assertFalse(caps.encoderAccepts(h265))
        assertTrue(caps.encoderAccepts(QualityPreset.LOW.video))
    }

    @Test
    fun h265SizesAndFrameRatesFollowTheHevcEncoder() {
        val caps = DeviceCapabilities(
            listOf(back, front),
            encoderSupports = { it.codec == VideoCodec.H264 || (it.width <= 1920 && it.fps <= 25) },
            encoderCodecs = setOf(VideoCodec.H264, VideoCodec.H265)
        )
        assertTrue(caps.h265Available)
        assertEquals(listOf(VideoCodec.H264, VideoCodec.H265), caps.codecsFor(CameraFacing.BACK))
        assertEquals(
            listOf(fullHd, hd),
            caps.resolutionsFor(CameraFacing.BACK, VideoCodec.H265)
        )
        assertEquals(listOf(uhd, fullHd, hd), caps.resolutionsFor(CameraFacing.BACK))
        assertEquals(
            listOf(5, 10, 15, 20, 24, 25),
            caps.fpsFor(CameraFacing.BACK, fullHd, VideoCodec.H265)
        )
        assertEquals(30, caps.fpsFor(CameraFacing.BACK, fullHd).last())
        assertEquals(
            listOf(QualityPreset.LOW, QualityPreset.STANDARD),
            caps.presetsFor(CameraFacing.BACK, VideoCodec.H265)
        )
        assertEquals(QualityPreset.entries, caps.presetsFor(CameraFacing.BACK))
        assertEquals(
            QualityPreset.STANDARD,
            caps.bestPreset(QualityPreset.ULTRA, CameraFacing.BACK, VideoCodec.H265)
        )
        assertTrue(caps.encoderAccepts(QualityPreset.LOW.videoFor(VideoCodec.H265)))
    }

    @Test
    fun h265IsNotOfferedWhenItsEncoderTakesNoCameraSize() {
        val caps = DeviceCapabilities(
            listOf(back),
            encoderSupports = { it.codec == VideoCodec.H264 || it.width <= 512 },
            encoderCodecs = setOf(VideoCodec.H264, VideoCodec.H265)
        )
        assertTrue(caps.h265Available)
        assertEquals(listOf(VideoCodec.H264), caps.codecsFor(CameraFacing.BACK))
    }

    @Test
    fun flippedSwapsCameras() {
        assertEquals(CameraFacing.FRONT, CameraFacing.BACK.flipped())
        assertEquals(CameraFacing.BACK, CameraFacing.FRONT.flipped())
    }
}
