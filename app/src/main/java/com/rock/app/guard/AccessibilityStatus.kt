package com.rock.app.guard

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

object AccessibilityStatus {
    enum class Health { OK, OFF, STOPPED }

    /** True if Rock's accessibility service is currently enabled in system settings. */
    fun isEnabled(context: Context): Boolean {
        val resolver = context.contentResolver
        if (Settings.Secure.getInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1) return false
        val list = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val mine = ComponentName(context, RockAccessibilityService::class.java)
        return list.split(':').any { ComponentName.unflattenFromString(it) == mine }
    }

    /** True if the system has actually bound the service in this process. */
    fun isRunning(): Boolean = RockAccessibilityService.running

    /**
     * OFF: switched off in settings. STOPPED: enabled in settings but not running
     * (the phone's battery manager killed it, e.g. after a restart).
     */
    fun health(context: Context): Health = when {
        !isEnabled(context) -> Health.OFF
        !isRunning() -> Health.STOPPED
        else -> Health.OK
    }
}
