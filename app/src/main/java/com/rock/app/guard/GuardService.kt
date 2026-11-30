package com.rock.app.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.rock.app.MainActivity
import com.rock.app.core.Rock

/**
 * Keeps Rock's process alive while at least one lock is active, so the system
 * is less likely to kill the accessibility guard. Stops itself when all locks end.
 */
class GuardService : Service() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val count = Rock.locks(this).lockedPackages().size
        try {
            val n = buildNotification(count)
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, n)
            }
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        return if (refresh()) START_STICKY else START_NOT_STICKY
    }

    /** Updates the notification and schedules the next check. Returns false if it stopped. */
    private fun refresh(): Boolean {
        handler.removeCallbacksAndMessages(null)
        val locks = Rock.locks(this)
        val packages = locks.lockedPackages()
        if (packages.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return false
        }
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(packages.size))
        val nextMillis = packages.minOf { locks.remainingMillis(it) }.coerceAtLeast(0L)
        handler.postDelayed({ refresh() }, nextMillis + 500L)
        return true
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Rock guard", NotificationManager.IMPORTANCE_LOW)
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

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "rock_guard"
        private const val NOTIFICATION_ID = 1001
    }
}
