package app.g8se

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.IBinder
import android.os.PowerManager
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class BridgeService : Service() {
    private val scope = MainScope()
    private val bridge by lazy { (application as BridgeApp).bridge }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "g8se:bridge")
    }

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(CHANNEL, "Controller bridge", NotificationManager.IMPORTANCE_LOW)
        notifications.createNotificationChannel(channel)
        startForeground(
            NOTIFICATION,
            notification(bridge.state.value),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        scope.launch {
            bridge.state.collectLatest { state ->
                notifications.notify(NOTIFICATION, notification(state))
                keepAwake(!state.visible)
                if (!state.visible) stopWhenUnused(state)
            }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) quit("Stopped by the user")
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) = quit("App closed")

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        keepAwake(false)
        bridge.stop()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun stopWhenUnused(state: BridgeState) {
        if (state.controller != ControllerStatus.Ready) {
            quit("Controller unplugged in the background: stopping")
        } else if (state.host !is HostStatus.Connected) {
            delay(HOST_GRACE)
            quit("No computer for $HOST_GRACE: stopping")
        } else {
            while (bridge.idleTime() < IDLE_LIMIT) delay(1.minutes)
            quit("No input for $IDLE_LIMIT: stopping")
        }
    }

    private fun quit(reason: String) {
        bridge.log.info(reason)
        getSystemService(ActivityManager::class.java).appTasks.forEach { it.finishAndRemoveTask() }
        stopSelf()
    }

    private fun keepAwake(awake: Boolean) {
        if (awake && !wakeLock.isHeld) wakeLock.acquire(WAKE_LIMIT.inWholeMilliseconds)
        if (!awake && wakeLock.isHeld) wakeLock.release()
    }

    private fun notification(state: BridgeState): Notification {
        val host = state.host
        val text =
            when {
                state.controller != ControllerStatus.Ready -> "Controller not connected"
                host is HostStatus.Connected -> "Controller connected to ${host.name}"
                else -> "No computer connected"
            }
        val open =
            PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop =
            PendingIntent.getService(
                this,
                0,
                Intent(this, BridgeService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
        return Notification
            .Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_gamepad)
            .setContentTitle("G8 SE Bridge")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_gamepad), "Stop", stop).build())
            .build()
    }

    companion object {
        private const val CHANNEL = "bridge"
        private const val NOTIFICATION = 1
        private const val ACTION_STOP = "app.g8se.STOP"
        private val HOST_GRACE = 1.minutes
        private val IDLE_LIMIT = 20.minutes
        private val WAKE_LIMIT = 6.hours

        fun start(context: Context) {
            context.startForegroundService(Intent(context, BridgeService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, BridgeService::class.java).setAction(ACTION_STOP))
        }
    }
}
