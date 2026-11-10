package io.github.vanowarna.afterlens

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PersistableBundle
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.stream.AudioPolicy
import io.github.vanowarna.afterlens.core.stream.KeepAliveTracker
import io.github.vanowarna.afterlens.core.stream.LiveSummary
import io.github.vanowarna.afterlens.core.stream.NotificationThrottle
import io.github.vanowarna.afterlens.core.stream.StreamState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/**
 * The camera foreground service (doc 08 §4, P4-T01). It keeps the process, camera and network
 * alive while the screen is off or the app is swiped away, and shows the ongoing notification
 * with a Stop action.
 *
 * The stream itself stays in [AppContainer.streamController]; this service follows its state and
 * ends when the stream ends (D-83).
 */
class StreamingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null
    private lateinit var locks: KeepAwakeLocks
    private val container get() = (application as AfterlensApplication).container

    override fun onCreate() {
        super.onCreate()
        locks = KeepAwakeLocks(this)
        createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Logger.i(TAG, "Stop from the notification")
            container.streamController.stop()
            // The watcher ends the service once the controller reaches Idle.
            if (watcher == null) stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_COPY_LINK) {
            copyLink()
            // A tap on an old notification after the process restarted: nothing to keep running.
            if (watcher == null) stopSelf()
            return START_NOT_STICKY
        }
        // Claim the microphone type only for a stream with sound, and only with the permission:
        // Android throws if the type is claimed without RECORD_AUDIO (F-05, F-09).
        val microphone = AudioPolicy.foregroundMicrophone(
            streamHasAudio = intent?.getBooleanExtra(EXTRA_AUDIO, false) == true,
            granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
        // Must reach startForeground within a few seconds of startForegroundService.
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(container.streamController.state.value),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    if (microphone) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    } else {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                    }
                } else {
                    0
                }
            )
        } catch (e: RuntimeException) {
            // Android refuses a camera service started from the background or without the
            // camera permission. The stream still runs while the app is on screen.
            Logger.e(TAG, "Could not enter the foreground", e)
            stopSelf()
            return START_NOT_STICKY
        }
        if (watcher == null) watch()
        return START_NOT_STICKY
    }

    private fun watch() {
        locks.acquire()
        container.sessionRecord.markRunning()
        val tracker = KeepAliveTracker(startedAtMillis = System.currentTimeMillis())
        // The live state changes every second (frame rate); re-post at most every 5 s.
        val throttle = NotificationThrottle(TICK_MILLIS)
        val ticks = flow {
            while (true) {
                emit(Unit)
                delay(TICK_MILLIS)
            }
        }
        watcher = scope.launch {
            combine(container.streamController.state, ticks) { state, _ -> state }
                .collect { state ->
                    val now = System.currentTimeMillis()
                    if (tracker.shouldKeepRunning(state, now)) {
                        val content = notificationContent(state)
                        val key = state::class to (state as? StreamState.Live)?.endpoints
                        if (throttle.shouldPost(key, content.toString(), now)) {
                            notificationManager().notify(
                                NOTIFICATION_ID,
                                buildNotification(state, content)
                            )
                        }
                    } else {
                        finish(state)
                    }
                }
        }
    }

    private fun finish(state: StreamState) {
        Logger.i(TAG, "Stream over (${state::class.simpleName}); leaving the foreground")
        container.sessionRecord.markStopped()
        if (state is StreamState.Error) {
            notificationManager().notify(ERROR_NOTIFICATION_ID, buildErrorNotification(state))
        }
        watcher?.cancel()
        watcher = null
        locks.release()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Swiping the app away from Recents does not stop streaming (doc 08 §4). */
    override fun onTaskRemoved(rootIntent: Intent?) {
        Logger.i(TAG, "Task removed; streaming continues")
    }

    /** Android 15+ foreground-service timeout: stop cleanly rather than be killed. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        Logger.w(TAG, "Foreground service timeout ($fgsType); stopping")
        container.streamController.stop()
        stopSelf()
    }

    override fun onDestroy() {
        watcher?.cancel()
        locks.release()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notificationManager() = getSystemService(NotificationManager::class.java)

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** Title "Live · Kitchen" and text "01:24:07 · 2 watching · 1080p30" while live (P9). */
    private fun notificationContent(state: StreamState): Pair<String, String> {
        val name = container.appSettings.cameraName.value
        return when (state) {
            is StreamState.Live -> {
                val watching = resources.getQuantityString(
                    R.plurals.notification_watching,
                    state.clients.size,
                    state.clients.size
                )
                getString(R.string.notification_live_title_named, name) to getString(
                    R.string.notification_live_text,
                    LiveSummary.timer(System.currentTimeMillis() - state.startedAtMillis),
                    watching,
                    LiveSummary.videoLabel(state.config.video)
                )
            }

            is StreamState.Recovering -> name to getString(R.string.notification_recovering)

            else -> name to getString(R.string.notification_starting)
        }
    }

    private fun buildNotification(state: StreamState): Notification =
        buildNotification(state, notificationContent(state))

    private fun buildNotification(state: StreamState, content: Pair<String, String>): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, StreamingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_STREAMING)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle(content.first)
            .setContentText(content.second)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppIntent())
            .addAction(0, getString(R.string.notification_stop), stopIntent)
        if (state is StreamState.Live && state.endpoints.isNotEmpty()) {
            val copyIntent = PendingIntent.getService(
                this,
                2,
                Intent(this, StreamingService::class.java).setAction(ACTION_COPY_LINK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, getString(R.string.notification_copy_link), copyIntent)
        }
        return builder.build()
    }

    /**
     * Notification "Copy link" (P9): puts the first shareable RTSP URL on the clipboard, marked
     * sensitive so Android 13+ hides it in the clipboard preview. Android 13+ confirms the copy
     * itself, so the toast is shown only on older versions (Android's guidance: no duplicate
     * confirmation).
     */
    private fun copyLink() {
        val live = container.streamController.state.value as? StreamState.Live ?: return
        val url = live.endpoints.firstOrNull() ?: return
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(getString(R.string.clip_label_stream_link), url)
        clip.description.extras = PersistableBundle().apply {
            putBoolean(EXTRA_IS_SENSITIVE, true)
        }
        clipboard.setPrimaryClip(clip)
        Logger.i(TAG, "Stream link copied from the notification")
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, R.string.link_copied, Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildErrorNotification(state: StreamState.Error): Notification =
        NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle(getString(R.string.notification_error_title))
            .setContentText(state.error.code.name)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()

    companion object {
        private const val TAG = "StreamingService"
        private const val ACTION_STOP = "io.github.vanowarna.afterlens.action.STOP"
        private const val ACTION_COPY_LINK = "io.github.vanowarna.afterlens.action.COPY_LINK"

        /**
         * ClipDescription.EXTRA_IS_SENSITIVE (API 33); the literal works on every version, as
         * Android's clipboard guide recommends for older ones.
         */
        private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
        private const val EXTRA_AUDIO = "io.github.vanowarna.afterlens.extra.AUDIO"
        private const val CHANNEL_STREAMING = "streaming"
        private const val CHANNEL_ALERTS = "alerts"
        private const val NOTIFICATION_ID = 1
        private const val ERROR_NOTIFICATION_ID = 2
        private const val TICK_MILLIS = 5_000L

        /**
         * Call from the foreground (a tap in the app) together with starting a camera stream.
         * If Android refuses (app not in the foreground), the stream still runs while the app is
         * on screen. [audio] = the stream uses the microphone (adds the microphone type).
         */
        fun start(context: Context, audio: Boolean = false) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, StreamingService::class.java).putExtra(EXTRA_AUDIO, audio)
                )
            } catch (e: IllegalStateException) {
                Logger.e(TAG, "Foreground service refused", e)
            } catch (e: SecurityException) {
                Logger.e(TAG, "Foreground service refused", e)
            }
        }

        internal const val CHANNEL_ALERTS_ID = CHANNEL_ALERTS

        internal fun createChannels(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_STREAMING,
                    context.getString(R.string.channel_streaming),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ALERTS,
                    context.getString(R.string.channel_alerts),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }
}
