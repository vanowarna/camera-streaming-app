package io.github.vanowarna.afterlens.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamConfigTest {

    @Test
    fun allPresetsAreValid() {
        QualityPreset.entries.forEach { preset ->
            assertTrue("$preset should be valid", preset.video.validate().isEmpty())
        }
    }

    @Test
    fun defaultConfigUsesStandardPresetPort8554AndNoAudio() {
        val config = StreamConfig()
        assertEquals(QualityPreset.STANDARD.video, config.video)
        assertEquals(8554, config.server.rtspPort)
        assertEquals("live", config.server.path)
        assertEquals(false, config.audioEnabled)
        assertTrue(config.isValid)
    }

    @Test
    fun rejectsOddDimensions() {
        val errors = QualityPreset.LOW.video.copy(width = 1279).validate()
        assertEquals(listOf(ConfigError.OddDimension(1279, 720)), errors)
    }

    @Test
    fun rejectsOutOfRangeFpsBitrateAndKeyframe() {
        val errors = QualityPreset.LOW.video.copy(
            fps = 0,
            bitrateBps = 10,
            keyframeIntervalSeconds = 0
        ).validate()
        assertEquals(
            listOf(
                ConfigError.FpsOutOfRange(0),
                ConfigError.BitrateOutOfRange(10),
                ConfigError.KeyframeIntervalOutOfRange(0)
            ),
            errors
        )
    }

    @Test
    fun rejectsPrivilegedPort() {
        assertEquals(
            listOf(ConfigError.PortOutOfRange(554)),
            ServerConfig(rtspPort = 554).validate()
        )
    }

    @Test
    fun httpPortDefaultsTo8080AndMustDifferFromRtsp() {
        assertEquals(8080, ServerConfig().httpPort)
        assertEquals(
            listOf(ConfigError.PortOutOfRange(8554)),
            ServerConfig(httpPort = 8554).validate()
        )
        assertEquals(
            listOf(ConfigError.PortOutOfRange(80)),
            ServerConfig(httpPort = 80).validate()
        )
    }

    @Test
    fun rejectsPathTraversalAndEmptyPath() {
        assertEquals(
            listOf(ConfigError.InvalidPath("../live")),
            ServerConfig(path = "../live").validate()
        )
        assertEquals(listOf(ConfigError.InvalidPath("")), ServerConfig(path = "").validate())
    }

    @Test
    fun rejectsTooManyClients() {
        assertEquals(
            listOf(ConfigError.MaxClientsOutOfRange(11)),
            ServerConfig(maxClients = 11).validate()
        )
    }
}
