package io.github.t0nyhk.bilyrics.data

import io.github.t0nyhk.bilyrics.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpTest {

    @Test
    fun userAgentHasNameVersionAndProjectLink() {
        // lrclib requires clients to identify themselves like this: https://lrclib.net/docs
        assertTrue(Http.APP_UA.startsWith("BiLyrics/${BuildConfig.VERSION_NAME} ("))
        assertTrue(Http.APP_UA.contains("https://github.com/t0ny-hk/bilyrics"))
    }

    @Test
    fun retryAfterIsHonoredInSeconds() {
        assertEquals(10_000L, Http.retryDelayMs("10", 0.0))
        assertEquals(5_000L, Http.retryDelayMs(" 5 ", 0.0))
    }

    @Test
    fun retryAfterGetsTheRandomExtraDelay() {
        assertEquals(12_500L, Http.retryDelayMs("10", 0.25))
    }

    @Test
    fun missingOrInvalidRetryAfterMeansThirtySeconds() {
        assertEquals(30_000L, Http.retryDelayMs(null, 0.0))
        assertEquals(30_000L, Http.retryDelayMs("abc", 0.0))
    }

    @Test
    fun retryAfterIsLimitedToOneSecondAndTenMinutes() {
        assertEquals(1_000L, Http.retryDelayMs("0", 0.0))
        assertEquals(600_000L, Http.retryDelayMs("99999", 0.0))
    }
}
