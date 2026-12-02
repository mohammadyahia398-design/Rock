package com.rock.app.guard

import android.app.Notification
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
import android.os.SystemClock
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
    private var lastHealth: AccessibilityStatus.Health? = null
    private var missingSince = 0L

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
        GuardAlerts.ensureChannels(this)
        val count = Rock.locks(this).lockedPackages().size
        try {
            val n = buildNotification(count)
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(GuardAlerts.GUARD_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(GuardAlerts.GUARD_ID, n)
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
            GuardAlerts.clear(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return false
        }
        if (packages.size != lastCount) {
            lastCount = packages.size
            nm.notify(GuardAlerts.GUARD_ID, buildNotification(packages.size))
        }
        watchAccessibility()
        val nextMillis = packages.minOf { locks.remainingMillis(it) }.coerceAtLeast(0L)
        handler.postDelayed({ refresh() }, minOf(nextMillis + 500L, WATCHDOG_MILLIS))
        return true
    }

    private fun watchAccessibility() {
        val health = AccessibilityStatus.health(this)
        val now = SystemClock.elapsedRealtime()
        if (health == AccessibilityStatus.Health.OK) missingSince = 0L
        else if (missingSince == 0L) missingSince = now
        val show = when (health) {
            AccessibilityStatus.Health.OK -> false
            AccessibilityStatus.Health.OFF -> true
            AccessibilityStatus.Health.STOPPED -> now - missingSince >= STOPPED_GRACE_MILLIS
        }
        if (show && lastHealth != health) {
            GuardAlerts.show(this, health)
            lastHealth = health
        } else if (health == AccessibilityStatus.Health.OK && lastHealth != null) {
            GuardAlerts.clear(this)
            lastHealth = null
        }
    }

    private fun buildNotification(count: Int): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, GuardAlerts.GUARD_CHANNEL)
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
        if (shutdownRegistered) {
            runCatching { unregisterReceiver(shutdownReceiver) }
            shutdownRegistered = false
        }
        super.onDestroy()
    }

    companion object {
        private const val WATCHDOG_MILLIS = 3_000L
        private const val STOPPED_GRACE_MILLIS = 20_000L
    }
}
