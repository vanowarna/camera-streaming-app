package io.github.vanowarna.afterlens

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.isActive
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The "Afterlens" Quick Settings tile (P9): shows "Live · 2" or "Off" and starts or stops the
 * camera stream from the notification shade.
 *
 * **Stop** stops the stream directly (no foreground-service start is needed for that).
 *
 * **Start** opens the app with [MainActivity.EXTRA_START_STREAM]; the Live screen then runs the
 * START path with the last settings. Starting the camera service from the tile itself is not
 * reliable: Android 14+ only lets an app create a `camera` foreground service while it has a
 * visible activity or one of the documented exemptions (system component, app widget,
 * notification, PendingIntent from a visible app…); a tile click is not on that list, so the
 * service would be refused or get no camera access. Opening the activity with
 * `startActivityAndCollapse` is the documented way for a tile to bring up UI, and the activity
 * is visible when it starts the service, exactly like the START button. Without the camera
 * permission the app simply opens on its permission prompt.
 */
class StreamTileService : TileService() {

    private val container get() = (application as AfterlensApplication).container
    private var listening: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        listening?.cancel()
        listening = MainScope().also { scope ->
            scope.launch { container.streamController.state.collect(::show) }
        }
    }

    override fun onStopListening() {
        listening?.cancel()
        listening = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        if (container.streamController.state.value.isActive) {
            Logger.i(TAG, "Stop from the Quick Settings tile")
            container.streamController.stop()
            return
        }
        // On the lock screen, ask for the unlock first: the app must come to the front.
        if (isLocked) unlockAndRun { openAppToStart() } else openAppToStart()
    }

    private fun openAppToStart() {
        Logger.i(TAG, "Start from the Quick Settings tile: opening the app")
        val intent = Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_START_STREAM, container.startRequests.token)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
        } else {
            startWithIntent(intent)
        }
    }

    /** Android 13 and older: the Intent overload (it throws on 14+ for apps targeting 34+). */
    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun startWithIntent(intent: Intent) {
        startActivityAndCollapse(intent)
    }

    private fun show(state: StreamState) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.app_name)
        tile.state = if (state.isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (state) {
                is StreamState.Live -> getString(R.string.tile_live, state.clients.size)

                is StreamState.Starting, is StreamState.Recovering ->
                    getString(R.string.tile_starting)

                else -> getString(R.string.tile_off)
            }
        }
        tile.updateTile()
    }

    private companion object {
        const val TAG = "Tile"
    }
}
