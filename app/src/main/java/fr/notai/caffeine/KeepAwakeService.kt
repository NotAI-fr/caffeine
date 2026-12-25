package fr.notai.caffeine

import android.annotation.SuppressLint
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock

/**
 * Holds the screen on. It only exists while Caffeine is on, so when it is off
 * nothing runs. Being a foreground service keeps it alive with the app closed.
 */
class KeepAwakeService : Service() {

    /** [endsAt] is on the [SystemClock.elapsedRealtime] clock; null means no limit. */
    class Session(private val endsAt: Long?) {
        val leftMs: Long? get() = endsAt?.let { it - SystemClock.elapsedRealtime() }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val timeUp = Runnable { stopSelf() }
    private lateinit var wakeLock: PowerManager.WakeLock

    // With the wake lock held, the screen only goes off when the user turns it off.
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = stopSelf()
    }

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        // An app window with FLAG_KEEP_SCREEN_ON would need the overlay permission, which
        // Android Go phones such as the Redmi A5 don't allow. This lock type is deprecated
        // but is the only way left to keep the screen on over other apps.
        @Suppress("DEPRECATION")
        wakeLock = getSystemService(PowerManager::class.java).newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE,
            "caffeine:screen",
        )
        wakeLock.setReferenceCounted(false)
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), RECEIVER_NOT_EXPORTED)
    }

    @SuppressLint("WakelockTimeout") // Released in onDestroy.
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val endsAt = intent?.getLongExtra(EXTRA_ENDS_AT, 0L)?.takeIf { it > 0 }
        val newSession = Session(endsAt)
        val leftMs = newSession.leftMs
        try {
            startForeground(
                NOTIFICATION_ID,
                notification(leftMs),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } catch (_: ForegroundServiceStartNotAllowedException) {
            stopSelf()
            return START_NOT_STICKY
        }

        // Android may restart the service after killing it. Don't carry on if the time
        // ran out or the screen went off in between.
        val screenOn = getSystemService(PowerManager::class.java).isInteractive
        if (!screenOn || (leftMs != null && leftMs <= 0)) {
            stopSelf()
            return START_NOT_STICKY
        }

        wakeLock.acquire()
        handler.removeCallbacks(timeUp)
        if (leftMs != null) handler.postDelayed(timeUp, leftMs)
        session = newSession
        return START_REDELIVER_INTENT
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeUp)
        unregisterReceiver(screenOff)
        if (wakeLock.isHeld) wakeLock.release()
        session = null
    }

    /** Android requires one. It stays hidden, because the app never asks to show notifications. */
    private fun notification(leftMs: Long?): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW),
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_cup)
            .setContentTitle(getString(R.string.notification_title))
            .apply {
                if (leftMs != null) {
                    setWhen(System.currentTimeMillis() + leftMs)
                    setUsesChronometer(true)
                    setChronometerCountDown(true)
                }
            }
            .build()
    }

    companion object {
        private const val EXTRA_ENDS_AT = "endsAt"
        private const val CHANNEL = "on"
        private const val NOTIFICATION_ID = 1

        /** Called on every change of [session], for the tile while it is visible. */
        var onChange: (() -> Unit)? = null

        /** What is running now, or null when Caffeine is off. Main thread only. */
        var session: Session? = null
            private set(value) {
                field = value
                onChange?.invoke()
            }

        /** Turns Caffeine on, or changes the time if it is on already. */
        fun start(context: Context, minutes: Int) {
            val intent = Intent(context, KeepAwakeService::class.java)
            if (minutes != NO_LIMIT) {
                intent.putExtra(EXTRA_ENDS_AT, SystemClock.elapsedRealtime() + minutes * MINUTE_MS)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KeepAwakeService::class.java))
        }
    }
}
