package io.github.vanowarna.afterlens.feature.live

import io.github.vanowarna.afterlens.core.model.CameraControlCapabilities
import io.github.vanowarna.afterlens.core.model.QualityPreset
import io.github.vanowarna.afterlens.core.model.VideoCodec
import io.github.vanowarna.afterlens.core.model.ViewerInfo
import io.github.vanowarna.afterlens.core.model.WhiteBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SheetLogicTest {

    private val allPresets = QualityPreset.entries.toList()

    @Test
    fun presetSegmentsFollowTheSupportedPresets() {
        assertEquals(
            listOf(
                VideoPresetChoice.SAVER,
                VideoPresetChoice.BALANCED,
                VideoPresetChoice.SHARP,
                VideoPresetChoice.CUSTOM
            ),
            VideoPresetChoice.available(allPresets)
        )
        assertEquals(
            listOf(VideoPresetChoice.SAVER, VideoPresetChoice.CUSTOM),
            VideoPresetChoice.available(listOf(QualityPreset.LOW))
        )
    }

    @Test
    fun wheelsMatchingAPresetSelectIt() {
        assertEquals(
            VideoPresetChoice.SHARP,
            VideoPresetChoice.matching(QualityPreset.HIGH.video, allPresets)
        )
        assertEquals(
            VideoPresetChoice.BALANCED,
            VideoPresetChoice.matching(
                QualityPreset.STANDARD.videoFor(VideoCodec.H265),
                allPresets
            )
        )
    }

    @Test
    fun wheelsThatDifferSelectCustom() {
        val edited = QualityPreset.HIGH.video.copy(keyframeIntervalSeconds = 2)
        assertEquals(VideoPresetChoice.CUSTOM, VideoPresetChoice.matching(edited, allPresets))
        // 4K has no segment of its own.
        assertEquals(
            VideoPresetChoice.CUSTOM,
            VideoPresetChoice.matching(QualityPreset.ULTRA.video, allPresets)
        )
        // A preset the camera lacks is not matched.
        assertEquals(
            VideoPresetChoice.CUSTOM,
            VideoPresetChoice.matching(QualityPreset.HIGH.video, listOf(QualityPreset.LOW))
        )
    }

    @Test
    fun formatsBitratesAndRates() {
        assertEquals("6.0", bitrateWheelLabel(6_000_000))
        assertEquals("0.5", bitrateWheelLabel(500_000))
        assertEquals("18.4 Mb/s", formatRate(18_400_000))
        assertEquals("0.0 Mb/s", formatRate(-5))
    }

    @Test
    fun viewerMetaShowsProtocolTimeAndData() {
        val viewer = ViewerInfo(
            id = "rtsp-1",
            address = "192.168.1.20",
            protocol = ViewerInfo.RTSP_TCP,
            connectedAtMillis = 0,
            bytesSent = 3_328_599_654
        )
        assertEquals("RTSP/TCP · 1:12:40 · 3.10 GB", viewerMeta(viewer, 4_360_000))
        val web = viewer.copy(protocol = ViewerInfo.HTTP, bytesSent = 512)
        assertEquals("MJPEG · 4:05 · 512 B", viewerMeta(web, 245_000))
        assertEquals(true, isWebViewer(web))
        assertEquals(false, isWebViewer(viewer))
    }

    @Test
    fun uploadRateCountsViewersPresentInBothPolls() {
        val a = ViewerInfo("a", "10.0.0.2", ViewerInfo.RTSP_TCP, 0, 2_000_000)
        val b = ViewerInfo("b", "10.0.0.3", ViewerInfo.HTTP, 0, 1_000_000)
        val newcomer = ViewerInfo("c", "10.0.0.4", ViewerInfo.RTSP_UDP, 0, 9_999_999)
        val rate = uploadRateBps(
            previousBytes = mapOf("a" to 1_000_000L, "b" to 500_000L),
            previousAtMillis = 1_000,
            current = listOf(a, b, newcomer),
            nowMillis = 2_000
        )
        assertEquals(12_000_000L, rate)
    }

    @Test
    fun uploadRateIsUnknownWithoutAnEarlierPoll() {
        val a = ViewerInfo("a", "10.0.0.2", ViewerInfo.RTSP_TCP, 0, 2_000_000)
        assertNull(uploadRateBps(emptyMap(), 0, listOf(a), 1_000))
        assertNull(uploadRateBps(mapOf("a" to 0L), 1_000, listOf(a), 1_000))
    }

    @Test
    fun histogramToneFindsTheBusiestThird() {
        assertNull(histogramTone(IntArray(16)))
        assertEquals(HistogramTone.DARK, histogramTone(IntArray(16) { if (it < 3) 10 else 0 }))
        assertEquals(HistogramTone.BRIGHT, histogramTone(IntArray(16) { if (it > 12) 10 else 0 }))
        assertEquals(HistogramTone.MIDTONES, histogramTone(IntArray(16) { 1 }))
    }

    @Test
    fun proStripShowsOnlySupportedControls() {
        assertEquals(emptyList<ProControl>(), availableProControls(CameraControlCapabilities.NONE))
        val front = CameraControlCapabilities(evRange = -6..6, evStep = 1f / 3f)
        assertEquals(listOf(ProControl.EV), availableProControls(front))
        val back = CameraControlCapabilities(
            evRange = -6..6,
            evStep = 1f / 3f,
            isoRange = 100..3200,
            exposureTimeRangeNs = 10_000L..100_000_000L,
            minFocusDistance = 10f,
            whiteBalanceModes = setOf(WhiteBalance.AUTO, WhiteBalance.DAYLIGHT),
            zoomRange = 1f..8f
        )
        assertEquals(ProControl.entries.toList(), availableProControls(back))
    }

    @Test
    fun evTextUsesSignsAndOneDecimal() {
        assertEquals("0", evValueText(0, 1f / 3f))
        assertEquals("+0.7", evValueText(2, 1f / 3f))
        assertEquals("−1.3", evValueText(-4, 1f / 3f))
        assertEquals(3, evMajorEvery(1f / 3f))
        assertEquals(2, evMajorEvery(0.5f))
        assertEquals(1, evMajorEvery(0f))
    }
}
