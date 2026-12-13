package io.github.mihaianon00.dexmate.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun values() {
        assertEquals("142", formatValue(142.4, GlucoseUnit.MGDL))
        assertEquals("7.9", formatValue(142.0 / 18, GlucoseUnit.MMOL))
    }

    @Test fun deltas() {
        assertEquals("", formatDelta(null, GlucoseUnit.MGDL))
        assertEquals("+3", formatDelta(3.0, GlucoseUnit.MGDL))
        assertEquals("0", formatDelta(0.4, GlucoseUnit.MGDL))
        assertEquals("-0.3", formatDelta(-5.0 / 18, GlucoseUnit.MMOL))
        assertEquals("0.0", formatDelta(-0.01, GlucoseUnit.MMOL))
    }

    @Test fun conversion() {
        assertEquals(180.0, toUnit(180.0, GlucoseUnit.MGDL), 1e-9)
        assertEquals(10.0, toUnit(180.0, GlucoseUnit.MMOL), 1e-9)
    }

    @Test fun ageNeverNegative() {
        assertEquals(0, ageMinutes(readingMs = 1_000_000, nowMs = 900_000))
        assertEquals(5, ageMinutes(0, 5 * 60_000 + 59_000))
    }

    @Test fun arrows() {
        assertEquals("↑↑", arrowFor("DoubleUp"))
        assertEquals("↑", arrowFor("SingleUp"))
        assertEquals("↗", arrowFor("FortyFiveUp"))
        assertEquals("→", arrowFor("Flat"))
        assertEquals("↘", arrowFor("FortyFiveDown"))
        assertEquals("↓", arrowFor("SingleDown"))
        assertEquals("↓↓", arrowFor("DoubleDown"))
        assertEquals("?", arrowFor("RATE OUT OF RANGE"))
        assertEquals("?", arrowFor(null))
    }

    @Test fun colours() {
        assertEquals(Colors.LOW, valueColor(69.0, 70.0, 216.0))
        assertEquals(Colors.FG, valueColor(70.0, 70.0, 216.0))
        assertEquals(Colors.HIGH, valueColor(217.0, 70.0, 216.0))
        assertEquals(Colors.LOW, trendColor("↓↓"))
        assertEquals(Colors.HIGH, trendColor("↑"))
        assertEquals(Colors.FG, trendColor("↗"))
        assertEquals(Colors.MUTED, trendColor("?"))
        assertEquals(0xFF141414.toInt(), Colors.BG)
    }
}
