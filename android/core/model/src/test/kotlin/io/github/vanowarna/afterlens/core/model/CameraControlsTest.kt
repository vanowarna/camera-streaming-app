package io.github.vanowarna.afterlens.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraControlsTest {

    /** A typical LIMITED/FULL back camera. */
    private val full = CameraControlCapabilities(
        evRange = -6..6,
        evStep = 1f / 3,
        isoRange = 100..3200,
        exposureTimeRangeNs = 100_000L..250_000_000L,
        minFocusDistance = 10f,
        whiteBalanceModes = WhiteBalance.entries.toSet(),
        zoomRange = 1f..8f,
        torch = true,
        aeLock = true,
        awbLock = true
    )

    @Test
    fun defaultsAreAllAuto() {
        val reset = CameraControlSettings.RESET
        assertTrue(reset.isAuto)
        assertEquals(0, reset.evSteps)
        assertFalse(reset.manualExposure)
        assertEquals(FocusMode.AUTO, reset.focusMode)
        assertEquals(WhiteBalance.AUTO, reset.whiteBalance)
        assertEquals(1f, reset.zoomRatio)
        assertFalse(reset.torch)
        assertFalse(reset.copy(torch = true).isAuto)
    }

    @Test
    fun noCapabilitiesMeansNothingToShow() {
        val none = CameraControlCapabilities.NONE
        assertFalse(none.hasAny)
        assertFalse(none.hasEv)
        assertFalse(none.hasManualExposure)
        assertFalse(none.hasManualFocus)
        assertFalse(none.hasWhiteBalance)
        assertFalse(none.hasZoom)
        assertTrue(full.hasAny)
        assertTrue(full.hasManualExposure && full.hasManualFocus && full.hasZoom)
    }

    @Test
    fun unsupportedControlsFallBackToAuto() {
        val wanted = CameraControlSettings(
            evSteps = 3,
            aeLock = true,
            manualExposure = true,
            focusMode = FocusMode.MANUAL,
            focusDistance = 2f,
            whiteBalance = WhiteBalance.CLOUDY,
            awbLock = true,
            zoomRatio = 3f,
            torch = true
        )

        val clamped = wanted.clampTo(CameraControlCapabilities.NONE, fps = 30)

        assertEquals(0, clamped.evSteps)
        assertFalse(clamped.aeLock)
        assertFalse(clamped.manualExposure)
        assertEquals(FocusMode.AUTO, clamped.focusMode)
        assertEquals(WhiteBalance.AUTO, clamped.whiteBalance)
        assertFalse(clamped.awbLock)
        assertEquals(1f, clamped.zoomRatio)
        assertFalse(clamped.torch)
    }

    @Test
    fun valuesAreClampedToTheCameraRanges() {
        val wanted = CameraControlSettings(
            evSteps = 12,
            manualExposure = true,
            iso = 25_600,
            exposureTimeNs = 10L,
            focusMode = FocusMode.MANUAL,
            focusDistance = 50f,
            zoomRatio = 20f
        )

        val clamped = wanted.clampTo(full, fps = 30)

        assertEquals(6, clamped.evSteps)
        assertEquals(3200, clamped.iso)
        assertEquals(100_000L, clamped.exposureTimeNs)
        assertEquals(10f, clamped.focusDistance)
        assertEquals(8f, clamped.zoomRatio)
        assertEquals(-6, wanted.copy(evSteps = -9).clampTo(full, 30).evSteps)
    }

    @Test
    fun shutterIsNeverLongerThanOneFrame() {
        val wanted = CameraControlSettings(manualExposure = true, exposureTimeNs = 40_000_000L)

        assertEquals(33_333_333L, wanted.clampTo(full, fps = 30).exposureTimeNs)
        assertEquals(16_666_666L, wanted.clampTo(full, fps = 60).exposureTimeNs)
        assertEquals(40_000_000L, wanted.clampTo(full, fps = 24).exposureTimeNs)
    }

    @Test
    fun shutterRespectsACameraCappedBelowTheFrameTime() {
        // doc 05 §5: some Samsungs cap the exposure time below 1/fps.
        val capped = full.copy(exposureTimeRangeNs = 100_000L..20_000_000L)
        val wanted = CameraControlSettings(manualExposure = true, exposureTimeNs = 33_000_000L)

        assertEquals(20_000_000L, wanted.clampTo(capped, fps = 30).exposureTimeNs)
        assertEquals(20_000_000L, CameraControlSettings.longestShutterNs(capped, 30))
    }

    @Test
    fun clampKeepsSupportedValues() {
        val wanted = CameraControlSettings(
            evSteps = -2,
            aeLock = true,
            manualExposure = true,
            iso = 800,
            exposureTimeNs = 10_000_000L,
            focusMode = FocusMode.MANUAL,
            focusDistance = 0.5f,
            whiteBalance = WhiteBalance.INCANDESCENT,
            awbLock = true,
            zoomRatio = 2.5f,
            torch = true
        )

        assertEquals(wanted, wanted.clampTo(full, fps = 30))
    }

    @Test
    fun whiteBalancePresetMissingOnThisCameraFallsBackToAuto() {
        val caps = full.copy(whiteBalanceModes = setOf(WhiteBalance.AUTO, WhiteBalance.DAYLIGHT))
        val wanted = CameraControlSettings(whiteBalance = WhiteBalance.FLUORESCENT)

        assertEquals(WhiteBalance.AUTO, wanted.clampTo(caps, 30).whiteBalance)
        assertEquals(
            WhiteBalance.DAYLIGHT,
            wanted.copy(whiteBalance = WhiteBalance.DAYLIGHT).clampTo(caps, 30).whiteBalance
        )
    }

    @Test
    fun fixedFocusCameraHasNoManualFocus() {
        val fixed = full.copy(minFocusDistance = 0f)
        val wanted = CameraControlSettings(focusMode = FocusMode.MANUAL, focusDistance = 1f)

        assertFalse(fixed.hasManualFocus)
        val clamped = wanted.clampTo(fixed, 30)
        assertEquals(FocusMode.AUTO, clamped.focusMode)
        assertEquals(0f, clamped.focusDistance)
    }

    @Test
    fun isoChoicesStayInRange() {
        val values = ProChoices.isoValues(full)
        assertEquals(100, values.first())
        assertEquals(3200, values.last())
        assertTrue(values.contains(400))
        assertEquals(emptyList<Int>(), ProChoices.isoValues(CameraControlCapabilities.NONE))
    }

    @Test
    fun shutterChoicesStopAtTheFrameTime() {
        val at30 = ProChoices.shutterValuesNs(full, fps = 30)
        assertEquals(1_000_000_000L / 8000, at30.first())
        assertEquals(1_000_000_000L / 30, at30.last())
        assertTrue(at30.all { it <= CameraControlSettings.frameDurationNs(30) })

        val at60 = ProChoices.shutterValuesNs(full, fps = 60)
        assertEquals(1_000_000_000L / 60, at60.last())
    }

    @Test
    fun shutter180RuleIsHalfTheFrameTime() {
        assertEquals(1_000_000_000L / 60, ProChoices.shutter180Ns(30))
        assertEquals("1/60", ProChoices.shutterLabel(ProChoices.shutter180Ns(30)))
        assertEquals(
            1_000_000_000L / 60,
            ProChoices.nearest(ProChoices.shutterValuesNs(full, 30), ProChoices.shutter180Ns(30))
        )
    }

    @Test
    fun labelsReadNaturally() {
        assertEquals("1/250", ProChoices.shutterLabel(4_000_000L))
        assertEquals("1 s", ProChoices.shutterLabel(1_000_000_000L))
        assertEquals("0 EV", ProChoices.evLabel(0, 1f / 3))
        assertEquals("+0.7 EV", ProChoices.evLabel(2, 1f / 3))
        assertEquals("−1.0 EV", ProChoices.evLabel(-2, 0.5f))
        assertEquals("∞", ProChoices.focusLabel(0f))
        assertEquals("4 m", ProChoices.focusLabel(0.25f))
        assertEquals("0.5 m", ProChoices.focusLabel(2f))
        assertEquals("0.25 m", ProChoices.focusLabel(4f))
        assertEquals("2.5×", ProChoices.zoomLabel(2.5f))
    }

    @Test
    fun deviceCapabilitiesExposeControlsPerCamera() {
        val device = DeviceCapabilities(
            cameras = listOf(
                CameraCapabilities(CameraFacing.BACK, emptyList(), 30, full),
                CameraCapabilities(CameraFacing.FRONT, emptyList(), 30)
            ),
            encoderSupports = { true }
        )

        assertEquals(full, device.controls(CameraFacing.BACK))
        assertEquals(CameraControlCapabilities.NONE, device.controls(CameraFacing.FRONT))
    }
}
