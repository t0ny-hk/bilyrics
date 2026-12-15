package io.github.t0nyhk.bilyrics.translate

import io.github.t0nyhk.bilyrics.data.Http
import io.github.t0nyhk.bilyrics.data.HttpException
import io.github.t0nyhk.bilyrics.model.LlmConfig
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Translation by a neural network through the common chat API format (POST {address}/chat/completions). It works with
 * DeepSeek, Mistral, Groq, OpenRouter and any compatible service.
 *
 * The text is sent in parts of [PART_LINES] lines (see [translateParts]), so that no answer is long enough to hit the
 * output limit of the model. If some parts fail, the rest is still translated and the caller finishes the failed lines
 * with Google ML Kit.
 */
object LlmTranslator {

    /** At most this many lines (and [PART_CHARS] characters) go into one request. */
    internal const val PART_LINES = 40
    internal const val PART_CHARS = 2_000

    /** Pauses before the repeated attempts when the service is busy (429) or fails (5xx). */
    private val RETRY_DELAYS_MS = longArrayOf(2_000, 5_000)

    /**
     * [lines] has the translation of every input line in the same order: an empty text for an empty line and null for
     * a line that was not translated.
     */
    class Outcome(val lines: List<String?>, val parts: Int, val failedParts: Int, val firstError: String?)

    suspend fun translate(lines: List<String>, target: Lang, cfg: LlmConfig): Outcome {
        val base = cfg.url.trim().trimEnd('/')
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"

        val system = "You are a professional translator of song lyrics. The user sends a JSON array " +
            "of lyric lines. Translate every line into ${target.englishName}, preserving meaning, " +
            "tone, idioms and poetic feel. Reply with ONLY a JSON array of strings containing " +
            "exactly the same number of elements in the same order. Keep empty strings empty. " +
            "Do not add comments, numbering or code fences."

        // Empty lines (breaks between verses) are not sent: models often lose them and break the line count.
        val indexes = lines.indices.filter { lines[it].isNotBlank() }
        val payload = indexes.map { lines[it] }

        val result = translateParts(payload, PART_LINES, PART_CHARS) { part ->
            requestPart(endpoint, system, cfg, part)
        }

        val out = arrayOfNulls<String>(lines.size)
        lines.indices.filter { lines[it].isBlank() }.forEach { out[it] = "" }
        indexes.forEachIndexed { n, i -> out[i] = result.translations[n] }
        return Outcome(out.toList(), result.parts, result.failedParts, result.firstError)
    }

    private suspend fun requestPart(
        endpoint: String,
        system: String,
        cfg: LlmConfig,
        part: List<String>,
    ): List<String> {
        val body = JSONObject()
            .put("model", cfg.model.trim())
            .put("temperature", 0.2)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", JSONArray(part).toString()))
            )
            .toString()
        return parseReply(post(endpoint, body, cfg.key.trim()), part.size)
    }

    /** Wrong key, address or model is fatal; a busy or failing service is tried again a couple of times. */
    private suspend fun post(endpoint: String, body: String, key: String): String {
        var attempt = 0
        while (true) {
            try {
                return Http.postJson(endpoint, body, key)
            } catch (e: HttpException) {
                val clientError = e.code in 400..499 && e.code != 408 && e.code != 429
                if (clientError) throw FatalLlmException(e.message ?: "HTTP ${e.code}")
                if (attempt >= RETRY_DELAYS_MS.size) throw e
                delay(RETRY_DELAYS_MS[attempt++])
            }
        }
    }

    /** The translations from the answer of the model, or [ReplyProblem] if the answer cannot be used. */
    private fun parseReply(response: String, expected: Int): List<String> {
        try {
            val choice = JSONObject(response).getJSONArray("choices").getJSONObject(0)
            if (choice.optString("finish_reason") == "length") {
                throw ReplyProblem("the reply was cut off by the output limit of the model")
            }
            val message = choice.getJSONObject("message")
            val content = if (message.isNull("content")) "" else message.getString("content")
            if (content.isBlank()) throw ReplyProblem("empty reply from the model")

            val start = content.indexOf('[')
            val end = content.lastIndexOf(']')
            if (start < 0 || end <= start) throw ReplyProblem("no JSON array in the reply")
            val translated = JSONArray(content.substring(start, end + 1))
            if (translated.length() != expected) {
                throw ReplyProblem("model returned ${translated.length()} lines instead of $expected")
            }
            return List(expected) { translated.optString(it, "").trim() }
        } catch (e: JSONException) {
            throw ReplyProblem("the reply of the model is not valid JSON")
        }
    }
}
