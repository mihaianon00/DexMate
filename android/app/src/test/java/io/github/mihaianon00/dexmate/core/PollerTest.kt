package io.github.mihaianon00.dexmate.core

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PollerTest {
    @Test fun pollerSurvivesFailures() = runTest {
        var calls = 0
        val ok = FetchResult.Ok(listOf(Sgv(1, 100.0, null)), false)
        val results = mutableListOf<FetchResult>()
        val poller = Poller(
            fetch = { calls++; if (calls == 1) throw IllegalStateException("boom") else ok },
            onResult = { results += it },
            intervalMs = 30_000,
        )
        backgroundScope.launch { poller.run() }
        runCurrent()
        assertEquals(listOf<FetchResult>(FetchResult.Failed(FetchError.Network)), results)
        advanceTimeBy(30_000)
        runCurrent()
        assertEquals(listOf(FetchResult.Failed(FetchError.Network), ok), results)
    }
}
