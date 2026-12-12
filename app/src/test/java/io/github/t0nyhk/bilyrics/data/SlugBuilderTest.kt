package io.github.t0nyhk.bilyrics.data

import io.github.t0nyhk.bilyrics.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class SlugBuilderTest {

    @Test
    fun cleanTitleRemovesFeaturingInBrackets() {
        assertEquals("Song", SlugBuilder.cleanTitle("Song (feat. Someone)"))
        assertEquals("Song", SlugBuilder.cleanTitle("Song [ft. Someone]"))
    }

    @Test
    fun cleanTitleRemovesFeaturingWithoutBrackets() {
        assertEquals("Song", SlugBuilder.cleanTitle("Song ft. Someone"))
        assertEquals("Song", SlugBuilder.cleanTitle("Song featuring Someone"))
    }

    @Test
    fun cleanTitleKeepsWordsThatMerelyEndWithFt() {
        // "ft" and "feat" are only cut when they are separate words.
        assertEquals("Lift Me Up", SlugBuilder.cleanTitle("Lift Me Up"))
        assertEquals("Soft Cell", SlugBuilder.cleanTitle("Soft Cell"))
        assertEquals("Defeat the Night", SlugBuilder.cleanTitle("Defeat the Night"))
    }

    @Test
    fun cleanTitleRemovesDashSuffixAndBrackets() {
        assertEquals("Yesterday", SlugBuilder.cleanTitle("Yesterday - Remastered 2009"))
        assertEquals("Song", SlugBuilder.cleanTitle("Song (Live at Wembley)"))
    }

    @Test
    fun cleanTitleFallsBackToTheOriginalWhenNothingIsLeft() {
        assertEquals("(feat. X)", SlugBuilder.cleanTitle("(feat. X)"))
    }

    @Test
    fun primaryArtistTakesTheFirstOfSeveral() {
        assertEquals("Artist A", SlugBuilder.primaryArtist("Artist A feat. Artist B"))
        assertEquals("A", SlugBuilder.primaryArtist("A & B"))
        assertEquals("A", SlugBuilder.primaryArtist("A, B"))
        assertEquals("Solo Artist", SlugBuilder.primaryArtist("Solo Artist"))
    }

    @Test
    fun slugDropsAccentsApostrophesAndPunctuation() {
        assertEquals("beyonce", SlugBuilder.slug("Beyoncé"))
        assertEquals("dont_stop", SlugBuilder.slug("Don't Stop"))
        assertEquals("", SlugBuilder.slug("  !! "))
    }

    @Test
    fun slugKeepsLettersOfOtherAlphabets() {
        assertEquals("слава_кпсс", SlugBuilder.slug("Слава КПСС"))
    }

    @Test
    fun slugIsAtMost80Characters() {
        assertEquals(80, SlugBuilder.slug("a".repeat(100)).length)
    }

    @Test
    fun cacheKeyJoinsArtistAndTitle() {
        val track = Track(artist = "Queen", title = "Bohemian Rhapsody", sourcePackage = null, playing = false)
        assertEquals("queen__bohemian_rhapsody", SlugBuilder.cacheKey(track))
    }
}
