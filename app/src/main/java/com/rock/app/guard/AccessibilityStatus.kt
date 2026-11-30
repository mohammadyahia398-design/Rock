package com.rock.app.guard

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

object AccessibilityStatus {
    /** True if Rock's accessibility service is currently enabled in system settings. */
    fun isEnabled(context: Context): Boolean {
        val resolver = context.contentResolver
        if (Settings.Secure.getInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1) return false
        val list = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val mine = ComponentName(context, RockAccessibilityService::class.java)
        return list.split(':').any { ComponentName.unflattenFromString(it) == mine }
    }
}
