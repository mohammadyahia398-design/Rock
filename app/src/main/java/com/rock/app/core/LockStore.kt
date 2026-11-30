package com.rock.app.core

import android.content.Context

/**
 * Persistent local policy store. All times are epoch milliseconds.
 * A lock remains active until its absolute expiry time.
 */
class LockStore(context: Context) {
    private val prefs = context.getSharedPreferences("rock_lock_policy", Context.MODE_PRIVATE)

    fun setLock(packageName: String, durationMillis: Long, now: Long = System.currentTimeMillis()) {
        require(packageName.isNotBlank())
        require(durationMillis > 0L)
        prefs.edit().putLong(key(packageName), now + durationMillis).apply()
    }

    fun setLockUntil(packageName: String, expiresAtMillis: Long) {
        require(packageName.isNotBlank())
        prefs.edit().putLong(key(packageName), expiresAtMillis).apply()
    }

    fun unlock(packageName: String) {
        prefs.edit().remove(key(packageName)).apply()
    }

    fun isLocked(packageName: String, now: Long = System.currentTimeMillis()): Boolean {
        val expiry = prefs.getLong(key(packageName), 0L)
        if (expiry <= now) {
            if (expiry != 0L) unlock(packageName)
            return false
        }
        return true
    }

    fun expiry(packageName: String): Long? =
        prefs.getLong(key(packageName), 0L).takeIf { it > 0L }

    fun lockedPackages(now: Long = System.currentTimeMillis()): Set<String> =
        prefs.all.mapNotNull { (key, value) ->
            if (key.startsWith(PREFIX) && value is Long && value > now) {
                key.removePrefix(PREFIX)
            } else null
        }.toSet()

    private fun key(packageName: String) = PREFIX + packageName

    companion object {
        private const val PREFIX = "lock:"
    }
}
