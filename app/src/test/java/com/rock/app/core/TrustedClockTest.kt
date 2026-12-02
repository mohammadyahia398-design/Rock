package com.rock.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustedClockTest {
    private val time = FakeTime()
    private val clock = TrustedClock(MemoryStore(), time)

    @Test fun advancesWithRealTime() {
        val t0 = clock.now()
        time.advance(10 * MIN)
        assertEquals(t0 + 10 * MIN, clock.now())
    }

    @Test fun ignoresWallClockJumpForward() {
        val t0 = clock.now()
        time.wall += 30 * 24 * HOUR
        assertEquals(t0, clock.now())
    }

    @Test fun ignoresWallClockJumpBackward() {
        val t0 = clock.now()
        time.wall -= 5 * HOUR
        time.advance(MIN)
        assertEquals(t0 + MIN, clock.now())
    }

    @Test fun creditsHonestOffTimeAfterReboot() {
        val t0 = clock.now()
        time.advance(2 * MIN)
        clock.checkpoint()
        time.reboot(offMs = 3 * HOUR, uptimeMs = 10_000L)
        assertEquals(t0 + 2 * MIN + 3 * HOUR + 10_000L, clock.now())
    }

    @Test fun capsForwardJumpWhileOff() {
        val t0 = clock.now()
        clock.checkpoint()
        time.reboot(offMs = 30 * 24 * HOUR, uptimeMs = 10_000L)
        val gained = clock.now() - t0
        assertTrue(gained <= TrustedClock.DEFAULT_OFF_CREDIT_MILLIS + 10_000L)
    }

    @Test fun backwardClockWhileOffStillCountsUptime() {
        val t0 = clock.now()
        clock.checkpoint()
        time.boot += 1
        time.elapsed = 20_000L
        time.wall -= 10 * HOUR
        assertEquals(t0 + 20_000L, clock.now())
    }

    @Test fun clockChangeThenRebootGivesNoExtraTime() {
        val t0 = clock.now()
        time.wall += 7 * 24 * HOUR
        clock.checkpoint() // TIME_SET receiver
        time.reboot(offMs = MIN, uptimeMs = 5_000L)
        assertEquals(t0 + MIN + 5_000L, clock.now())
    }

    @Test fun manualClockChangeIsCounted() {
        clock.now()
        time.wall += 7 * 24 * HOUR
        clock.recordClockChange()
        assertEquals(1, clock.tamperCount())
    }

    @Test fun backwardClockChangeIsCounted() {
        clock.now()
        time.advance(MIN)
        time.wall -= 3 * HOUR
        clock.recordClockChange()
        assertEquals(1, clock.tamperCount())
    }

    @Test fun smallAutoSyncIsNotCounted() {
        clock.now()
        time.advance(10 * MIN)
        time.wall += 20_000L
        clock.recordClockChange()
        assertEquals(0, clock.tamperCount())
    }

    @Test fun recordClockChangeDoesNotGiveExtraTime() {
        val t0 = clock.now()
        time.wall += 5 * HOUR
        clock.recordClockChange()
        time.advance(MIN)
        assertEquals(t0 + MIN, clock.now())
    }
}
