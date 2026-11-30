package com.rock.app.core

/**
 * Emergency access for ONE app at a time.
 * One grant every 15 minutes (measured from grant start), each lasting 5 minutes.
 * Call [start] right before launching the app and [cancel] if the launch fails,
 * so a failed open does not consume the grant.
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

    fun canStart(): Boolean = cooldownRemainingMillis() == 0L

    fun start(packageName: String): Boolean {
        require(packageName.isNotBlank())
        if (!canStart()) return false
        val now = clock.now()
        val otherActive = store.allLongs().keys.filter { it.startsWith(ACTIVE_PREFIX) }.toSet()
        store.write(
            puts = mapOf(
                K_PREV_START to store.getLong(K_LAST_START, -1L),
                K_LAST_START to now,
                ACTIVE_PREFIX + packageName to now + WINDOW_MILLIS
            ),
            removes = otherActive - (ACTIVE_PREFIX + packageName)
        )
        return true
    }

    /** Rolls back a grant whose app could not be opened. */
    fun cancel(packageName: String) {
        val prev = store.getLong(K_PREV_START, -1L)
        val removes = mutableSetOf(ACTIVE_PREFIX + packageName, K_PREV_START)
        val puts = mutableMapOf<String, Long>()
        if (prev < 0L) removes += K_LAST_START else puts[K_LAST_START] = prev
        store.write(puts = puts, removes = removes)
    }

    fun activeRemainingMillis(packageName: String): Long {
        val until = store.getLong(ACTIVE_PREFIX + packageName, 0L)
        return (until - clock.now()).coerceAtLeast(0L)
    }

    fun isActiveFor(packageName: String): Boolean = activeRemainingMillis(packageName) > 0L

    companion object {
        const val WINDOW_MILLIS = 5 * 60 * 1000L
        const val COOLDOWN_MILLIS = 15 * 60 * 1000L
        private const val K_LAST_START = "last_start"
        private const val K_PREV_START = "prev_start"
        private const val ACTIVE_PREFIX = "active:"
    }
}
