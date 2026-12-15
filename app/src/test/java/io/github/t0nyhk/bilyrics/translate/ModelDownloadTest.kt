package io.github.t0nyhk.bilyrics.translate

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ModelDownloadTest {

    @Test
    fun aDownloadThatNeverEndsIsStoppedWithAnExplanation() {
        val error = try {
            runBlocking { withDownloadTimeout(50) { delay(60_000) } }
            null
        } catch (e: IOException) {
            e
        }
        assertNotNull(error)
        assertTrue(error!!.message!!.contains("not downloaded"))
        assertTrue(error.message!!.contains("VPN"))
    }

    @Test
    fun aDownloadInTimeReturnsItsResult() {
        assertEquals("done", runBlocking { withDownloadTimeout(5_000) { "done" } })
    }

    @Test
    fun otherFailuresPassThroughUnchanged() {
        val error = try {
            runBlocking { withDownloadTimeout(5_000) { throw IllegalStateException("no space left") } }
            null
        } catch (e: IllegalStateException) {
            e
        }
        assertEquals("no space left", error?.message)
    }
}
