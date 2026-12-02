package com.rock.app.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.rock.app.MainActivity

/** Notification channels and the "Rock stopped" alert, shared by the service and the job. */
object GuardAlerts {
    const val GUARD_CHANNEL = "rock_guard"
    const val ALERT_CHANNEL = "rock_alert"
    const val GUARD_ID = 1001
    const val ALERT_ID = 1002

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(GUARD_CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(GUARD_CHANNEL, "Rock guard", NotificationManager.IMPORTANCE_LOW)
            )
        }
        if (nm.getNotificationChannel(ALERT_CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(ALERT_CHANNEL, "Rock alerts", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    /** Shows the alert for a problem, or clears it when everything is fine. */
    fun update(context: Context, health: AccessibilityStatus.Health) {
        if (health == AccessibilityStatus.Health.OK) clear(context) else show(context, health)
    }

    fun show(context: Context, health: AccessibilityStatus.Health) {
        ensureChannels(context)
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.notify(ALERT_ID, build(context, health))
    }

    fun clear(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(ALERT_ID)
    }

    private fun build(context: Context, health: AccessibilityStatus.Health): Notification {
        val stopped = health == AccessibilityStatus.Health.STOPPED
        val intent = if (stopped) {
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val open = PendingIntent.getActivity(
            context, if (stopped) 2 else 1, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(context, ALERT_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(if (stopped) "Rock stopped working" else "Rock is switched off")
            .setContentText(
                if (stopped) "Tap to reopen Rock and restore your locks."
                else "Turn the accessibility service back on, or your locks will not work."
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
    }
}
