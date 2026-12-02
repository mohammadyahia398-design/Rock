package com.rock.app.core

import kotlin.math.abs

/**
 * Tamper-resistant clock.
 *
 * Within one boot it advances only with elapsedRealtime, so changing the
 * system clock has no effect. After a reboot it credits the off-time measured
 * by the wall clock, clamped to [uptime, uptime + offCredit], so moving the
 * clock forward while the phone is off gains at most [offCreditMillis].
 */
class TrustedClock(
    private val store: KeyValueStore,
    private val time: TimeSource,
    private val offCreditMillis: Long = DEFAULT_OFF_CREDIT_MILLIS,
    private val checkpointEveryMillis: Long = DEFAULT_CHECKPOINT_MILLIS
) {
    @Synchronized
    fun now(): Long {
        val el = time.elapsedRealtime()
        val wall = time.wallClock()
        val boot = time.bootCount().toLong()
        val anchorEl = store.getLong(K_ANCHOR_EL, -1L)

        if (anchorEl < 0L) {
            reanchor(wall, el, boot, wall)
            return wall
        }

        val anchorBoot = store.getLong(K_ANCHOR_BOOT, -1L)
        val base = store.getLong(K_BASE, 0L)
        val sameBoot = boot == anchorBoot && el >= anchorEl

        if (sameBoot) {
            val t = base + (el - anchorEl)
            if (el - store.getLong(K_CP_EL, anchorEl) >= checkpointEveryMillis) {
                writeCheckpoint(t, wall, el, sync = false)
            }
            return t
        }

        // Reboot detected.
        val lastTrusted = store.getLong(K_CP_TRUSTED, base)
        val lastWall = store.getLong(K_CP_WALL, wall)
        val gap = (wall - lastWall).coerceIn(el, el + offCreditMillis)
        val t = lastTrusted + gap
        reanchor(t, el, boot, wall)
        return t
    }

    /** Force-saves the current wall/trusted pair (call on time change, shutdown, boot). */
    @Synchronized
    fun checkpoint() {
        val t = now()
        writeCheckpoint(t, time.wallClock(), time.elapsedRealtime(), sync = true)
    }

    /**
     * Call when the system clock was changed (TIME_SET). Counts the change as
     * tampering if wall time moved differently from elapsed time since the last
     * checkpoint, then saves a fresh checkpoint.
     */
    @Synchronized
    fun recordClockChange() {
        val el = time.elapsedRealtime()
        val wall = time.wallClock()
        val boot = time.bootCount().toLong()
        val cpEl = store.getLong(K_CP_EL, -1L)
        val cpWall = store.getLong(K_CP_WALL, -1L)
        val sameBoot = boot == store.getLong(K_ANCHOR_BOOT, -1L)
        if (sameBoot && cpEl >= 0L && cpWall >= 0L && el >= cpEl) {
            val drift = (wall - cpWall) - (el - cpEl)
            if (abs(drift) > TAMPER_TOLERANCE_MILLIS) {
                store.write(
                    puts = mapOf(
                        K_TAMPER_COUNT to store.getLong(K_TAMPER_COUNT, 0L) + 1L,
                        K_TAMPER_LAST to wall
                    ),
                    sync = true
                )
            }
        }
        checkpoint()
    }

    /** Number of detected manual clock changes. */
    @Synchronized
    fun tamperCount(): Int = store.getLong(K_TAMPER_COUNT, 0L).toInt()

    private fun reanchor(trusted: Long, el: Long, boot: Long, wall: Long) {
        store.write(
            puts = mapOf(
                K_BASE to trusted,
                K_ANCHOR_EL to el,
                K_ANCHOR_BOOT to boot,
                K_CP_TRUSTED to trusted,
                K_CP_WALL to wall,
                K_CP_EL to el
            ),
            sync = true
        )
    }

    private fun writeCheckpoint(trusted: Long, wall: Long, el: Long, sync: Boolean) {
        store.write(
            puts = mapOf(K_CP_TRUSTED to trusted, K_CP_WALL to wall, K_CP_EL to el),
            sync = sync
        )
    }

    companion object {
        const val DEFAULT_OFF_CREDIT_MILLIS = 12 * 60 * 60 * 1000L
        const val DEFAULT_CHECKPOINT_MILLIS = 60 * 1000L
        const val TAMPER_TOLERANCE_MILLIS = 2 * 60 * 1000L
        private const val K_BASE = "base"
        private const val K_ANCHOR_EL = "anchor_elapsed"
        private const val K_ANCHOR_BOOT = "anchor_boot"
        private const val K_CP_TRUSTED = "cp_trusted"
        private const val K_CP_WALL = "cp_wall"
        private const val K_CP_EL = "cp_elapsed"
        private const val K_TAMPER_COUNT = "tamper_count"
        private const val K_TAMPER_LAST = "tamper_last"
    }
}
