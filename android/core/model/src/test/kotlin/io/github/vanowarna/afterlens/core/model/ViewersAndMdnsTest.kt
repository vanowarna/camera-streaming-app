package io.github.vanowarna.afterlens.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MdnsNamesTest {

    @Test
    fun usesTheDeviceNameWithThePrefix() {
        assertEquals("Afterlens-Kitchen", MdnsNames.serviceName("Kitchen", "Pixel 7a"))
    }

    @Test
    fun replacesSpacesAndDropsSymbols() {
        assertEquals("Afterlens-Anas-Pixel-7a", MdnsNames.serviceName("Ana's  Pixel 7a!", null))
        assertEquals("Afterlens-Front-door", MdnsNames.serviceName(" Front_door. ", null))
    }

    @Test
    fun fallsBackToTheModelWhenTheNameIsMissingOrUnusable() {
        assertEquals("Afterlens-SM-A515F", MdnsNames.serviceName(null, "SM-A515F"))
        assertEquals("Afterlens-Pixel-7a", MdnsNames.serviceName("   ", "Pixel 7a"))
        assertEquals("Afterlens-Pixel-7a", MdnsNames.serviceName("客厅", "Pixel 7a"))
    }

    @Test
    fun fallsBackToAfterlensWhenNothingIsUsable() {
        assertEquals("Afterlens", MdnsNames.serviceName("", "!!!"))
        assertEquals("Afterlens", MdnsNames.serviceName(null, null))
    }

    @Test
    fun staysWithinOneDnsLabel() {
        val name = MdnsNames.serviceName("a".repeat(100), null)
        assertEquals(MdnsNames.MAX_LENGTH, name.length)
        assertTrue(name.startsWith("Afterlens-a"))
        // Cut right after a hyphen: no trailing hyphen is left.
        val cut = MdnsNames.serviceName("x".repeat(52) + " y", null)
        assertFalse(cut.endsWith("-"))
    }

    @Test
    fun txtPathHasOneLeadingSlash() {
        assertEquals("/live", MdnsNames.rtspTxtPath("live"))
        assertEquals("/live", MdnsNames.rtspTxtPath("/live/"))
    }
}

class FormatDataSizeTest {

    @Test
    fun formatsEachUnit() {
        assertEquals("0 B", formatDataSize(0))
        assertEquals("1023 B", formatDataSize(1023))
        assertEquals("1.0 KB", formatDataSize(1024))
        assertEquals("12.5 KB", formatDataSize(12_800))
        assertEquals("4.5 MB", formatDataSize(4_718_592))
        assertEquals("1.50 GB", formatDataSize(1_610_612_736))
    }

    @Test
    fun clampsNegativeValues() {
        assertEquals("0 B", formatDataSize(-1))
    }
}
