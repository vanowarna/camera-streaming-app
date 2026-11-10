package io.github.vanowarna.afterlens.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkSettingsEditTest {

    private val defaults = NetworkSettings()

    @Test
    fun showsTheCurrentValues() {
        assertEquals("8554", defaults.text(NetworkField.RTSP_PORT))
        assertEquals("8080", defaults.text(NetworkField.HTTP_PORT))
        assertEquals("4", defaults.text(NetworkField.MAX_VIEWERS))
    }

    @Test
    fun savesAValidPort() {
        assertEquals(
            NetworkEdit.Valid(defaults.copy(rtspPort = 9554)),
            defaults.edit(NetworkField.RTSP_PORT, " 9554 ")
        )
        assertEquals(
            NetworkEdit.Valid(defaults.copy(httpPort = 8081)),
            defaults.edit(NetworkField.HTTP_PORT, "8081")
        )
    }

    @Test
    fun rejectsPortsThatAreNotNumbersOrOutOfRange() {
        val rtsp = NetworkEdit.Invalid(listOf(NetworkSettingsProblem.RTSP_PORT_OUT_OF_RANGE))
        listOf("", "abc", "554", "65536", "-1", "8554x", "123456").forEach {
            assertEquals("'$it'", rtsp, defaults.edit(NetworkField.RTSP_PORT, it))
        }
        assertEquals(
            NetworkEdit.Invalid(listOf(NetworkSettingsProblem.HTTP_PORT_OUT_OF_RANGE)),
            defaults.edit(NetworkField.HTTP_PORT, "80")
        )
    }

    @Test
    fun rejectsAPortTheOtherServerUses() {
        val equal = NetworkEdit.Invalid(listOf(NetworkSettingsProblem.PORTS_EQUAL))
        assertEquals(equal, defaults.edit(NetworkField.RTSP_PORT, "8080"))
        assertEquals(equal, defaults.edit(NetworkField.HTTP_PORT, "8554"))
    }

    @Test
    fun viewersGoFromOneToEight() {
        assertEquals(
            NetworkEdit.Valid(defaults.copy(maxViewers = 1)),
            defaults.edit(NetworkField.MAX_VIEWERS, "1")
        )
        assertEquals(
            NetworkEdit.Valid(defaults.copy(maxViewers = 8)),
            defaults.edit(NetworkField.MAX_VIEWERS, "8")
        )
        val invalid = NetworkEdit.Invalid(listOf(NetworkSettingsProblem.VIEWERS_OUT_OF_RANGE))
        listOf("0", "9", "", "two", "100").forEach {
            assertEquals("'$it'", invalid, defaults.edit(NetworkField.MAX_VIEWERS, it))
        }
    }
}
