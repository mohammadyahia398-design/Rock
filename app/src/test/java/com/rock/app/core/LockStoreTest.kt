package com.rock.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockStoreTest {
    private val time = FakeTime()
    private val clock = TrustedClock(MemoryStore(), time)
    private val locks = LockStore(MemoryStore(), clock)

    @Test fun lockExpiresAfterDuration() {
        locks.setLock("a", 30 * MIN)
        time.advance(29 * MIN)
        assertTrue(locks.isLocked("a"))
        time.advance(2 * MIN)
        assertFalse(locks.isLocked("a"))
        assertFalse("a" in locks.lockedPackages())
    }

    @Test fun clockForwardDoesNotUnlock() {
        locks.setLock("a", HOUR)
        time.wall += 2 * HOUR
        assertTrue(locks.isLocked("a"))
        assertEquals(HOUR, locks.remainingMillis("a"))
    }

    @Test fun lockSurvivesRebootWithClockCheat() {
        locks.setLock("a", 24 * HOUR)
        clock.checkpoint()
        time.reboot(offMs = 30 * 24 * HOUR)
        assertTrue(locks.isLocked("a"))
    }

    @Test fun onlyLockedAppIsLocked() {
        locks.setLock("a", HOUR)
        assertFalse(locks.isLocked("b"))
        assertEquals(setOf("a"), locks.lockedPackages())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroDuration() {
        locks.setLock("a", 0L)
    }
}
