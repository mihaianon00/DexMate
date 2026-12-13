package io.github.mihaianon00.dexmate.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsModelTest {
    @Test fun parsesCommaAndDot() {
        assertEquals(Range(70 / 18.0, 180 / 18.0), parseRange("70", "180", GlucoseUnit.MGDL))
        assertEquals(Range(4.0, 10.5), parseRange("4,0", " 10.5 ", GlucoseUnit.MMOL))
    }

    @Test fun rejectsBadRange() {
        assertNull(parseRange("180", "70", GlucoseUnit.MGDL))
        assertNull(parseRange("x", "70", GlucoseUnit.MGDL))
        assertNull(parseRange("70", "70", GlucoseUnit.MGDL))
    }

    @Test fun rangeTextFollowsUnit() {
        assertEquals("70" to "216", rangeText(Range(), GlucoseUnit.MGDL))
        assertEquals("3.9" to "12.0", rangeText(Range(), GlucoseUnit.MMOL))
    }

    @Test fun defaults() {
        val s = Settings(url = null, secret = null)
        assertEquals(GlucoseUnit.MGDL, s.unit)
        assertEquals(Corner.TOP_RIGHT, s.corner)
        assertEquals(BoxSize.MEDIUM, s.size)
        assertEquals(true, s.visible && s.sound && s.prediction)
    }
}
