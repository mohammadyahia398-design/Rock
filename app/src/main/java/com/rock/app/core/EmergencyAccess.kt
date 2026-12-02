package com.rock.app.core

/** One logged emergency grant. */
data class EmergencyUse(val timeMillis: Long, val packageName: String)

/**
 * Emergency access for ONE app at a time.
 * One grant every 15 minutes (measured from grant start), each lasting 5 minutes,
 * and at most [DAILY_LIMIT] grants in any rolling 24 hours.
 * Every grant is logged (time + app) and logs are kept for 7 days.
 * Call [start] right before launching the app and [cancel] if the launch fails,
 * so a failed open does not consume the grant or its log entry.
 */
class EmergencyAccess(
    private val store: KeyValueStore,
    private val clock: TrustedClock
) {
    fun cooldownRemainingMillis(): Long {
        val last = store.getLong(K_LAST_START, -1L)
        if (last < 0L) return 0L
        return (last + COOLDOWN_MILLIS - clock.now()).coerceAtLeast(0L)
    }

    /** Grants still available in the rolling 24-hour window. */
    fun usesLeft(): Int = (DAILY_LIMIT - usesInWindow(clock.now()).size).coerceAtLeast(0)

    /** Millis until the daily limit frees a slot; 0 when a slot is already free. */
    fun limitResetRemainingMillis(): Long {
        val now = clock.now()
        val inWindow = usesInWindow(now)
        if (inWindow.size < DAILY_LIMIT) return 0L
        val oldest = inWindow.minOf { it.timeMillis }
        return (oldest + DAY_MILLIS - now).coerceAtLeast(0L)
    }

    fun canStart(): Boolean = cooldownRemainingMillis() == 0L && usesLeft() > 0

    /** Logged grants, newest first. */
    fun history(limit: Int = 20): List<EmergencyUse> =
        allUses().sortedByDescending { it.timeMillis }.take(limit)

    fun start(packageName: String): Boolean {
        require(packageName.isNotBlank())
        if (!canStart()) return false
        val now = clock.now()
        val otherActive = store.allLongs().keys.filter { it.startsWith(ACTIVE_PREFIX) }.toSet()
        val expired = allUses()
            .filter { it.timeMillis <= now - RETENTION_MILLIS }
            .map { useKey(it.timeMillis, it.packageName) }
            .toSet()
        store.write(
            puts = mapOf(
                K_PREV_START to store.getLong(K_LAST_START, -1L),
                K_LAST_START to now,
                ACTIVE_PREFIX + packageName to now + WINDOW_MILLIS,
                useKey(now, packageName) to now
            ),
            removes = (otherActive - (ACTIVE_PREFIX + packageName)) + expired
        )
        return true
    }

    /** Rolls back a grant whose app could not be opened, including its log entry. */
    fun cancel(packageName: String) {
        val last = store.getLong(K_LAST_START, -1L)
        val prev = store.getLong(K_PREV_START, -1L)
        val removes = mutableSetOf(ACTIVE_PREFIX + packageName, K_PREV_START)
        if (last >= 0L) removes += useKey(last, packageName)
        val puts = mutableMapOf<String, Long>()
        if (prev < 0L) removes += K_LAST_START else puts[K_LAST_START] = prev
        store.write(puts = puts, removes = removes)
    }

    fun activeRemainingMillis(packageName: String): Long {
        val until = store.getLong(ACTIVE_PREFIX + packageName, 0L)
        return (until - clock.now()).coerceAtLeast(0L)
    }

    fun isActiveFor(packageName: String): Boolean = activeRemainingMillis(packageName) > 0L

    private fun usesInWindow(now: Long): List<EmergencyUse> =
        allUses().filter { it.timeMillis > now - DAY_MILLIS }

    private fun allUses(): List<EmergencyUse> =
        store.allLongs().keys.mapNotNull { key ->
            if (!key.startsWith(USE_PREFIX)) return@mapNotNull null
            val parts = key.removePrefix(USE_PREFIX).split(":", limit = 2)
            val time = parts.getOrNull(0)?.toLongOrNull()
            val pkg = parts.getOrNull(1)
            if (time == null || pkg.isNullOrBlank()) null else EmergencyUse(time, pkg)
        }

    private fun useKey(time: Long, packageName: String) = "$USE_PREFIX$time:$packageName"

    companion object {
        const val WINDOW_MILLIS = 5 * 60 * 1000L
        const val COOLDOWN_MILLIS = 15 * 60 * 1000L
        const val DAILY_LIMIT = 3
        const val DAY_MILLIS = 24 * 60 * 60 * 1000L
        const val RETENTION_MILLIS = 7 * DAY_MILLIS
        private const val K_LAST_START = "last_start"
        private const val K_PREV_START = "prev_start"
        private const val ACTIVE_PREFIX = "active:"
        private const val USE_PREFIX = "use:"
    }
}
