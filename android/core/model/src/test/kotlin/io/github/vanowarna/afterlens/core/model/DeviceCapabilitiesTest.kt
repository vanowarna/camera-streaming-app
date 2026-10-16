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
    ) = DeviceCapabilities(cameras.toList(), encoder)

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
    fun flippedSwapsCameras() {
        assertEquals(CameraFacing.FRONT, CameraFacing.BACK.flipped())
        assertEquals(CameraFacing.BACK, CameraFacing.FRONT.flipped())
    }
}
