package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.StreamConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPolicyTest {

    @Test
    fun audioIsAac48kMono64k() {
        assertEquals(48_000, AudioPolicy.SAMPLE_RATE_HZ)
        assertFalse(AudioPolicy.STEREO)
        assertEquals(64_000, AudioPolicy.BITRATE_BPS)
    }

    @Test
    fun audioOffNeverTouchesTheMicrophone() {
        listOf(true, false).forEach { granted ->
            listOf(true, false).forEach { canAsk ->
                assertEquals(AudioAtStart.OFF, AudioPolicy.atStart(false, granted, canAsk))
            }
        }
    }

    @Test
    fun audioOnWithPermissionStreamsSound() {
        assertEquals(AudioAtStart.ON, AudioPolicy.atStart(true, granted = true, canAsk = false))
    }

    @Test
    fun audioOnWithoutPermissionAsksFirst() {
        assertEquals(AudioAtStart.ASK, AudioPolicy.atStart(true, granted = false, canAsk = true))
    }

    @Test
    fun audioOnButBlockedStreamsWithoutSound() {
        assertEquals(
            AudioAtStart.WITHOUT_AUDIO,
            AudioPolicy.atStart(true, granted = false, canAsk = false)
        )
    }

    @Test
    fun onlyCameraStreamsWithAudioEnabledUseTheMicrophone() {
        val on = StreamConfig(audioEnabled = true)
        val off = StreamConfig(audioEnabled = false)
        assertTrue(AudioPolicy.usesMicrophone(on, VideoSourceKind.CAMERA))
        assertFalse(AudioPolicy.usesMicrophone(on, VideoSourceKind.SYNTHETIC))
        assertFalse(AudioPolicy.usesMicrophone(off, VideoSourceKind.CAMERA))
        assertFalse(AudioPolicy.usesMicrophone(off, VideoSourceKind.SYNTHETIC))
    }

    @Test
    fun foregroundServiceClaimsMicrophoneOnlyWithAudioAndPermission() {
        assertTrue(AudioPolicy.foregroundMicrophone(streamHasAudio = true, granted = true))
        assertFalse(AudioPolicy.foregroundMicrophone(streamHasAudio = true, granted = false))
        assertFalse(AudioPolicy.foregroundMicrophone(streamHasAudio = false, granted = true))
        assertFalse(AudioPolicy.foregroundMicrophone(streamHasAudio = false, granted = false))
    }

    @Test
    fun micFailureIsRetriedByTheWatchdog() {
        // Another app (a phone call) can hold the microphone for a while; it comes back.
        assertTrue(StreamErrorCode.MIC_UNAVAILABLE.isRecoverable)
    }
}
