package io.github.vanowarna.afterlens.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AfterlensVersionTest {

    @Test
    fun baseCodeFollowsD44() {
        assertEquals(10000, AfterlensVersion.baseCode(1, 0, 0))
        assertEquals(10203, AfterlensVersion.baseCode(1, 2, 3))
        assertEquals(100, AfterlensVersion.baseCode(0, 1, 0))
    }

    @Test
    fun finalReleaseUsesSuffix99() {
        val v = AfterlensVersion.parse("1.0.0")
        assertEquals("1.0.0", v.name)
        assertEquals(1_000_099, v.code)
        assertEquals(1_020_399, AfterlensVersion.parse("1.2.3").code)
    }

    @Test
    fun releaseCandidateUsesItsNumber() {
        val v = AfterlensVersion.parse("1.0.0-rc.1")
        assertEquals("1.0.0-rc.1", v.name)
        assertEquals(1_000_001, v.code)
        assertEquals(1_000_098, AfterlensVersion.parse("1.0.0-rc.98").code)
    }

    @Test
    fun versionCodesOrderLikeTheReleases() {
        val ordered = listOf(
            "0.0.0-dev", "0.9.9", "1.0.0-rc.1", "1.0.0-rc.2", "1.0.0-rc.10", "1.0.0",
            "1.0.1-rc.1", "1.0.1", "1.1.0", "2.0.0-rc.1", "2.0.0"
        ).map { AfterlensVersion.parse(it).code }
        assertEquals(ordered.sorted(), ordered)
        assertEquals(ordered.size, ordered.toSet().size)
    }

    @Test
    fun largestVersionFitsPlayLimit() {
        assertTrue(AfterlensVersion.parse("2099.99.99").code <= 2_100_000_000)
    }

    @Test
    fun devStateIsCodeOne() {
        assertSame(AfterlensVersion.DEV, AfterlensVersion.parse("0.0.0-dev"))
        assertEquals(1, AfterlensVersion.DEV.code)
        assertSame(AfterlensVersion.DEV, AfterlensVersion.checkLiteral("0.0.0-dev", 1))
    }

    @Test
    fun literalCodeMustMatchLiteralName() {
        assertEquals(1_000_099, AfterlensVersion.checkLiteral("1.0.0", 1_000_099).code)
        assertEquals(1_000_001, AfterlensVersion.checkLiteral("1.0.0-rc.1", 1_000_001).code)
        // D-44's original number for 1.0.0 is not valid any more.
        assertMismatch { AfterlensVersion.checkLiteral("1.0.0", 10000) }
        assertMismatch { AfterlensVersion.checkLiteral("1.0.0-rc.2", 1_000_001) }
        assertMismatch { AfterlensVersion.checkLiteral("0.0.0-dev", 2) }
    }

    @Test
    fun tagMustEqualLiteralName() {
        AfterlensVersion.checkTag(null, "0.0.0-dev")
        AfterlensVersion.checkTag("", "0.0.0-dev")
        AfterlensVersion.checkTag("1.0.0-rc.1", "1.0.0-rc.1")
        AfterlensVersion.checkTag(" 1.0.0\n", "1.0.0")
        assertMismatch { AfterlensVersion.checkTag("1.0.0", "1.0.0-rc.1") }
        assertMismatch { AfterlensVersion.checkTag("1.0.0", "0.0.0-dev") }
    }

    @Test
    fun rejectsMalformedVersions() {
        listOf(
            "v1.0.0", "1.0", "1.0.0.0", "1.0.0-beta.1", "1.0.0-rc", "1.0.0-rc.0", "1.0.0-rc1",
            "01.0.0", "1.00.0", "1.0.0-RC.1", "1.0.0+build", "", "latest", "0.1.0-dev"
        ).forEach { assertRejected(it) }
    }

    @Test
    fun rejectsOutOfRangeParts() {
        listOf("2100.0.0", "1.100.0", "1.0.100", "1.0.0-rc.99", "1.0.0-rc.999999999").forEach {
            assertRejected(it)
        }
    }

    private fun assertRejected(version: String) {
        try {
            AfterlensVersion.parse(version)
            fail("Expected '$version' to be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("'$version'"))
        }
    }

    private fun assertMismatch(block: () -> Unit) {
        try {
            block()
            fail("Expected a version mismatch")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("app/build.gradle.kts"))
        }
    }
}
