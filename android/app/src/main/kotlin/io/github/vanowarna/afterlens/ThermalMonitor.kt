package io.github.vanowarna.afterlens

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.stream.StreamController
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.ThermalAction
import io.github.vanowarna.afterlens.core.stream.ThermalLadder
import io.github.vanowarna.afterlens.core.stream.ThermalLevel

/**
 * Watches the phone's temperature while streaming (P6-T02, doc 06): warns when warm, lowers
 * frame rate and bitrate when hot, and stops before the system has to. Android 10+ only; older
 * phones have no thermal API.
 */
class ThermalMonitor(private val context: Context, private val controller: StreamController) {
    private var reduced = false
    private var warned = false

    fun start() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        register()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun register() {
        val power = context.getSystemService(PowerManager::class.java) ?: return
        power.addThermalStatusListener(context.mainExecutor) { status -> onStatus(level(status)) }
    }

    private fun onStatus(level: ThermalLevel) {
        val state = controller.state.value
        if (state !is StreamState.Live) {
            if (state is StreamState.Idle) {
                reduced = false
                warned = false
            }
            return
        }
        Logger.i(TAG, "Thermal status $level")
        when (ThermalLadder.actionFor(level)) {
            ThermalAction.NOTHING -> Unit

            ThermalAction.WARN -> if (!warned) {
                warned = true
                notify(R.string.thermal_warm_title, R.string.thermal_warm_body)
            }

            ThermalAction.REDUCE -> if (!reduced) {
                reduced = true
                controller.reconfigure(ThermalLadder.reduce(state.config.video))
                notify(R.string.thermal_hot_title, R.string.thermal_hot_body)
            }

            ThermalAction.STOP -> {
                controller.stop()
                notify(R.string.thermal_critical_title, R.string.thermal_critical_body)
            }
        }
    }

    private fun level(status: Int): ThermalLevel =
        ThermalLevel.entries.getOrElse(status) { ThermalLevel.SHUTDOWN }

    private fun notify(title: Int, body: Int) {
        StreamingService.createChannels(context)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, StreamingService.CHANNEL_ALERTS_ID)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle(context.getString(title))
            .setContentText(context.getString(body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(body)))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(title, notification)
    }

    private companion object {
        const val TAG = "ThermalMonitor"
    }
}
