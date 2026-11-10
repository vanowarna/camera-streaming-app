package io.github.vanowarna.afterlens

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import io.github.vanowarna.afterlens.core.model.DeviceCapabilities
import io.github.vanowarna.afterlens.core.model.HealthCheck
import io.github.vanowarna.afterlens.core.stream.Endpoints
import io.github.vanowarna.afterlens.core.stream.HealthRules
import io.github.vanowarna.afterlens.core.stream.StreamController
import io.github.vanowarna.afterlens.core.stream.ThermalLevel
import io.github.vanowarna.afterlens.core.stream.isActive
import java.io.IOException
import java.net.ServerSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Diagnostics "Checks" list (P9): Camera, Encoder, Network, Ports, Battery and
 * Temperature, in that order. The rules are pure ([HealthRules]); this class gathers the facts
 * from Android. Nothing here opens the camera.
 */
class HealthChecker(
    context: Context,
    private val capabilities: () -> DeviceCapabilities,
    private val controller: StreamController,
    private val settings: AppSettings
) {
    private val appContext = context.applicationContext

    /**
     * Runs every check (about 10 ms; it binds the two ports for a moment when not streaming).
     * Call it from a coroutine, for example `LaunchedEffect(Unit) { checks = run() }`.
     */
    suspend fun run(): List<HealthCheck> = withContext(Dispatchers.IO) {
        val words = words()
        val network = settings.network.value
        val streaming = controller.state.value.isActive
        listOf(
            HealthRules.camera(capabilities(), words),
            HealthRules.encoder(capabilities().encoderCodecs, words),
            HealthRules.network(Endpoints.systemIpv4Addresses(), words),
            HealthRules.ports(
                rtspPort = network.rtspPort,
                httpPort = network.httpPort,
                rtspFree = !streaming && isPortFree(network.rtspPort),
                httpFree = !streaming && isPortFree(network.httpPort),
                streaming = streaming,
                words = words
            ),
            HealthRules.battery(isIgnoringBatteryOptimizations(appContext), words),
            HealthRules.temperature(thermalLevel(), batteryCelsius(), words)
        )
    }

    private fun isPortFree(port: Int): Boolean = try {
        ServerSocket(port).use { true }
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    /** Android 10+ only; older phones have no thermal API (null = treated as normal). */
    private fun thermalLevel(): ThermalLevel? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val power = appContext.getSystemService(PowerManager::class.java) ?: return null
        return ThermalLevel.entries.getOrElse(power.currentThermalStatus) { ThermalLevel.SHUTDOWN }
    }

    /** The battery temperature from the sticky battery broadcast (no receiver is kept). */
    private fun batteryCelsius(): Float? {
        val battery: Intent = appContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ) ?: return null
        val tenths = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        return if (tenths == Int.MIN_VALUE) null else tenths / TENTHS
    }

    private fun words() = HealthRules.Words(
        back = appContext.getString(R.string.health_back),
        front = appContext.getString(R.string.health_front),
        upTo = appContext.getString(R.string.health_up_to),
        noCamera = appContext.getString(R.string.health_no_camera),
        noEncoder = appContext.getString(R.string.health_no_encoder),
        wifi = appContext.getString(R.string.health_wifi),
        hotspot = appContext.getString(R.string.health_hotspot),
        usb = appContext.getString(R.string.health_usb),
        ethernet = appContext.getString(R.string.health_ethernet),
        otherNetwork = appContext.getString(R.string.health_other_network),
        noNetwork = appContext.getString(R.string.health_no_network),
        free = appContext.getString(R.string.health_ports_free),
        inUse = appContext.getString(R.string.health_ports_in_use),
        usedByStream = appContext.getString(R.string.health_ports_used_by_stream),
        unrestricted = appContext.getString(R.string.health_battery_unrestricted),
        restricted = appContext.getString(R.string.health_battery_restricted),
        thermalNormal = appContext.getString(R.string.health_thermal_normal),
        thermalWarm = appContext.getString(R.string.health_thermal_warm),
        thermalHot = appContext.getString(R.string.health_thermal_hot),
        thermalCritical = appContext.getString(R.string.health_thermal_critical)
    )

    private companion object {
        const val TENTHS = 10f
    }
}
