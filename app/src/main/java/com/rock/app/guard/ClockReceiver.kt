package com.rock.app.guard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rock.app.core.Rock

/**
 * Saves a clock checkpoint on boot and time/timezone changes,
 * and restores the guard service after boot or app update.
 */
class ClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            QUICKBOOT_POWERON,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Rock.clock(context).checkpoint()
                GuardController.sync(context)
            }
            Intent.ACTION_TIME_CHANGED -> Rock.clock(context).recordClockChange()
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_SHUTDOWN -> Rock.clock(context).checkpoint()
        }
    }

    private companion object {
        const val QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}
