package io.github.t0nyhk.bilyrics.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Spaces out requests to a service that asks its clients to be considerate.
 *
 * Requests run strictly one at a time, there is a minimum pause between the end of one request and the start of
 * the next ([minGapMs]), and no more than [maxPerWindow] requests start within any [windowMs] period.
 *
 * [clock] and [sleep] can be replaced, which makes the behavior testable without real waiting.
 */
internal class RequestThrottle(
    private val minGapMs: Long,
    private val maxPerWindow: Int,
    private val windowMs: Long = 60_000,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    private val sleep: suspend (Long) -> Unit = { delay(it) },
) {
    private val mutex = Mutex()
    private val starts = ArrayDeque<Long>()
    private var lastEnd: Long? = null

    /** Runs [block] as soon as the limits allow it. Other callers wait their turn. */
    suspend fun <T> execute(block: suspend () -> T): T = mutex.withLock {
        var wait = 0L
        lastEnd?.let { wait = minGapMs - (clock() - it) }
        forgetOldStarts()
        if (starts.size >= maxPerWindow) wait = maxOf(wait, windowMs - (clock() - starts.first()))
        if (wait > 0) {
            sleep(wait)
            forgetOldStarts()
        }
        starts.addLast(clock())
        try {
            block()
        } finally {
            lastEnd = clock()
        }
    }

    private fun forgetOldStarts() {
        val now = clock()
        while (starts.isNotEmpty() && now - starts.first() >= windowMs) starts.removeFirst()
    }
}
