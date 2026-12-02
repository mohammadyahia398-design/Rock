package com.rock.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyLimitTest {
    private val time = FakeTime()
    private val clock = TrustedClock(MemoryStore(), time)
    private val emergency = EmergencyAccess(MemoryStore(), clock)

    @Test fun fourthGrantInADayIsRefused() {
        assertTrue(emergency.start("a"))
        time.advance(15 * MIN)
        assertTrue(emergency.start("b"))
        time.advance(15 * MIN)
        assertTrue(emergency.start("c"))
        time.advance(15 * MIN)
        assertEquals(0, emergency.usesLeft())
        assertFalse(emergency.canStart())
        assertFalse(emergency.start("d"))
    }

    @Test fun limitFreesWhenOldestUseLeavesTheWindow() {
        emergency.start("a")
        time.advance(15 * MIN)
        emergency.start("b")
        time.advance(15 * MIN)
        emergency.start("c")
        time.advance(23 * HOUR)
        assertFalse(emergency.start("d"))
        assertEquals(30 * MIN, emergency.limitResetRemainingMillis())
        time.advance(30 * MIN)
        assertEquals(0L, emergency.limitResetRemainingMillis())
        assertTrue(emergency.start("d"))
    }

    @Test fun cancelDoesNotConsumeADailyUse() {
        emergency.start("a")
        emergency.cancel("a")
        assertEquals(EmergencyAccess.DAILY_LIMIT, emergency.usesLeft())
        assertTrue(emergency.history().isEmpty())
    }

    @Test fun historyIsNewestFirstWithApps() {
        emergency.start("a")
        time.advance(15 * MIN)
        emergency.start("b")
        assertEquals(listOf("b", "a"), emergency.history().map { it.packageName })
    }

    @Test fun oldLogEntriesArePrunedAfterSevenDays() {
        emergency.start("a")
        time.advance(8 * 24 * HOUR)
        emergency.start("b")
        assertEquals(listOf("b"), emergency.history().map { it.packageName })
    }

    @Test fun refusedGrantIsNotLogged() {
        emergency.start("a")
        assertFalse(emergency.start("b"))
        assertEquals(1, emergency.history().size)
    }
}
