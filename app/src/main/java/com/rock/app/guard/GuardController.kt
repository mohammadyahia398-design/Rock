package com.rock.app.guard

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.rock.app.core.Rock

/** Starts the guard notification service while any lock is active, stops it otherwise. */
object GuardController {
    fun sync(context: Context) {
        val app = context.applicationContext
        val intent = Intent(app, GuardService::class.java)
        if (Rock.locks(app).lockedPackages().isNotEmpty()) {
            runCatching { ContextCompat.startForegroundService(app, intent) }
        } else {
            app.stopService(intent)
        }
    }
}
