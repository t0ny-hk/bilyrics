package io.github.t0nyhk.bilyrics.ui

import io.github.t0nyhk.bilyrics.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricSyncTest {
    private val lines = listOf(
        LyricLine("a", "A", startMs = 0),
        LyricLine("", "", startMs = 3_000), // a break
        LyricLine("b", "B", startMs = 5_000),
        LyricLine("c", "C", startMs = 9_000),
    )

    @Test
    fun beforeTheFirstLineNothingIsCurrent() {
        assertEquals(-1, LyricSync.currentIndex(lines, -500))
    }

    @Test
    fun theLastStartedLineIsCurrent() {
        assertEquals(0, LyricSync.currentIndex(lines, 1_000))
        assertEquals(2, LyricSync.currentIndex(lines, 6_000))
        assertEquals(3, LyricSync.currentIndex(lines, 60_000))
    }

    @Test
    fun aBreakKeepsThePreviousLineCurrent() {
        assertEquals(0, LyricSync.currentIndex(lines, 3_500))
    }

    @Test
    fun aLineLightsUpSlightlyEarly() {
        assertEquals(2, LyricSync.currentIndex(lines, 4_800))
        assertEquals(0, LyricSync.currentIndex(lines, 4_000))
    }

    @Test
    fun linesWithoutTimesAreNeverCurrent() {
        val plain = listOf(LyricLine("a", "A"), LyricLine("b", "B"))
        assertEquals(-1, LyricSync.currentIndex(plain, 10_000))
    }
}
