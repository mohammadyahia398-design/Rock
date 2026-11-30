package com.rock.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyAccessTest {
    private val time = FakeTime()
    private val clock = TrustedClock(MemoryStore(), time)
    private val emergency = EmergencyAccess(MemoryStore(), clock)

    @Test fun grantCoversOnlyChosenApp() {
        assertTrue(emergency.start("a"))
        assertTrue(emergency.isActiveFor("a"))
        assertFalse(emergency.isActiveFor("b"))
    }

    @Test fun grantLastsFiveMinutes() {
        emergency.start("a")
        time.advance(4 * MIN)
        assertTrue(emergency.isActiveFor("a"))
        time.advance(2 * MIN)
        assertFalse(emergency.isActiveFor("a"))
    }

    @Test fun cooldownIsFifteenMinutes() {
        emergency.start("a")
        time.advance(14 * MIN)
        assertFalse(emergency.start("b"))
        time.advance(MIN)
        assertTrue(emergency.start("b"))
        assertFalse(emergency.isActiveFor("a"))
    }

    @Test fun cancelRestoresGrant() {
        emergency.start("a")
        emergency.cancel("a")
        assertFalse(emergency.isActiveFor("a"))
        assertTrue(emergency.canStart())
        assertEquals(0L, emergency.cooldownRemainingMillis())
    }

    @Test fun cancelKeepsEarlierCooldown() {
        emergency.start("a")
        time.advance(16 * MIN)
        emergency.start("b")
        emergency.cancel("b")
        assertTrue(emergency.canStart())
    }

    @Test fun clockForwardDoesNotSkipCooldown() {
        emergency.start("a")
        time.wall += 2 * HOUR
        assertFalse(emergency.canStart())
    }
}
