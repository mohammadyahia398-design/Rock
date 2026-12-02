package com.rock.app.ui

import android.content.Context

/** UI-only metadata: remembers each lock's full length so the lock screen can draw how much is left. */
object LockMeta {
    private const val PREFS = "rock_lock_meta"

    fun saveTotal(context: Context, packageName: String, millis: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong("total:$packageName", millis).apply()
    }

    /** 0 when unknown (locks created before this version). */
    fun total(context: Context, packageName: String): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong("total:$packageName", 0L)
}
