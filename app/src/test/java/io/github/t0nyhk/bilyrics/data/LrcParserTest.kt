package io.github.t0nyhk.bilyrics.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LrcParserTest {

    private fun times(raw: String) = LrcParser.parseSynced(raw).map { it.startMs }
    private fun texts(raw: String) = LrcParser.parseSynced(raw).map { it.text }

    @Test
    fun timeIsConvertedToMilliseconds() {
        assertEquals(listOf(12_500L, 15_000L), times("[00:12.50] Hello\n[00:15.00] World"))
        assertEquals(listOf(62_500L), times("[01:02.5] a"))
        assertEquals(listOf(62_000L), times("[01:02] a"))
        assertEquals(listOf(62_500L), times("[01:02.500] a"))
        assertEquals(listOf(62_300L), times("[01:02:30] a"))
    }

    @Test
    fun aRowWithSeveralTimesGivesSeveralLinesSortedByTime() {
        val rows = LrcParser.parseSynced("[00:50.00] bridge\n[00:10.00][01:30.00] chorus")
        assertEquals(listOf(10_000L, 50_000L, 90_000L), rows.map { it.startMs })
        assertEquals(listOf("chorus", "bridge", "chorus"), rows.map { it.text })
    }

    @Test
    fun rowsWithoutATimeAreSkipped() {
        assertEquals(listOf("a"), texts("[ar:Queen]\n[ti:Song]\n[00:01.00] a\njust text"))
    }

    @Test
    fun wordTimesAreRemoved() {
        assertEquals(listOf("Hello"), texts("[00:01.00] <00:01.00>Hel<00:01.50>lo"))
    }

    @Test
    fun anInstrumentalRowIsABreak() {
        assertEquals(listOf(""), texts("[00:30.00] ♪"))
    }

    private val synced = """
        [00:01.00] one
        [00:02.00] two
        [00:03.00]
        [00:04.00]
        [00:05.00] three
        [00:06.00] four
        [00:07.00]
    """.trimIndent()

    @Test
    fun syncedLyricsKeepTheirTimesAndBreaksAreCollapsed() {
        val song = LrcParser.toSong(synced, "plain text that is ignored")
        assertNotNull(song)
        assertEquals(listOf("one", "two", "", "three", "four"), song!!.lines)
        assertEquals(listOf(1_000L, 2_000L, 3_000L, 5_000L, 6_000L), song.timesMs)
    }

    @Test
    fun plainLyricsAreUsedWhenThereAreNoSyncedOnes() {
        val song = LrcParser.toSong(null, "a\nb\n\n\nc\nd\n")
        assertEquals(listOf("a", "b", "", "c", "d"), song!!.lines)
        assertNull(song.timesMs)
    }

    @Test
    fun plainLyricsLoseTheTimesAtTheStartOfRows() {
        val song = LrcParser.toSong("", "[00:01.00] a\n[00:02.00] b\n[00:03.00] c\n[00:04.00] d")
        assertEquals(listOf("a", "b", "c", "d"), song!!.lines)
    }

    @Test
    fun tooShortSyncedLyricsFallBackToPlainOnes() {
        val song = LrcParser.toSong("[00:01.00] only\n[00:02.00] two", "a\nb\nc\nd")
        assertEquals(listOf("a", "b", "c", "d"), song!!.lines)
        assertNull(song.timesMs)
    }

    @Test
    fun fewerThanFourLinesIsNotASong() {
        assertNull(LrcParser.toSong(null, "a\nb\nc"))
        assertNull(LrcParser.toSong(null, null))
    }
}
