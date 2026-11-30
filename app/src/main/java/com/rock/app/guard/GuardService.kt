package com.rock.app.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rock.app.MainActivity
import com.rock.app.core.Rock

/**
 * Keeps Rock's process alive while at least one lock is active, saves a clock
 * checkpoint on shutdown, and warns if the accessibility service is switched off
 * during a lock. Stops itself when all locks end.
 */
class GuardService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val shutdownReceiver = ClockReceiver()
    private var shutdownRegistered = false
    private var lastCount = -1
    private var alertShown = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(
            this,
            shutdownReceiver,
            IntentFilter(Intent.ACTION_SHUTDOWN),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        shutdownRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()
        val count = Rock.locks(this).lockedPackages().size
        try {
            val n = buildNotification(count)
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, n)
            }
            lastCount = count
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        return if (refresh()) START_STICKY else START_NOT_STICKY
    }

    /** Updates the notification, checks the accessibility service, schedules the next check. */
    private fun refresh(): Boolean {
        handler.removeCallbacksAndMessages(null)
        val locks = Rock.locks(this)
        val packages = locks.lockedPackages()
        val nm = getSystemService(NotificationManager::class.java)
        if (packages.isEmpty()) {
            nm.cancel(ALERT_ID)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return false
        }
        if (packages.size != lastCount) {
            lastCount = packages.size
            nm.notify(NOTIFICATION_ID, buildNotification(packages.size))
        }
        watchAccessibility(nm)
        val nextMillis = packages.minOf { locks.remainingMillis(it) }.coerceAtLeast(0L)
        handler.postDelayed({ refresh() }, minOf(nextMillis + 500L, WATCHDOG_MILLIS))
        return true
    }

    private fun watchAccessibility(nm: NotificationManager) {
        val enabled = AccessibilityStatus.isEnabled(this)
        if (!enabled && !alertShown) {
            nm.notify(ALERT_ID, buildAlert())
            alertShown = true
        } else if (enabled && alertShown) {
            nm.cancel(ALERT_ID)
            alertShown = false
        }
    }

    private fun ensureChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Rock guard", NotificationManager.IMPORTANCE_LOW)
            )
        }
        if (nm.getNotificationChannel(ALERT_CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(ALERT_CHANNEL_ID, "Rock alerts", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    private fun buildNotification(count: Int): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Rock is guarding")
            .setContentText("$count app(s) locked")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
    }

    private fun buildAlert(): Notification {
        val open = PendingIntent.getActivity(
            this, 1,
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Rock is switched off")
            .setContentText("Turn the accessibility service back on, or your locks will not work.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (shutdownRegistered) {
            runCatching { unregisterReceiver(shutdownReceiver) }
            shutdownRegistered = false
        }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "rock_guard"
        private const val ALERT_CHANNEL_ID = "rock_alert"
        private const val NOTIFICATION_ID = 1001
        private const val ALERT_ID = 1002
        private const val WATCHDOG_MILLIS = 3_000L
    }
}
