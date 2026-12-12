package io.github.t0nyhk.bilyrics.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestThrottleTest {
    private var now = 0L
    private val sleeps = mutableListOf<Long>()

    /** A throttle with a fake clock: sleeping just moves the clock forward. */
    private fun throttle(gapMs: Long = 300, maxPerWindow: Int = 3, windowMs: Long = 60_000) =
        RequestThrottle(gapMs, maxPerWindow, windowMs, clock = { now }, sleep = { ms -> sleeps += ms; now += ms })

    @Test
    fun theFirstRequestRunsImmediately() {
        runBlocking { throttle().execute { } }
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun theNextRequestWaitsForTheMinimumGapAfterThePreviousOneEnds() {
        runBlocking {
            val t = throttle()
            t.execute { now += 100 } // the request takes 100 ms
            t.execute { }
        }
        assertEquals(listOf(300L), sleeps)
    }

    @Test
    fun thereIsNoWaitIfTheGapHasAlreadyPassed() {
        runBlocking {
            val t = throttle()
            t.execute { }
            now += 1_000
            t.execute { }
        }
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun requestsOverTheLimitWaitUntilTheWindowMovesOn() {
        runBlocking {
            val t = throttle(gapMs = 0, maxPerWindow = 2)
            repeat(3) { t.execute { } }
        }
        assertEquals(listOf(60_000L), sleeps)
    }

    @Test
    fun runReturnsTheResultOfTheBlock() {
        val result = runBlocking { throttle().execute { 42 } }
        assertEquals(42, result)
    }
}
