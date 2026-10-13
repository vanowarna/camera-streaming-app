package io.github.vanowarna.afterlens.core.common

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RedactorTest {

    @After
    fun tearDown() {
        Logger.install()
        Logger.minLevel = LogLevel.DEBUG
    }

    @Test
    fun masksPasswordInRtspUrl() {
        assertEquals(
            "play rtsp://cam:***@192.168.1.50:8554/live",
            Redactor.redact("play rtsp://cam:s3cretPw@192.168.1.50:8554/live")
        )
    }

    @Test
    fun masksAuthorizationHeaders() {
        val request =
            "DESCRIBE rtsp://h/live RTSP/1.0\r\nAuthorization: Basic Y2FtOnNlY3JldA==\r\nCSeq: 2"
        assertEquals(
            "DESCRIBE rtsp://h/live RTSP/1.0\r\nAuthorization: ***\r\nCSeq: 2",
            Redactor.redact(request)
        )
    }

    @Test
    fun masksPasswordFields() {
        assertEquals("password=*** user=cam", Redactor.redact("password=hunter2 user=cam"))
        assertEquals("{\"password\":\"***\"}", Redactor.redact("{\"password\":\"hunter2\"}"))
    }

    @Test
    fun leavesNormalTextAlone() {
        val text = "Server started on 192.168.1.50:8554, 2 clients"
        assertEquals(text, Redactor.redact(text))
    }

    @Test
    fun loggerNeverPassesSecretsToSinks() {
        val lines = mutableListOf<String>()
        Logger.install({ _, _, message, _ -> lines += message })
        Logger.i("Test", "client url rtsp://cam:topsecret@10.0.0.2:8554/live password=topsecret")
        assertEquals(1, lines.size)
        assertFalse(lines.single().contains("topsecret"))
    }

    @Test
    fun loggerDropsMessagesBelowMinLevel() {
        val lines = mutableListOf<String>()
        Logger.install({ _, _, message, _ -> lines += message })
        Logger.minLevel = LogLevel.WARN
        Logger.d("Test", "hidden")
        Logger.w("Test", "shown")
        assertEquals(listOf("shown"), lines)
    }
}
