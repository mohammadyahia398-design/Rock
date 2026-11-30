package com.rock.app.core

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.provider.Settings

class PrefsStore(context: Context, name: String) : KeyValueStore {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getLong(key: String, default: Long): Long = prefs.getLong(key, default)

    override fun allLongs(): Map<String, Long> =
        prefs.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()

    @SuppressLint("ApplySharedPref")
    override fun write(puts: Map<String, Long>, removes: Set<String>, sync: Boolean) {
        val editor = prefs.edit()
        removes.forEach { editor.remove(it) }
        puts.forEach { (k, v) -> editor.putLong(k, v) }
        if (sync) editor.commit() else editor.apply()
    }
}

class AndroidTimeSource(private val context: Context) : TimeSource {
    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
    override fun wallClock(): Long = System.currentTimeMillis()
    override fun bootCount(): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
}

/** Shared instances. */
object Rock {
    @Volatile private var clock: TrustedClock? = null

    fun clock(context: Context): TrustedClock =
        clock ?: synchronized(this) {
            clock ?: TrustedClock(
                PrefsStore(context.applicationContext, "rock_trusted_clock"),
                AndroidTimeSource(context.applicationContext)
            ).also { clock = it }
        }

    fun locks(context: Context) =
        LockStore(PrefsStore(context.applicationContext, "rock_lock_policy"), clock(context))

    fun emergency(context: Context) =
        EmergencyAccess(PrefsStore(context.applicationContext, "rock_emergency_v2"), clock(context))
}
