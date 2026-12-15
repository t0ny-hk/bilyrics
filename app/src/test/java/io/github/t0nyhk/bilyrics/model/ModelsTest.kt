package io.github.t0nyhk.bilyrics.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {

    private fun item(note: Note?, sourceLang: String? = "fr") = HistoryItem(
        key = "k", artist = "A", title = "T", sourceLang = sourceLang, target = "en", note = note, savedAt = 0L,
    )

    @Test
    fun lyricLineWithoutTextIsABreak() {
        assertTrue(LyricLine("", "").isBreak)
        assertTrue(LyricLine("  ", "").isBreak)
        assertFalse(LyricLine("a", "").isBreak)
        assertFalse(LyricLine("", "b").isBreak)
    }

    @Test
    fun lyricLineHasATimeOnlyWhenItIsKnown() {
        assertFalse(LyricLine("a", "b").isTimed)
        assertTrue(LyricLine("a", "b", startMs = 0).isTimed)
        assertTrue(LyricLine("a", "b", startMs = 1_500).isTimed)
    }

    @Test
    fun historyItemIsTranslatedOnlyWhenATranslatorSucceeded() {
        assertTrue(item(Note.TRANSLATED_ML_KIT).translated)
        assertTrue(item(Note.TRANSLATED_LLM).translated)
        assertFalse(item(Note.LLM_PARTLY_FAILED).translated)
        assertFalse(item(Note.LLM_FAILED_USED_ML_KIT).translated)
        assertFalse(item(Note.TRANSLATION_FAILED).translated)
        assertFalse(item(null).translated)
    }

    @Test
    fun sourceBaseIsTheLanguageWithoutTheScript() {
        assertEquals("ja", item(null, sourceLang = "ja-Latn").sourceBase)
        assertEquals("fr", item(null, sourceLang = "FR").sourceBase)
        assertNull(item(null, sourceLang = null).sourceBase)
    }

    @Test
    fun llmConfigNeedsKeyAddressAndModel() {
        assertFalse(LlmConfig().isConfigured)
        assertFalse(LlmConfig(key = "k", url = "https://x.test", model = " ").isConfigured)
        assertTrue(LlmConfig(key = "k", url = "https://x.test", model = "m").isConfigured)
    }

    @Test
    fun llmProfileTitleShowsModelAndSite() {
        assertEquals("gpt · api.example.com", LlmProfile("1", "k", "https://www.api.example.com/v1", "gpt").title)
        assertEquals("gpt", LlmProfile("1", "k", "", "gpt").title)
    }

    @Test
    fun lrclibLinkPointsToTheSongPage() {
        assertEquals("https://lrclib.net/tracks/123", lrclibLink("https://lrclib.net/tracks/123"))
        assertEquals("https://lrclib.net/tracks/45", lrclibLink("https://lrclib.net/api/get/45"))
    }

    @Test
    fun lrclibLinkFallsBackToTheMainPage() {
        assertEquals("https://lrclib.net", lrclibLink("something else"))
    }
}
