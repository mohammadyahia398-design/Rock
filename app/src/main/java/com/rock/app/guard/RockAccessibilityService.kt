package com.rock.app.guard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.rock.app.LockScreenActivity
import com.rock.app.core.EmergencyAccess
import com.rock.app.core.LockStore
import com.rock.app.core.Rock

/**
 * Foreground-app guard. User must explicitly enable Rock in Android Accessibility settings.
 * OEM battery management may stop this service; this is validated on-device later.
 */
class RockAccessibilityService : AccessibilityService() {
    private lateinit var locks: LockStore
    private lateinit var emergency: EmergencyAccess
    private val handler = Handler(Looper.getMainLooper())
    private val shutdownReceiver = ClockReceiver()
    private var shutdownRegistered = false
    private var lastForegroundPackage: String? = null
    private var lastBlockedPackage: String? = null
    private var lastPromptAt: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        locks = Rock.locks(this)
        emergency = Rock.emergency(this)
        Rock.clock(this).checkpoint()
        GuardController.sync(this)
        if (!shutdownRegistered) {
            ContextCompat.registerReceiver(
                this,
                shutdownReceiver,
                IntentFilter(Intent.ACTION_SHUTDOWN),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            shutdownRegistered = true
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName || packageName == "com.android.systemui") return
        if (!::locks.isInitialized || !::emergency.isInitialized) return

        lastForegroundPackage = packageName

        if (emergency.isActiveFor(packageName)) {
            scheduleEmergencyExpiryCheck(emergency.activeRemainingMillis(packageName))
            return
        }
        if (!locks.isLocked(packageName)) return

        showLockScreen(packageName)
    }

    private fun scheduleEmergencyExpiryCheck(delayMillis: Long) {
        if (delayMillis <= 0L) return
        handler.removeCallbacksAndMessages(EXPIRY_CHECK_TOKEN)
        handler.postAtTime({
            val packageName = lastForegroundPackage ?: return@postAtTime
            if (!emergency.isActiveFor(packageName) && locks.isLocked(packageName)) {
                showLockScreen(packageName)
            }
        }, EXPIRY_CHECK_TOKEN, SystemClock.uptimeMillis() + delayMillis + 500L)
    }

    private fun showLockScreen(packageName: String) {
        val now = SystemClock.elapsedRealtime()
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
        if (shutdownRegistered) {
            runCatching { unregisterReceiver(shutdownReceiver) }
            shutdownRegistered = false
        }
        super.onDestroy()
    }

    companion object {
        private const val PROMPT_THROTTLE_MILLIS = 1200L
        private val EXPIRY_CHECK_TOKEN = Any()
    }
}
