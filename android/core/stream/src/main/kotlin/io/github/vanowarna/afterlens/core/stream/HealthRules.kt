package io.github.vanowarna.afterlens.core.stream

import io.github.vanowarna.afterlens.core.model.CameraFacing
import io.github.vanowarna.afterlens.core.model.DeviceCapabilities
import io.github.vanowarna.afterlens.core.model.HealthCheck
import io.github.vanowarna.afterlens.core.model.HealthItem
import io.github.vanowarna.afterlens.core.model.HealthStatus
import io.github.vanowarna.afterlens.core.model.VideoCodec
import java.util.Locale
import kotlin.math.roundToInt

/** The kind of network an interface name belongs to, for the Diagnostics "Network" row. */
enum class NetworkKind { WIFI, HOTSPOT, USB, ETHERNET, OTHER }

/**
 * The rules behind the Diagnostics "Checks" list (P9): which status each check gets and the
 * technical part of its detail. Pure, so it is unit-tested; the app gathers the facts from
 * Android and passes the few words it shows (from string resources) in [Words].
 */
object HealthRules {
    private const val SEPARATOR = " · "

    /** The words the details use; the defaults are the English resources. */
    data class Words(
        val back: String = "back",
        val front: String = "front",
        val upTo: String = "up to %s",
        val noCamera: String = "no camera",
        val noEncoder: String = "no video encoder",
        val wifi: String = "Wi-Fi",
        val hotspot: String = "hotspot",
        val usb: String = "USB",
        val ethernet: String = "Ethernet",
        val otherNetwork: String = "network",
        val noNetwork: String = "no Wi-Fi",
        val free: String = "free",
        val inUse: String = "%s in use",
        val usedByStream: String = "used by the stream",
        val unrestricted: String = "unrestricted",
        val restricted: String = "restricted",
        val thermalNormal: String = "normal",
        val thermalWarm: String = "warm",
        val thermalHot: String = "hot",
        val thermalCritical: String = "too hot"
    )

    /**
     * "back · up to 4K30": the main camera (back if there is one) and the largest size the
     * encoder takes, at the best frame rate offered there. FAIL without any camera.
     */
    fun camera(caps: DeviceCapabilities, words: Words = Words()): HealthCheck {
        val facing = listOf(CameraFacing.BACK, CameraFacing.FRONT)
            .firstOrNull { caps.camera(it) != null }
            ?: return HealthCheck(HealthItem.CAMERA, HealthStatus.FAIL, words.noCamera)
        val name = if (facing == CameraFacing.BACK) words.back else words.front
        val largest = caps.resolutionsFor(facing).firstOrNull()
        val detail = if (largest == null) {
            name
        } else {
            val fps = caps.fpsFor(facing, largest).maxOrNull()
            val best = largest.label + (fps?.toString().orEmpty())
            name + SEPARATOR + words.upTo.format(best)
        }
        // A camera whose sizes the encoder takes none of cannot stream.
        val status = if (largest == null) HealthStatus.WARN else HealthStatus.OK
        return HealthCheck(HealthItem.CAMERA, status, detail)
    }

    /** "H.264 · H.265". H.264 is required (FAIL without it); H.265 is a bonus. */
    fun encoder(codecs: Set<VideoCodec>, words: Words = Words()): HealthCheck {
        val names = VideoCodec.entries.filter { it in codecs }.map(::codecName)
        return when {
            VideoCodec.H264 in codecs ->
                HealthCheck(HealthItem.ENCODER, HealthStatus.OK, names.joinToString(SEPARATOR))

            names.isNotEmpty() ->
                HealthCheck(HealthItem.ENCODER, HealthStatus.WARN, names.joinToString(SEPARATOR))

            else -> HealthCheck(HealthItem.ENCODER, HealthStatus.FAIL, words.noEncoder)
        }
    }

    /**
     * "Wi-Fi · 192.168.1.42" for the first address viewers can use ([Endpoints.shareable]);
     * FAIL when there is none (streaming needs Wi-Fi, a hotspot, USB or Ethernet).
     */
    fun network(addresses: List<LocalAddress>, words: Words = Words()): HealthCheck {
        val first = Endpoints.shareable(addresses).firstOrNull()
            ?: return HealthCheck(HealthItem.NETWORK, HealthStatus.FAIL, words.noNetwork)
        val kind = when (networkKind(first.interfaceName)) {
            NetworkKind.WIFI -> words.wifi
            NetworkKind.HOTSPOT -> words.hotspot
            NetworkKind.USB -> words.usb
            NetworkKind.ETHERNET -> words.ethernet
            NetworkKind.OTHER -> words.otherNetwork
        }
        return HealthCheck(HealthItem.NETWORK, HealthStatus.OK, kind + SEPARATOR + first.address)
    }

    /** Usual Android interface names: wlan0 (Wi-Fi), ap0/swlan0 (hotspot), rndis0 (USB)… */
    fun networkKind(interfaceName: String): NetworkKind {
        val name = interfaceName.lowercase(Locale.ROOT)
        return when {
            name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") ->
                NetworkKind.HOTSPOT

            name.startsWith("wlan") || name.startsWith("wifi") -> NetworkKind.WIFI

            name.startsWith("rndis") || name.startsWith("usb") || name.startsWith("ncm") ->
                NetworkKind.USB

            name.startsWith("eth") -> NetworkKind.ETHERNET

            else -> NetworkKind.OTHER
        }
    }

    /**
     * "8554 · 8080 free", "8080 in use" or "used by the stream".
     *
     * @param rtspFree whether the RTSP port could be bound (ignored while [streaming])
     * @param httpFree the same for the browser port
     * @param streaming true while Afterlens itself holds the ports: that is OK
     */
    fun ports(
        rtspPort: Int,
        httpPort: Int,
        rtspFree: Boolean,
        httpFree: Boolean,
        streaming: Boolean,
        words: Words = Words()
    ): HealthCheck {
        val both = "$rtspPort$SEPARATOR$httpPort"
        return when {
            streaming ->
                HealthCheck(HealthItem.PORTS, HealthStatus.OK, "$both ${words.usedByStream}")

            rtspFree && httpFree ->
                HealthCheck(HealthItem.PORTS, HealthStatus.OK, "$both ${words.free}")

            // Without RTSP nothing streams; without HTTP only snapshot/MJPEG are missing.
            !rtspFree -> {
                val busy = if (httpFree) "$rtspPort" else both
                HealthCheck(HealthItem.PORTS, HealthStatus.FAIL, words.inUse.format(busy))
            }

            else -> HealthCheck(
                HealthItem.PORTS,
                HealthStatus.WARN,
                words.inUse.format("$httpPort")
            )
        }
    }

    /** OK when Android's battery optimization is off for Afterlens; WARN otherwise. */
    fun battery(ignoringOptimizations: Boolean, words: Words = Words()): HealthCheck =
        if (ignoringOptimizations) {
            HealthCheck(HealthItem.BATTERY, HealthStatus.OK, words.unrestricted)
        } else {
            HealthCheck(HealthItem.BATTERY, HealthStatus.WARN, words.restricted)
        }

    /**
     * "36 °C · normal": the battery temperature (if known) and the thermal status, rated with
     * the same ladder the stream uses ([ThermalLadder]). A null [level] (Android 9 and older)
     * counts as normal.
     */
    fun temperature(level: ThermalLevel?, celsius: Float?, words: Words = Words()): HealthCheck {
        val action = level?.let(ThermalLadder::actionFor) ?: ThermalAction.NOTHING
        val (status, word) = when (action) {
            ThermalAction.NOTHING -> HealthStatus.OK to words.thermalNormal
            ThermalAction.WARN -> HealthStatus.WARN to words.thermalWarm
            ThermalAction.REDUCE -> HealthStatus.FAIL to words.thermalHot
            ThermalAction.STOP -> HealthStatus.FAIL to words.thermalCritical
        }
        val degrees = celsius?.let { "${it.roundToInt()} °C" }
        return HealthCheck(
            HealthItem.TEMPERATURE,
            status,
            listOfNotNull(degrees, word).joinToString(SEPARATOR)
        )
    }

    private fun codecName(codec: VideoCodec): String = when (codec) {
        VideoCodec.H264 -> "H.264"
        VideoCodec.H265 -> "H.265"
    }
}
