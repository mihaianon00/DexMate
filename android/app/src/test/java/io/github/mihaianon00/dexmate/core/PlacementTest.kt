package io.github.mihaianon00.dexmate.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PlacementTest {
    @Test fun mediumSize() = assertEquals(300 to 108, boxSizePx(BoxSize.MEDIUM, 900))

    @Test fun sizesGrow() {
        assertEquals(97, boxSizePx(BoxSize.SMALL, 1080).second)
        assertEquals(162, boxSizePx(BoxSize.LARGE, 1080).second)
    }

    @Test fun topRightSafeArea() =
        assertEquals((1920 - 96 - 300) to 54, boxOrigin(Corner.TOP_RIGHT, 300, 108, 1920, 1080, 0))

    @Test fun bottomLeftSafeArea() =
        assertEquals(96 to (1080 - 54 - 108), boxOrigin(Corner.BOTTOM_LEFT, 300, 108, 1920, 1080, 0))

    @Test fun shiftMovesInward() {
        assertEquals((1920 - 96 - 300 - 4) to (54 + 4), boxOrigin(Corner.TOP_RIGHT, 300, 108, 1920, 1080, 4))
        assertEquals((96 + 4) to (1080 - 54 - 108 - 4), boxOrigin(Corner.BOTTOM_LEFT, 300, 108, 1920, 1080, 4))
    }

    @Test fun shiftCycle() {
        assertEquals(0, shiftFor(0))
        assertEquals(2, shiftFor(3 * 60_000))
        assertEquals(8, shiftFor(12 * 60_000))
        assertEquals(2, shiftFor(21 * 60_000))
        assertEquals(0, shiftFor(24 * 60_000))
    }
}
