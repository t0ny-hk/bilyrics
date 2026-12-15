package io.github.t0nyhk.bilyrics.ui

import io.github.t0nyhk.bilyrics.data.LrcTrack
import io.github.t0nyhk.bilyrics.model.LyricLine
import io.github.t0nyhk.bilyrics.model.LyricsResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ManualSearchTest {
    // Unconfined: the launched work runs at once, so the tests need no waiting.
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val found = LyricsResult.Found("url", listOf(LyricLine("a", "")), "lrclib", null)

    private fun song(id: Long) = LrcTrack(id, "Artist", "Title $id", listOf("a", "b", "c", "d"))

    private fun manual(
        find: suspend (String) -> List<LrcTrack> = { emptyList() },
        translate: suspend (LrcTrack, (LyricsResult.Found) -> Unit, (String) -> Unit) -> LyricsResult =
            { _, _, _ -> found },
    ) = ManualSearch(scope, find, translate)

    @Test
    fun aBlankQueryIsNotSearched() {
        var calls = 0
        val m = manual(find = { calls++; emptyList() })
        m.setQuery("   ")
        m.search()
        assertEquals(0, calls)
        assertFalse(m.ui.value.loading)
    }

    @Test
    fun theResultsAreShownForTheTrimmedQuery() {
        var asked: String? = null
        val m = manual(find = { q -> asked = q; listOf(song(1), song(2)) })
        m.setQuery("  queen ")
        m.search()
        assertEquals("queen", asked)
        assertEquals(listOf(1L, 2L), m.ui.value.results.map { it.id })
        assertTrue(m.ui.value.searched)
        assertFalse(m.ui.value.loading)
        assertNull(m.ui.value.error)
    }

    @Test
    fun noResultsAreDifferentFromNotSearchedYet() {
        val m = manual()
        assertFalse(m.ui.value.searched)
        m.setQuery("nothing")
        m.search()
        assertTrue(m.ui.value.searched)
        assertTrue(m.ui.value.results.isEmpty())
        assertNull(m.ui.value.error)
    }

    @Test
    fun aFailedSearchShowsTheReason() {
        val m = manual(find = { throw IOException("offline") })
        m.setQuery("queen")
        m.search()
        assertEquals("offline", m.ui.value.error)
        assertTrue(m.ui.value.results.isEmpty())
        assertFalse(m.ui.value.loading)
    }

    @Test
    fun aNewSearchReplacesTheOneThatIsStillGoing() {
        val gate = CompletableDeferred<List<LrcTrack>>()
        val m = manual(find = { q -> if (q == "slow") gate.await() else listOf(song(2)) })
        m.setQuery("slow")
        m.search()
        assertTrue(m.ui.value.loading)

        m.setQuery("fast")
        m.search()
        assertEquals(listOf(2L), m.ui.value.results.map { it.id })
        assertFalse(m.ui.value.loading)

        gate.complete(listOf(song(1)))
        assertEquals(listOf(2L), m.ui.value.results.map { it.id })
    }

    @Test
    fun aPickedSongShowsItsOriginalFirstAndThenTheResult() {
        lateinit var m: ManualSearch
        val seen = mutableListOf<UiState>()
        m = manual(translate = { _, onPreview, onStage ->
            seen += m.opened.value!!.state
            onPreview(found)
            seen += m.opened.value!!.state
            onStage("Translating")
            seen += m.opened.value!!.state
            found
        })
        m.open(song(1))
        assertEquals(
            listOf(UiState.Loading(""), UiState.Done(found), UiState.Done(found.copy(progress = "Translating"))),
            seen,
        )
        assertEquals(UiState.Done(found), m.opened.value!!.state)
    }

    @Test
    fun aFailedTranslationBecomesAnError() {
        val m = manual(translate = { _, _, _ -> throw IOException("boom") })
        m.open(song(1))
        assertEquals(UiState.Done(LyricsResult.Error("boom")), m.opened.value!!.state)
    }

    @Test
    fun leavingASongForgetsItEvenIfItsWorkIsLateToStop() {
        val gate = CompletableDeferred<Unit>()
        // The work does not notice the cancellation and still reports: the report must not bring the song back.
        val m = manual(translate = { _, onPreview, _ ->
            withContext(NonCancellable) { gate.await() }
            onPreview(found)
            found
        })
        m.open(song(1))
        m.close()
        gate.complete(Unit)
        assertNull(m.opened.value)
    }

    @Test
    fun aLateReportOfTheFirstSongDoesNotReplaceTheSecond() {
        val gate = CompletableDeferred<Unit>()
        val m = manual(translate = { s, onPreview, _ ->
            if (s.id == 1L) withContext(NonCancellable) { gate.await() }
            onPreview(found)
            found
        })
        m.open(song(1))
        m.open(song(2))
        gate.complete(Unit)
        assertEquals(2L, m.opened.value!!.song.id)
    }
}
