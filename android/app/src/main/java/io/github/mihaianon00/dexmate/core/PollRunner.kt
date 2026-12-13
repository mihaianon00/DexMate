package io.github.mihaianon00.dexmate.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Owns the one running [Poller]. [restart] (on start and on every settings change) cancels the
 * poll in flight, so an answer for the old address or secret is never delivered, and polls now.
 */
class PollRunner(
    private val scope: CoroutineScope,
    private val fetch: suspend () -> FetchResult,
    private val onResult: (FetchResult) -> Unit,
    private val intervalMs: Long = 30_000,
) {
    private var job: Job? = null

    fun restart() {
        job?.cancel()
        job = scope.launch { Poller(fetch, onResult, intervalMs).run() }
    }
}
