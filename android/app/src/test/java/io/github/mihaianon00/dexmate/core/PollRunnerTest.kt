package io.github.mihaianon00.dexmate.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PollRunnerTest {
    private fun ok(mgdl: Double) = FetchResult.Ok(listOf(Sgv(1, mgdl, null)), false)

    @Test fun restartDropsTheInFlightResult() = runTest {
        val first = CompletableDeferred<FetchResult>()
        var calls = 0
        val results = mutableListOf<FetchResult>()
        val runner = PollRunner(
            scope = backgroundScope,
            fetch = { calls++; if (calls == 1) first.await() else ok(200.0) },
            onResult = { results += it },
        )
        runner.restart()
        runCurrent()                 // first fetch (old settings) is in flight
        runner.restart()             // settings changed
        runCurrent()
        first.complete(ok(100.0))    // the old answer arrives late
        runCurrent()
        assertEquals(listOf<FetchResult>(ok(200.0)), results)
    }

    @Test fun restartSurvivesAThrowingFetch() = runTest {
        val results = mutableListOf<FetchResult>()
        val runner = PollRunner(backgroundScope, fetch = { throw IllegalStateException("boom") }, onResult = { results += it })
        runner.restart()
        runCurrent()
        assertEquals(listOf<FetchResult>(FetchResult.Failed(FetchError.Network)), results)
    }
}
