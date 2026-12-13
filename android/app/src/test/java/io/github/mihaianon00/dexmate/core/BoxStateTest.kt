package io.github.mihaianon00.dexmate.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoxStateTest {
    private val min = 60_000L
    private val s = Settings(url = "https://x", secret = null)
    private val rising = listOf(
        Sgv(15 * min, 115.0, "FortyFiveUp"), Sgv(10 * min, 110.0, "Flat"),
        Sgv(5 * min, 105.0, "Flat"), Sgv(0, 100.0, "Flat"),
    )

    @Test fun reading() {
        val b = boxState(rising, s, lastPollFailed = false, nowMs = 17 * min)!!
        assertEquals("115", b.value)
        assertEquals(Colors.FG, b.valueColor)
        assertEquals("↗", b.arrow)
        assertEquals("+5", b.delta)
        assertEquals("130", b.prediction)
        assertEquals(15 * min, b.readingTimeMs)
        assertEquals(2, b.ageMinutes)
        assertFalse(b.warn)
    }

    @Test fun staleOrFailedWarns() {
        assertTrue(boxState(rising, s, false, nowMs = 31 * min)!!.warn)
        assertTrue(boxState(rising, s, true, nowMs = 16 * min)!!.warn)
        assertFalse(boxState(rising, s, false, nowMs = 30 * min)!!.warn)
    }

    @Test fun predictionOff() = assertNull(boxState(rising, s.copy(prediction = false), false, 16 * min)!!.prediction)

    @Test fun predictionNotComputable() = assertEquals("", boxState(rising.take(2), s, false, 16 * min)!!.prediction)

    @Test fun mmolAndLowColour() {
        val b = boxState(listOf(Sgv(0, 60.0, "SingleDown")), s.copy(unit = GlucoseUnit.MMOL), false, 0)!!
        assertEquals("3.3", b.value)
        assertEquals(Colors.LOW, b.valueColor)
        assertEquals(Colors.HIGH, b.arrowColor)
        assertEquals("", b.delta)
    }

    @Test fun noReadings() = assertNull(boxState(emptyList(), s, false, 0))
}
