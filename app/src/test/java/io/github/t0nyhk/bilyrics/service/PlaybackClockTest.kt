package io.github.t0nyhk.bilyrics.service

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackClockTest {

    @Test
    fun aPlayingTrackMovesForward() {
        val clock = PlaybackClock("k", positionMs = 10_000, updatedAt = 1_000, speed = 1f, playing = true)
        assertEquals(12_500L, clock.nowMs(now = 3_500))
    }

    @Test
    fun theSpeedIsTakenIntoAccount() {
        val clock = PlaybackClock("k", positionMs = 10_000, updatedAt = 1_000, speed = 2f, playing = true)
        assertEquals(15_000L, clock.nowMs(now = 3_500))
    }

    @Test
    fun aPausedTrackStaysWhereItWas() {
        val clock = PlaybackClock("k", positionMs = 10_000, updatedAt = 1_000, speed = 1f, playing = false)
        assertEquals(10_000L, clock.nowMs(now = 99_000))
    }
}
