package io.github.t0nyhk.bilyrics.translate

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class PartTranslationTest {

    private fun lines(n: Int) = List(n) { "line$it" }
    private fun upper(part: List<String>) = part.map { it.uppercase() }

    @Test
    fun aLongTextIsCutIntoPartsOfAtMostTheGivenNumberOfLines() {
        val parts = splitIntoParts(lines(100), maxLines = 40, maxChars = 100_000)
        assertEquals(listOf(0 to 39, 40 to 79, 80 to 99), parts.map { it.first to it.last })
    }

    @Test
    fun partsAreAlsoLimitedByTheNumberOfCharacters() {
        val parts = splitIntoParts(List(6) { "0123456789" }, maxLines = 100, maxChars = 25)
        assertEquals(listOf(0 to 1, 2 to 3, 4 to 5), parts.map { it.first to it.last })
    }

    @Test
    fun aSingleVeryLongLineIsAPartOfItsOwn() {
        val parts = splitIntoParts(listOf("x".repeat(50)), maxLines = 40, maxChars = 25)
        assertEquals(1, parts.size)
    }

    @Test
    fun noLinesMeansNoParts() {
        assertTrue(splitIntoParts(emptyList(), 40, 2_000).isEmpty())
    }

    @Test
    fun everyPartIsTranslatedWithOneRequest() {
        var calls = 0
        val payload = lines(100)
        val result = runBlocking { translateParts(payload, 40, 100_000) { calls++; upper(it) } }
        assertEquals(3, result.parts)
        assertEquals(0, result.failedParts)
        assertEquals(3, calls)
        assertEquals(payload.map { it.uppercase() }, result.translations)
    }

    @Test
    fun aCutOffAnswerSplitsThePartUntilItFits() {
        var calls = 0
        val result = runBlocking {
            translateParts(lines(40), 40, 100_000) { part ->
                calls++
                if (part.size > 10) throw ReplyProblem("cut off")
                upper(part)
            }
        }
        assertEquals(1, result.parts)
        assertEquals(0, result.failedParts)
        assertTrue(result.translations.all { it != null })
        assertEquals(7, calls)
    }

    @Test
    fun oneBadLineDoesNotSpoilTheOthers() {
        val payload = listOf("a", "b", "bad", "d", "e", "f", "g", "h")
        val result = runBlocking {
            translateParts(payload, 40, 100_000) { part ->
                if ("bad" in part) throw ReplyProblem("wrong number of lines")
                upper(part)
            }
        }
        assertNull(result.translations[2])
        assertEquals(7, result.translations.count { it != null })
        assertEquals(1, result.parts)
        assertEquals(1, result.failedParts)
        assertNotNull(result.firstError)
    }

    @Test
    fun aWrongKeyStopsEverythingAtOnce() {
        var calls = 0
        val result = runBlocking {
            translateParts(lines(100), 40, 100_000) { calls++; throw FatalLlmException("HTTP 401") }
        }
        assertEquals(1, calls)
        assertEquals(3, result.failedParts)
        assertTrue(result.translations.all { it == null })
        assertEquals("HTTP 401", result.firstError)
    }

    @Test
    fun aNetworkFailureKeepsWhatWasTranslatedAndStopsTrying() {
        var calls = 0
        val result = runBlocking {
            translateParts(lines(100), 40, 100_000) { part ->
                calls++
                if (calls == 2) throw IOException("connection lost")
                upper(part)
            }
        }
        assertEquals(2, calls)
        assertEquals(2, result.failedParts)
        assertEquals(40, result.translations.count { it != null })
        assertEquals("connection lost", result.firstError)
    }
}
