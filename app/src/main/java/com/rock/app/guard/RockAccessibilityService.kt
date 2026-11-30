package com.rock.app.guard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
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
    private val handler = Handler(Looper.getMainLooper())
    private var lastForegroundPackage: String? = null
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

        lastForegroundPackage = packageName
        val now = System.currentTimeMillis()

        if (emergency.isActive(now)) {
            scheduleEmergencyExpiryCheck(emergency.activeUntil() - now)
            return
        }
        if (!locks.isLocked(packageName, now)) return

        showLockScreen(packageName, now)
    }

    private fun scheduleEmergencyExpiryCheck(delayMillis: Long) {
        if (delayMillis <= 0L) return
        handler.removeCallbacksAndMessages(EXPIRY_CHECK_TOKEN)
        handler.postAtTime({
            val packageName = lastForegroundPackage ?: return@postAtTime
            val now = System.currentTimeMillis()
            if (!emergency.isActive(now) && locks.isLocked(packageName, now)) {
                showLockScreen(packageName, now)
            }
        }, EXPIRY_CHECK_TOKEN, android.os.SystemClock.uptimeMillis() + delayMillis)
    }

    private fun showLockScreen(packageName: String, now: Long) {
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

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val PROMPT_THROTTLE_MILLIS = 1200L
        private val EXPIRY_CHECK_TOKEN = Any()
    }
}
