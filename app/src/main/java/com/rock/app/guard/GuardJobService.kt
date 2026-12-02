package com.rock.app.guard

import android.app.job.JobParameters
import android.app.job.JobService
import com.rock.app.core.Rock

/**
 * Periodic, reboot-persistent safety net. Restarts the guard service and warns
 * if the accessibility service is not running while locks are active.
 */
class GuardJobService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        GuardController.sync(this)
        val active = Rock.locks(this).lockedPackages().isNotEmpty()
        val health = if (active) AccessibilityStatus.health(this) else AccessibilityStatus.Health.OK
        GuardAlerts.update(this, health)
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = true
}
