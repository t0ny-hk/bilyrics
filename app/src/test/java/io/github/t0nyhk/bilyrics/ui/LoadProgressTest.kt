package io.github.t0nyhk.bilyrics.ui

import io.github.t0nyhk.bilyrics.model.LyricLine
import io.github.t0nyhk.bilyrics.model.LyricsResult
import io.github.t0nyhk.bilyrics.model.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadProgressTest {
    private val found = LyricsResult.Found("url", listOf(LyricLine("a", "")), "lrclib", null)

    private fun collect(block: (LoadProgress) -> Unit): List<UiState> {
        val shown = mutableListOf<UiState>()
        block(LoadProgress { shown += it })
        return shown
    }

    @Test
    fun beforeTheLyricsAreFoundAStageIsALoadingScreen() {
        assertEquals(listOf<UiState>(UiState.Loading("Searching")), collect { it.onStage("Searching") })
    }

    @Test
    fun theLyricsAreShownAsSoonAsTheyAreFound() {
        assertEquals(listOf<UiState>(UiState.Done(found)), collect { it.onPreview(found) })
    }

    @Test
    fun afterThatAStageIsAChipOverTheLyrics() {
        val shown = collect {
            it.onStage("Looking for the original")
            it.onPreview(found)
            it.onStage("Translating (the model is downloaded)")
        }
        assertEquals(
            listOf<UiState>(
                UiState.Loading("Looking for the original"),
                UiState.Done(found),
                UiState.Done(found.copy(progress = "Translating (the model is downloaded)")),
            ),
            shown,
        )
    }

    private fun found(note: Note?) = LyricsResult.Found("url", emptyList(), "lrclib", note)

    @Test
    fun aFailedMlKitTranslationIsRepeatedEvenWithoutANeuralNetwork() {
        assertTrue(found(Note.TRANSLATION_FAILED).worthRetrying(llmConfigured = false))
        assertTrue(found(Note.TRANSLATION_FAILED).worthRetrying(llmConfigured = true))
    }

    @Test
    fun aFailedNeuralNetworkIsRepeatedOnlyIfOneIsConnected() {
        assertTrue(found(Note.LLM_FAILED_USED_ML_KIT).worthRetrying(llmConfigured = true))
        assertTrue(found(Note.LLM_PARTLY_FAILED).worthRetrying(llmConfigured = true))
        assertFalse(found(Note.LLM_FAILED_USED_ML_KIT).worthRetrying(llmConfigured = false))
        assertFalse(found(Note.LLM_PARTLY_FAILED).worthRetrying(llmConfigured = false))
    }

    @Test
    fun aFinishedTranslationIsLeftAlone() {
        assertFalse(found(Note.TRANSLATED_ML_KIT).worthRetrying(llmConfigured = true))
        assertFalse(found(Note.TRANSLATED_LLM).worthRetrying(llmConfigured = true))
        assertFalse(found(null).worthRetrying(llmConfigured = true))
    }

    @Test
    fun errorsAndMissingSongsAreLookedUpAgain() {
        assertTrue(LyricsResult.Error("network").worthRetrying(llmConfigured = false))
        assertTrue(LyricsResult.NotFound.worthRetrying(llmConfigured = false))
    }
}
