package io.github.vanowarna.afterlens.core.server

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.MdnsNames

/**
 * Announces the running stream on the local network with mDNS / DNS-SD (F-12), so viewers can
 * find "Afterlens-<device name>" with `avahi-browse -rt _rtsp._tcp`, `dns-sd -B _rtsp._tcp` or an
 * NVR's discovery, without typing an IP address.
 *
 * Uses the platform `NsdManager` (doc 08): the system's mDNS daemon answers the queries, so
 * nothing in the app listens on port 5353. The API 16 `registerService` overload is used on every
 * level (the Executor overload needs API 33).
 *
 * Multicast lock: NsdManager's documentation says that before "T extensions 7" (Android 12 and
 * older, and Android 13 without that update) apps must hold a `WifiManager.MulticastLock` for mDNS
 * to receive packets on Wi-Fi; from T extensions 7 the system handles it only for apps in the
 * foreground. Afterlens runs with the screen off for days, so the lock is held while advertising
 * on every Android version, and released on [stop]. [VERIFY on a phone: screen-off discovery.]
 *
 * Thread-safe: [start], [refresh] and [stop] may come from any thread.
 */
class MdnsAdvertiser(
    context: Context,
    /** The camera name chosen in Settings (P9); null = the phone's name, as before. */
    private val cameraName: () -> String? = { null }
) {

    /** One service to announce, for example `_rtsp._tcp` on 8554 with `path=/live`. */
    data class Service(val type: String, val port: Int, val txt: Map<String, String> = emptyMap())

    private val appContext = context.applicationContext
    private val nsd: NsdManager? = appContext.getSystemService(NsdManager::class.java)
    private val multicastLock: WifiManager.MulticastLock? =
        appContext.getSystemService(WifiManager::class.java)
            ?.createMulticastLock("afterlens:mdns")
            ?.apply { setReferenceCounted(false) }

    private val lock = Any()
    private var services: List<Service> = emptyList()
    private val registrations = mutableListOf<Registration>()

    /** Announces [newServices] until [stop], replacing anything announced before. */
    fun start(newServices: List<Service>) {
        synchronized(lock) {
            unregisterAll()
            services = newServices
            if (newServices.isEmpty()) return
            runCatching { if (multicastLock?.isHeld == false) multicastLock.acquire() }
                .onFailure { Logger.w(TAG, "No multicast lock", it) }
            registerAll()
        }
    }

    /** Announces the same services again, for example after the Wi-Fi network changed. */
    fun refresh() {
        synchronized(lock) {
            if (services.isEmpty()) return
            Logger.i(TAG, "Network changed; announcing again")
            unregisterAll()
            registerAll()
        }
    }

    fun stop() {
        synchronized(lock) {
            if (services.isEmpty()) return
            services = emptyList()
            unregisterAll()
            runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
        }
    }

    private fun registerAll() {
        val manager = nsd
        if (manager == null) {
            Logger.w(TAG, "No NsdManager; not announcing")
            return
        }
        // Read each time: the user may have renamed the camera or the phone since the last stream.
        val name = MdnsNames.serviceName(cameraName() ?: deviceName(), Build.MODEL)
        services.forEach { service ->
            val registration = Registration(service.type)
            try {
                val info = NsdServiceInfo().apply {
                    serviceName = name
                    serviceType = service.type
                    port = service.port
                    service.txt.forEach { (key, value) -> setAttribute(key, value) }
                }
                manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, registration)
                registrations += registration
            } catch (e: RuntimeException) {
                // IllegalArgumentException for a bad name or TXT entry; never stop the stream.
                Logger.w(TAG, "Could not announce ${service.type}", e)
            }
        }
    }

    private fun unregisterAll() {
        val manager = nsd ?: return
        registrations.forEach { registration ->
            // Throws if the registration already failed or ended; nothing left to undo then.
            runCatching { manager.unregisterService(registration) }
        }
        registrations.clear()
    }

    /** The name from Settings → About phone; not set on every phone. */
    private fun deviceName(): String? = runCatching {
        Settings.Global.getString(appContext.contentResolver, Settings.Global.DEVICE_NAME)
    }.getOrNull()

    /** NsdManager needs a new listener object for each registration. */
    private class Registration(private val type: String) : NsdManager.RegistrationListener {
        override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
            // The system may rename on a clash, for example "Afterlens-Kitchen (2)".
            Logger.i(TAG, "Registered ${serviceInfo.serviceName} $type")
        }

        override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
            Logger.w(TAG, "Registration of $type failed (error $errorCode)")
        }

        override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
            Logger.i(TAG, "Unregistered $type")
        }

        override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
            Logger.w(TAG, "Unregistration of $type failed (error $errorCode)")
        }
    }

    private companion object {
        const val TAG = "Mdns"
    }
}
