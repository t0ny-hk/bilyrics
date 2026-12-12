package io.github.t0nyhk.bilyrics.translate

import io.github.t0nyhk.bilyrics.data.Http
import io.github.t0nyhk.bilyrics.model.LlmConfig
import io.github.t0nyhk.bilyrics.model.LyricLine
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Translation by a neural network through the common chat API format (POST {address}/chat/completions). It works with
 * DeepSeek, Mistral, Groq, OpenRouter and any compatible service. Any error (network, key, invalid response, wrong
 * number of lines) is an exception; the app then switches to Google ML Kit.
 */
object LlmTranslator {

    fun translate(lines: List<String>, target: Lang, cfg: LlmConfig): List<LyricLine> {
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

        val body = JSONObject()
            .put("model", cfg.model.trim())
            .put("temperature", 0.2)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", JSONArray(payload).toString()))
            )
            .toString()

        val response = Http.postJson(endpoint, body, cfg.key.trim())
        val message = JSONObject(response)
            .getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message")
        val content = if (message.isNull("content")) "" else message.getString("content")
        if (content.isBlank()) throw IOException("empty reply from the model")

        val start = content.indexOf('[')
        val end = content.lastIndexOf(']')
        if (start < 0 || end <= start) throw IOException("no JSON array in the reply")
        val translated = JSONArray(content.substring(start, end + 1))
        if (translated.length() != payload.size) {
            throw IOException("model returned ${translated.length()} lines instead of ${payload.size}")
        }

        val byIndex = indexes.withIndex().associate { (n, i) -> i to translated.optString(n, "").trim() }
        return lines.indices.map { i ->
            if (lines[i].isBlank()) LyricLine("", "") else LyricLine(lines[i], byIndex[i].orEmpty())
        }
    }
}
