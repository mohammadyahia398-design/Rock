package com.rock.app.guard

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.rock.app.core.Rock

/**
 * Starts the guard notification service (and a persisted safety-net job) while
 * any lock is active, stops both otherwise.
 */
object GuardController {
    private const val JOB_ID = 4701
    private const val JOB_INTERVAL_MILLIS = 15 * 60 * 1000L

    fun sync(context: Context) {
        val app = context.applicationContext
        val intent = Intent(app, GuardService::class.java)
        if (Rock.locks(app).lockedPackages().isNotEmpty()) {
            runCatching { ContextCompat.startForegroundService(app, intent) }
            scheduleJob(app)
        } else {
            app.stopService(intent)
            cancelJob(app)
        }
    }

    private fun scheduleJob(app: Context) {
        runCatching {
            val scheduler = app.getSystemService(JobScheduler::class.java) ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val info = JobInfo.Builder(JOB_ID, ComponentName(app, GuardJobService::class.java))
                .setPeriodic(JOB_INTERVAL_MILLIS)
                .setPersisted(true)
                .build()
            scheduler.schedule(info)
        }
    }

    private fun cancelJob(app: Context) {
        runCatching { app.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID) }
    }
}
