package io.github.t0nyhk.bilyrics.translate

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.io.IOException

/** How long the download of a language model may take. The models are about 30 MB each. */
internal const val MODEL_DOWNLOAD_TIMEOUT_MS = 5 * 60_000L

/**
 * Runs [block] (a model download) for at most [timeoutMs]. A download that cannot start (no connection, a VPN that
 * does not let the Android Download Manager through, a disabled Download Manager) never fails, it just waits, so
 * without a limit the screen would say "downloading" forever. After the limit there is an IOException with a reason.
 */
internal suspend fun <T> withDownloadTimeout(timeoutMs: Long, block: suspend () -> T): T = try {
    withTimeout(timeoutMs) { block() }
} catch (e: TimeoutCancellationException) {
    throw IOException(
        "the language model was not downloaded in ${timeoutMs / 1000} s " +
            "(check the internet connection, the VPN and the Download Manager of the phone)"
    )
}
