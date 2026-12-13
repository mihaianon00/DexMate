package io.github.mihaianon00.dexmate.core

import org.junit.Assert.assertEquals
import org.junit.Test

class VersionTest {
    @Test fun versionCode() {
        assertEquals(20200, versionCodeOf("2.2.0"))
        assertEquals(20113, versionCodeOf("2.1.13"))
    }
}
