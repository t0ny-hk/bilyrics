package io.github.t0nyhk.bilyrics.ui

import io.github.t0nyhk.bilyrics.data.LrcTrack
import io.github.t0nyhk.bilyrics.model.LyricsResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** What the search screen shows. [searched] tells "nothing found" from "nothing searched yet". */
internal data class SearchUi(
    val query: String = "",
    val loading: Boolean = false,
    val results: List<LrcTrack> = emptyList(),
    val searched: Boolean = false,
    val error: String? = null,
)

/** The song picked from the results and what is going on with its translation. */
internal data class OpenedSong(val song: LrcTrack, val state: UiState)

/**
 * The manual search in lrclib: the user types a query, picks a song from the results and the song is translated like
 * any other. The state lives here (and not in the screens), so going from a song back to the results keeps the query
 * and the results as they were.
 *
 * [findSongs] looks for songs and [translate] translates a picked song, reporting the original lyrics and the stages
 * through its two callbacks. Both are passed in, so that the logic can be tested without the network.
 */
internal class ManualSearch(
    private val scope: CoroutineScope,
    private val findSongs: suspend (String) -> List<LrcTrack>,
    private val translate: suspend (LrcTrack, (LyricsResult.Found) -> Unit, (String) -> Unit) -> LyricsResult,
) {
    private val _ui = MutableStateFlow(SearchUi())
    val ui: StateFlow<SearchUi> = _ui

    private val _opened = MutableStateFlow<OpenedSong?>(null)
    val opened: StateFlow<OpenedSong?> = _opened

    private var searchJob: Job? = null
    private var openJob: Job? = null

    fun setQuery(text: String) {
        _ui.update { it.copy(query = text) }
    }

    /** Searches for the current query. A new search replaces the one that is still going. */
    fun search() {
        val query = _ui.value.query.trim()
        if (query.isEmpty()) return
        searchJob?.cancel()
        _ui.update { it.copy(loading = true, error = null) }
        searchJob = scope.launch {
            try {
                val songs = findSongs(query)
                _ui.update { it.copy(loading = false, results = songs, searched = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        loading = false,
                        results = emptyList(),
                        searched = true,
                        error = e.message ?: e.javaClass.simpleName,
                    )
                }
            }
        }
    }

    /** Starts translating [song]: its original is shown as soon as possible, the translation follows. */
    fun open(song: LrcTrack) {
        openJob?.cancel()
        // After close() or after another song was opened, a late report of this song must not show up.
        fun publish(state: UiState) {
            if (_opened.value?.song == song) _opened.value = OpenedSong(song, state)
        }
        _opened.value = OpenedSong(song, UiState.Loading(""))
        val progress = LoadProgress(::publish)
        openJob = scope.launch {
            val state = try {
                UiState.Done(translate(song, progress::onPreview, progress::onStage))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UiState.Done(LyricsResult.Error(e.message ?: e.javaClass.simpleName))
            }
            publish(state)
        }
    }

    /** Leaves the song: whatever is still going on with it is stopped. */
    fun close() {
        openJob?.cancel()
        _opened.value = null
    }
}
