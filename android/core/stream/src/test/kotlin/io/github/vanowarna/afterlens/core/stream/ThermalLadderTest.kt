package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.QualityPreset
import org.junit.Assert.assertEquals
import org.junit.Test

class ThermalLadderTest {

    @Test
    fun mapsAndroidLevelsToActions() {
        assertEquals(ThermalAction.NOTHING, ThermalLadder.actionFor(ThermalLevel.LIGHT))
        assertEquals(ThermalAction.WARN, ThermalLadder.actionFor(ThermalLevel.MODERATE))
        assertEquals(ThermalAction.REDUCE, ThermalLadder.actionFor(ThermalLevel.SEVERE))
        assertEquals(ThermalAction.STOP, ThermalLadder.actionFor(ThermalLevel.CRITICAL))
        assertEquals(ThermalAction.STOP, ThermalLadder.actionFor(ThermalLevel.SHUTDOWN))
    }

    @Test
    fun reduceCapsFpsAndHalvesBitrate() {
        val reduced = ThermalLadder.reduce(QualityPreset.HIGH.video)
        assertEquals(15, reduced.fps)
        assertEquals(3_000_000, reduced.bitrateBps)
        assertEquals(1920, reduced.width)
    }

    @Test
    fun reduceNeverGoesBelowTheFloorOrRaisesBitrate() {
        val tiny = QualityPreset.LOW.video.copy(bitrateBps = 600_000, fps = 10)
        val reduced = ThermalLadder.reduce(tiny)
        assertEquals(500_000, reduced.bitrateBps)
        assertEquals(10, reduced.fps)
        val already = tiny.copy(bitrateBps = 400_000)
        assertEquals(400_000, ThermalLadder.reduce(already).bitrateBps)
    }
}
