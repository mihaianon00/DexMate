package io.github.mihaianon00.dexmate.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PredictionTest {
    private fun pts(vararg mg: Double, stepMin: Long = 5) =
        mg.mapIndexed { i, v -> Point(i * stepMin * 60_000, v) }

    @Test fun linearRise() = assertEquals(130.0, predict15(pts(100.0, 105.0, 110.0, 115.0))!!, 1e-9)

    @Test fun flat() = assertEquals(120.0, predict15(pts(120.0, 120.0, 120.0))!!, 1e-9)

    @Test fun tooFew() = assertNull(predict15(pts(100.0, 110.0)))

    @Test fun gapBreaksSegment() = assertNull(
        predict15(listOf(Point(0, 100.0), Point(5 * 60_000, 105.0), Point(30 * 60_000, 110.0), Point(35 * 60_000, 112.0)))
    )

    @Test fun usesAtMostSix() =
        assertEquals(160.0, predict15(pts(300.0, 300.0, 120.0, 125.0, 130.0, 135.0, 140.0, 145.0))!!, 1e-9)

    @Test fun orderDoesNotMatter() =
        assertEquals(130.0, predict15(pts(100.0, 105.0, 110.0, 115.0).reversed())!!, 1e-9)

    @Test fun implausibleLowIsDropped() = assertNull(predict15(pts(100.0, 80.0, 60.0, 45.0)))  // → ~22 mg/dL

    @Test fun implausibleHighIsDropped() = assertNull(predict15(pts(390.0, 410.0, 430.0)))      // → 490 mg/dL

    @Test fun edgeOfPlausibleKept() = assertEquals(450.0, predict15(pts(420.0, 425.0, 430.0, 435.0))!!, 1e-9)
}
