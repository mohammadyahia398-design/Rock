package com.rock.app.guard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.rock.app.LockScreenActivity
import com.rock.app.core.EmergencyAccess
import com.rock.app.core.LockStore

/**
 * Foreground-app guard. User must explicitly enable Rock in Android Accessibility settings.
 * OEM battery management may stop this service; this is validated on-device later.
 */
class RockAccessibilityService : AccessibilityService() {
    private lateinit var locks: LockStore
    private lateinit var emergency: EmergencyAccess
    private var lastBlockedPackage: String? = null
    private var lastPromptAt: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        locks = LockStore(this)
        emergency = EmergencyAccess(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName || packageName == "com.android.systemui") return
        if (!::locks.isInitialized || !::emergency.isInitialized) return

        val now = System.currentTimeMillis()
        if (!locks.isLocked(packageName, now) || emergency.isActive(now)) return

        // Avoid opening repeated lock screens for a stream of events from the same app.
        if (lastBlockedPackage == packageName && now - lastPromptAt < PROMPT_THROTTLE_MILLIS) return
        lastBlockedPackage = packageName
        lastPromptAt = now

        startActivity(
            Intent(this, LockScreenActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(LockScreenActivity.EXTRA_PACKAGE, packageName)
        )
    }

    override fun onInterrupt() = Unit

    companion object {
        private const val PROMPT_THROTTLE_MILLIS = 1200L
    }
}
