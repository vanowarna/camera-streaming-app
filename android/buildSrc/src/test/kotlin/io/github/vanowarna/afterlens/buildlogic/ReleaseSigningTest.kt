package io.github.vanowarna.afterlens.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ReleaseSigningTest {

    private val all = mapOf(
        ReleaseSigning.KEYSTORE to "/tmp/release.jks",
        ReleaseSigning.KEYSTORE_PASSWORD to "store-secret",
        ReleaseSigning.KEY_ALIAS to "afterlens",
        ReleaseSigning.KEY_PASSWORD to "key-secret"
    )

    @Test
    fun noVariablesMeansUnsigned() {
        assertNull(ReleaseSigning.fromEnvironment { null })
    }

    @Test
    fun emptyVariablesCountAsMissing() {
        // GitHub expands a secret that does not exist to an empty string.
        assertNull(ReleaseSigning.fromEnvironment { "" })
    }

    @Test
    fun allVariablesGiveASigningConfig() {
        val signing = ReleaseSigning.fromEnvironment(all::get)!!
        assertEquals("/tmp/release.jks", signing.storeFile)
        assertEquals("store-secret", signing.storePassword)
        assertEquals("afterlens", signing.keyAlias)
        assertEquals("key-secret", signing.keyPassword)
    }

    @Test
    fun partialConfigurationFailsAndNamesTheMissingVariables() {
        val partial = all - ReleaseSigning.KEY_PASSWORD - ReleaseSigning.KEY_ALIAS
        try {
            ReleaseSigning.fromEnvironment(partial::get)
            fail("Expected a partial signing configuration to fail")
        } catch (e: IllegalStateException) {
            assertTrue(
                e.message!!.contains(
                    "missing: ${ReleaseSigning.KEY_ALIAS}, ${ReleaseSigning.KEY_PASSWORD}"
                )
            )
            assertFalse(e.message!!.contains("store-secret"))
        }
    }

    @Test
    fun toStringHidesPasswords() {
        val text = ReleaseSigning.fromEnvironment(all::get).toString()
        assertFalse(text.contains("store-secret"))
        assertFalse(text.contains("key-secret"))
    }
}
