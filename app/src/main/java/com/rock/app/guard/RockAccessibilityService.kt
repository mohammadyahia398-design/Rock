package com.rock.app.guard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.rock.app.LockScreenActivity
import com.rock.app.R
import com.rock.app.core.EmergencyAccess
import com.rock.app.core.GuardRules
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
    private var lastScanAt: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        running = true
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
        val type = event?.eventType ?: return
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName || packageName == "com.android.systemui") return
        if (!::locks.isInitialized || !::emergency.isInitialized) return

        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            // Only used to catch in-page navigation inside system settings screens.
            if (packageName in GuardRules.GUARDED_PACKAGES) {
                val nowEl = SystemClock.elapsedRealtime()
                if (nowEl - lastScanAt >= SCAN_THROTTLE_MILLIS && locks.lockedPackages().isNotEmpty()) {
                    lastScanAt = nowEl
                    inspectGuardedScreen(packageName, SCAN_RETRY_DELAYS.size)
                }
            }
            return
        }

        lastForegroundPackage = packageName

        if (packageName in GuardRules.GUARDED_PACKAGES && locks.lockedPackages().isNotEmpty()) {
            lastScanAt = SystemClock.elapsedRealtime()
            inspectGuardedScreen(packageName, 0)
        }

        if (emergency.isActiveFor(packageName)) {
            scheduleEmergencyExpiryCheck(emergency.activeRemainingMillis(packageName))
            return
        }
        if (!locks.isLocked(packageName)) return

        showLockScreen(packageName)
    }

    /**
     * While any lock is active, system screens that show Rock (app info, uninstall,
     * accessibility service page) are closed by sending the user home.
     * The window content may not be ready yet, so a few short retries are made.
     */
    private fun inspectGuardedScreen(packageName: String, attempt: Int) {
        val root = rootInActiveWindow
        if (root != null && root.packageName?.toString() == packageName && showsRock(root)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            Toast.makeText(this, "Rock: this page is blocked while apps are locked", Toast.LENGTH_SHORT).show()
            return
        }
        if (attempt < SCAN_RETRY_DELAYS.size) {
            handler.postDelayed({
                if (lastForegroundPackage == packageName && locks.lockedPackages().isNotEmpty()) {
                    inspectGuardedScreen(packageName, attempt + 1)
                }
            }, SCAN_RETRY_DELAYS[attempt])
        }
    }

    private fun showsRock(root: AccessibilityNodeInfo): Boolean {
        val label = getString(R.string.app_name)
        var budget = MAX_SCAN_NODES
        fun visit(node: AccessibilityNodeInfo?, depth: Int): Boolean {
            if (node == null || depth > MAX_SCAN_DEPTH || budget-- <= 0) return false
            if (GuardRules.mentionsRock(node.text, label, packageName) ||
                GuardRules.mentionsRock(node.contentDescription, label, packageName)
            ) return true
            for (i in 0 until node.childCount) {
                if (visit(node.getChild(i), depth + 1)) return true
            }
            return false
        }
        return visit(root, 0)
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

    override fun onUnbind(intent: Intent?): Boolean {
        running = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        if (shutdownRegistered) {
            runCatching { unregisterReceiver(shutdownReceiver) }
            shutdownRegistered = false
        }
        super.onDestroy()
    }

    companion object {
        /** True while the system has this service bound. */
        @Volatile
        var running: Boolean = false
            private set

        private const val PROMPT_THROTTLE_MILLIS = 1200L
        private const val SCAN_THROTTLE_MILLIS = 600L
        private const val MAX_SCAN_NODES = 400
        private const val MAX_SCAN_DEPTH = 25
        private val SCAN_RETRY_DELAYS = longArrayOf(150L, 400L, 900L)
        private val EXPIRY_CHECK_TOKEN = Any()
    }
}
