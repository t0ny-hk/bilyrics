package io.github.t0nyhk.bilyrics.data

import io.github.t0nyhk.bilyrics.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

object Http {
    /**
     * Application name, version and project link. lrclib requires clients to identify themselves this way
     * (https://lrclib.net/docs, "Client identification"). The version always matches the app's versionName.
     */
    val APP_UA: String = "BiLyrics/${BuildConfig.VERSION_NAME} (https://github.com/t0ny-hk/bilyrics)"

    private const val DEFAULT_RETRY_SEC = 30L
    private const val MAX_RETRY_SEC = 600L

    /** lrclib asks clients to add a random extra delay of up to 30% to Retry-After. */
    private const val MAX_JITTER = 0.3

    /** Until when (ms) lrclib asked us not to send requests (a 429/503 answer with Retry-After). */
    @Volatile private var pausedUntil = 0L

    /**
     * Returns the response body, or null if there is nothing to return: 404/410 mean "not found", and 400 means
     * lrclib could not use the parameters (for example, an empty title), which is the same for the user.
     * Any other failure is an IOException.
     */
    fun get(
        url: String,
        userAgent: String = APP_UA,
        accept: String = "application/json",
        headers: Map<String, String> = emptyMap(),
    ): String? {
        val wait = pausedUntil - System.currentTimeMillis()
        if (wait > 0) throw IOException("the lyrics service asked to wait (${wait / 1000 + 1} s)")
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8_000
            conn.readTimeout = 12_000
            conn.setRequestProperty("User-Agent", userAgent)
            conn.setRequestProperty("Lrclib-Client", userAgent)
            conn.setRequestProperty("Accept", accept)
            headers.forEach { (name, value) -> conn.setRequestProperty(name, value) }
            // Only the status code and Retry-After are trusted: error bodies are not guaranteed to be JSON.
            return when (val code = conn.responseCode) {
                200 -> conn.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8)
                400, 404, 410 -> null
                429, 503 -> {
                    val delayMs = retryDelayMs(conn.getHeaderField("Retry-After"), Random.nextDouble(0.0, MAX_JITTER))
                    pausedUntil = System.currentTimeMillis() + delayMs
                    throw IOException("HTTP $code (retry after ${delayMs / 1000} s)")
                }
                else -> throw IOException("HTTP $code")
            }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * How long to stay silent after a 429/503: the Retry-After value in seconds (30 s if it is missing or not a
     * number, at least 1 s and at most 10 min) plus [jitter], a fraction of that delay.
     */
    internal fun retryDelayMs(retryAfter: String?, jitter: Double): Long {
        val sec = (retryAfter?.trim()?.toLongOrNull() ?: DEFAULT_RETRY_SEC).coerceIn(1L, MAX_RETRY_SEC)
        return (sec * 1000 * (1 + jitter)).toLong()
    }

    /** POST with a JSON body and an access key (Bearer). Any failure is an IOException. */
    fun postJson(url: String, body: String, bearer: String, timeoutMs: Int = 90_000): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 15_000
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Authorization", "Bearer $bearer")
            conn.setRequestProperty("User-Agent", APP_UA)
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { it.readBytes() }?.toString(Charsets.UTF_8).orEmpty()
            if (code !in 200..299) throw HttpException(code, "HTTP $code: ${text.take(200)}")
            return text
        } finally {
            conn.disconnect()
        }
    }
}

/** The server answered with an error status [code]. */
class HttpException(val code: Int, message: String) : IOException(message)
