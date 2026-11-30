package com.rock.app.core

import android.content.Context

/**
 * One emergency grant every 15 minutes. Each grant lasts exactly 5 minutes.
 * Cooldown is measured from the grant start, so the next grant becomes
 * available 10 minutes after the previous 5-minute session ends.
 */
class EmergencyAccess(context: Context) {
    private val prefs = context.getSharedPreferences("rock_emergency_access", Context.MODE_PRIVATE)

    fun canStart(now: Long = System.currentTimeMillis()): Boolean {
        val lastStart = prefs.getLong(KEY_LAST_START, 0L)
        return lastStart == 0L || now - lastStart >= COOLDOWN_MILLIS
    }

    fun start(now: Long = System.currentTimeMillis()): Boolean {
        if (!canStart(now)) return false
        prefs.edit().putLong(KEY_LAST_START, now).putLong(KEY_ACTIVE_UNTIL, now + WINDOW_MILLIS).apply()
        return true
    }

    fun isActive(now: Long = System.currentTimeMillis()): Boolean =
        prefs.getLong(KEY_ACTIVE_UNTIL, 0L) > now

    fun activeUntil(): Long = prefs.getLong(KEY_ACTIVE_UNTIL, 0L)

    fun nextAvailableAt(): Long {
        val lastStart = prefs.getLong(KEY_LAST_START, 0L)
        return if (lastStart == 0L) 0L else lastStart + COOLDOWN_MILLIS
    }

    companion object {
        const val WINDOW_MILLIS = 5 * 60 * 1000L
        const val COOLDOWN_MILLIS = 15 * 60 * 1000L
        private const val KEY_LAST_START = "last_start"
        private const val KEY_ACTIVE_UNTIL = "active_until"
    }
}
