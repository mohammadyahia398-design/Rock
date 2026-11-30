package com.rock.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockEdgeCasesTest {
    private val time = FakeTime()
    private val clock = TrustedClock(MemoryStore(), time)
    private val locks = LockStore(MemoryStore(), clock)

    @Test fun lockExpiringWhilePhoneIsOffIsUnlockedAfterBoot() {
        locks.setLock("a", HOUR)
        clock.checkpoint()
        time.reboot(offMs = 3 * HOUR)
        assertFalse(locks.isLocked("a"))
        assertTrue(locks.lockedPackages().isEmpty())
    }

    @Test fun lockPartlyElapsedWhileOffKeepsRemainingTime() {
        locks.setLock("a", 5 * HOUR)
        clock.checkpoint()
        time.reboot(offMs = 2 * HOUR, uptimeMs = 5_000L)
        assertEquals(3 * HOUR - 5_000L, locks.remainingMillis("a"))
    }

    @Test fun longOffTimeIsCreditedOnlyUpToTheCap() {
        locks.setLock("a", 24 * HOUR)
        clock.checkpoint()
        time.reboot(offMs = 48 * HOUR, uptimeMs = 5_000L)
        assertEquals(12 * HOUR - 5_000L, locks.remainingMillis("a"))
    }

    @Test fun timezoneChangeDoesNotChangeRemainingTime() {
        locks.setLock("a", 2 * HOUR)
        time.advance(30 * MIN)
        clock.checkpoint() // TIMEZONE_CHANGED receiver
        assertEquals(90 * MIN, locks.remainingMillis("a"))
    }

    @Test fun shutdownWithoutBroadcastStillCountsOffTime() {
        locks.setLock("a", 2 * HOUR)
        time.advance(10 * MIN) // no checkpoint, e.g. battery pulled
        time.reboot(offMs = HOUR, uptimeMs = 5_000L)
        assertEquals(2 * HOUR - (HOUR + 10 * MIN + 5_000L), locks.remainingMillis("a"))
    }

    @Test fun eachLockExpiresOnItsOwnAfterReboot() {
        locks.setLock("a", HOUR)
        locks.setLock("b", 3 * HOUR)
        clock.checkpoint()
        time.reboot(offMs = 2 * HOUR, uptimeMs = 5_000L)
        assertFalse(locks.isLocked("a"))
        assertTrue(locks.isLocked("b"))
        assertEquals(HOUR - 5_000L, locks.remainingMillis("b"))
    }
}
