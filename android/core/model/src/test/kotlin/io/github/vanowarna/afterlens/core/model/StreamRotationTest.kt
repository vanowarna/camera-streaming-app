package io.github.vanowarna.afterlens.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamRotationTest {

    @Test
    fun mapsEachScreenRotation() {
        assertEquals(90, StreamRotation.forDisplayRotation(0))
        assertEquals(0, StreamRotation.forDisplayRotation(1))
        assertEquals(270, StreamRotation.forDisplayRotation(2))
        assertEquals(180, StreamRotation.forDisplayRotation(3))
    }

    @Test
    fun portraitIsNinetyOrTwoSeventy() {
        assertTrue(StreamRotation.isPortrait(90))
        assertTrue(StreamRotation.isPortrait(270))
        assertFalse(StreamRotation.isPortrait(0))
        assertFalse(StreamRotation.isPortrait(180))
    }

    @Test
    fun rejectsOddRotations() {
        assertEquals(
            listOf(ConfigError.InvalidRotation(45)),
            StreamConfig(rotationDegrees = 45).validate()
        )
        assertTrue(StreamConfig(rotationDegrees = 270).isValid)
    }
}
