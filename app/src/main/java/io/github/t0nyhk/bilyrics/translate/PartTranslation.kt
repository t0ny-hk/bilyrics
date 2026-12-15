package io.github.t0nyhk.bilyrics.translate

import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * The model answered, but the answer cannot be used as it is: it was cut off by the output limit, it is not JSON or
 * it has the wrong number of lines. A smaller part has a good chance to go through, so the part is split.
 */
internal class ReplyProblem(message: String) : IOException(message)

/** Trying again is pointless: the key, the address or the model name is wrong. */
internal class FatalLlmException(message: String) : IOException(message)

/**
 * The result of translating a list of lines in parts: [translations] is in the order of the input, with null for
 * the lines that were not translated. [parts] is the number of parts the text was cut into and [failedParts] is how
 * many of them have at least one line that was not translated.
 */
internal class PartsResult(
    val translations: List<String?>,
    val parts: Int,
    val failedParts: Int,
    val firstError: String?,
)

/** Cuts [payload] into consecutive ranges of at most [maxLines] lines and [maxChars] characters. */
internal fun splitIntoParts(payload: List<String>, maxLines: Int, maxChars: Int): List<IntRange> {
    val parts = ArrayList<IntRange>()
    var start = 0
    var chars = 0
    for (i in payload.indices) {
        val tooMany = i - start >= maxLines
        val tooLong = i > start && chars + payload[i].length > maxChars
        if (tooMany || tooLong) {
            parts += start until i
            start = i
            chars = 0
        }
        chars += payload[i].length
    }
    if (payload.isNotEmpty()) parts += start until payload.size
    return parts
}

/**
 * Translates [payload] part by part with [request], which gets some lines and returns their translations.
 *
 * A song is never sent in one piece: a long answer can hit the output limit of the model (4096 tokens by default at
 * some services), and then everything that was paid for is lost. What happens to a part:
 * - [ReplyProblem]: the part is split in half and both halves are tried again, down to single lines;
 * - [FatalLlmException] or any other failure (network, server errors that did not go away): the remaining parts are
 *   not even tried, because they would fail the same way.
 * Whatever was translated is kept; the lines that were not are left null.
 */
internal suspend fun translateParts(
    payload: List<String>,
    maxLines: Int,
    maxChars: Int,
    request: suspend (List<String>) -> List<String>,
): PartsResult {
    val out = arrayOfNulls<String>(payload.size)
    var firstError: String? = null
    var aborted = false

    suspend fun solve(from: Int, to: Int) {
        if (aborted) return
        try {
            val reply = request(payload.subList(from, to))
            if (reply.size != to - from) {
                throw ReplyProblem("model returned ${reply.size} lines instead of ${to - from}")
            }
            reply.forEachIndexed { i, line -> out[from + i] = line }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ReplyProblem) {
            if (firstError == null) firstError = e.message
            if (to - from > 1) {
                val middle = (from + to) / 2
                solve(from, middle)
                solve(middle, to)
            }
        } catch (e: Exception) {
            if (firstError == null) firstError = e.message ?: e.javaClass.simpleName
            aborted = true
        }
    }

    val parts = splitIntoParts(payload, maxLines, maxChars)
    for (part in parts) solve(part.first, part.last + 1)

    val failedParts = parts.count { part -> part.any { out[it] == null } }
    return PartsResult(out.toList(), parts.size, failedParts, firstError)
}
