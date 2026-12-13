package io.github.mihaianon00.dexmate.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Polls forever; a failure (even an unexpected exception) is reported and the next poll still happens. */
class Poller(
    private val fetch: suspend () -> FetchResult,
    private val onResult: (FetchResult) -> Unit,
    private val intervalMs: Long = 30_000,
) {
    suspend fun run() {
        while (true) {
            val result = try {
                fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                FetchResult.Failed(FetchError.Network)
            }
            onResult(result)
            delay(intervalMs)
        }
    }
}
