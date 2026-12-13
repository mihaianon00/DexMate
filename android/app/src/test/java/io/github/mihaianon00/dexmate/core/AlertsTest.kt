package io.github.mihaianon00.dexmate.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertsTest {
    @Test fun defaultRangeMgdl() = assertEquals(70.0 to 216.0, Range().inUnit(GlucoseUnit.MGDL))

    @Test fun defaultRangeMmol() = assertEquals(3.9 to 12.0, Range().inUnit(GlucoseUnit.MMOL))

    @Test fun edges() {
        assertNull(levelOf(70.0, Range(), GlucoseUnit.MGDL))
        assertEquals(Level.LOW, levelOf(69.0, Range(), GlucoseUnit.MGDL))
        assertNull(levelOf(216.0, Range(), GlucoseUnit.MGDL))
        assertEquals(Level.HIGH, levelOf(217.0, Range(), GlucoseUnit.MGDL))
        assertEquals(Level.LOW, levelOf(3.8 * 18, Range(), GlucoseUnit.MMOL))
        assertNull(levelOf(3.9 * 18, Range(), GlucoseUnit.MMOL))
    }

    @Test fun oncePerReading() {
        assertTrue(shouldAlert(1000, Level.LOW, null, 0, 2000))
        assertFalse(shouldAlert(1000, Level.LOW, 1000, 0, 2000))
        assertTrue(shouldAlert(301_000, Level.LOW, 1000, 0, 302_000))
    }

    @Test fun snoozeAndInRange() {
        assertFalse(shouldAlert(1000, Level.HIGH, null, snoozedUntilMs = 5000, nowMs = 2000))
        assertTrue(shouldAlert(1000, Level.HIGH, null, snoozedUntilMs = 1500, nowMs = 2000))
        assertFalse(shouldAlert(1000, null, null, 0, 2000))
    }
}
