package io.github.t0nyhk.bilyrics.data

import android.content.Context
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.model.HistoryEntry
import io.github.t0nyhk.bilyrics.model.HistoryItem
import io.github.t0nyhk.bilyrics.model.LlmConfig
import io.github.t0nyhk.bilyrics.model.LyricLine
import io.github.t0nyhk.bilyrics.model.LyricsResult
import io.github.t0nyhk.bilyrics.model.Note
import io.github.t0nyhk.bilyrics.model.Track
import io.github.t0nyhk.bilyrics.translate.Lang
import io.github.t0nyhk.bilyrics.translate.LlmTranslator
import io.github.t0nyhk.bilyrics.translate.MachineTranslator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * The pipeline: the original from lrclib → detect the song's language →
 * • song language = translation language → show only the original;
 * • otherwise translate with the neural network (if connected), and with Google ML Kit on error or without one.
 * Successful results are cached on the phone; the history is built from the same files.
 */
class LyricsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dir = File(context.filesDir, "lyrics_v7").apply { mkdirs() }

    init {
        // The cache of the previous version had no titles and languages, so it does not appear in the history.
        File(context.filesDir, "lyrics_v6").takeIf { it.exists() }?.deleteRecursively()
    }

    // ---- "not found" results are remembered for a few hours so lrclib is not hit with repeated requests
    private val notFoundFile = File(context.filesDir, "not_found_v1.json")

    private fun notFoundMap(): JSONObject =
        runCatching { JSONObject(notFoundFile.readText()) }.getOrDefault(JSONObject())

    private fun isRecentlyNotFound(track: Track): Boolean {
        val at = notFoundMap().optLong(SlugBuilder.cacheKey(track), 0L)
        return at > 0 && System.currentTimeMillis() - at < NOT_FOUND_TTL_MS
    }

    private fun rememberNotFound(track: Track) {
        val now = System.currentTimeMillis()
        val map = notFoundMap()
        map.keys().asSequence().toList().forEach { if (now - map.optLong(it) > NOT_FOUND_TTL_MS) map.remove(it) }
        map.put(SlugBuilder.cacheKey(track), now)
        runCatching { notFoundFile.writeText(map.toString()) }
    }

    /** Forgets the "not found" result for a song (for example, after a swipe down) so it is searched again. */
    fun forgetNotFound(track: Track) {
        val map = notFoundMap()
        map.remove(SlugBuilder.cacheKey(track))
        runCatching { notFoundFile.writeText(map.toString()) }
    }

    /** What is known about the song while it is being processed: needed for the cache entry. */
    private class Ctx(val key: String, val song: LrcTrack, val sourceTag: String?, val target: Lang, val engine: String)

    /** The result and the song it was obtained for (this may be a fallback and not the one that was first). */
    class Loaded(val result: LyricsResult, val track: Track)

    /**
     * Looks up the lyrics for [track]. If there are none (not a "network error" but really "not found"), the fallback
     * song from [alternatives] is tried: another session that looks more like music (for example, VK Music while a
     * voice message is "playing"). The fallback is requested only after the main one fails, so data of other sessions
     * is not sent over the network without need.
     * [llm] is the neural network settings or null; [onStage] is called from a background thread.
     */
    suspend fun load(
        track: Track,
        alternatives: List<Track>,
        target: Lang,
        llm: LlmConfig?,
        onStage: (String) -> Unit = {},
    ): Loaded {
        val first = loadOne(track, target, llm, onStage)
        if (first !is LyricsResult.NotFound) return Loaded(first, track)

        val firstKey = SlugBuilder.cacheKey(track)
        for (alt in alternatives.filter { SlugBuilder.cacheKey(it) != firstKey }.take(MAX_ALTERNATIVES)) {
            val r = loadOne(alt, target, llm, onStage)
            if (r is LyricsResult.Found) return Loaded(r, alt)
        }
        return Loaded(first, track)
    }

    private suspend fun loadOne(
        track: Track,
        target: Lang,
        llm: LlmConfig?,
        onStage: (String) -> Unit,
    ): LyricsResult = withContext(Dispatchers.IO) {
        val engine = if (llm != null) "llm" else "mlkit"
        val key = "${SlugBuilder.cacheKey(track)}__${target.code}__$engine"
        readFile(File(dir, "$key.json"))?.let { return@withContext it.found }

        if (isRecentlyNotFound(track)) return@withContext LyricsResult.NotFound

        onStage(appContext.getString(R.string.stage_lrclib))
        val song: LrcTrack? = try {
            LrcLib.find(track)
        } catch (e: IOException) {
            return@withContext LyricsResult.Error(
                appContext.getString(R.string.error_network, e.message ?: e.javaClass.simpleName)
            )
        } catch (e: JSONException) {
            return@withContext LyricsResult.Error(appContext.getString(R.string.error_lrclib))
        }
        if (song == null) {
            rememberNotFound(track)
            return@withContext LyricsResult.NotFound
        }
        val lines = song.lines.take(MAX_LINES)

        val sourceTag = try {
            MachineTranslator.detectLanguage(lines)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            null
        }
        val ctx = Ctx(key, song, sourceTag, target, engine)

        // The song is already in the translation language, so there is nothing to translate.
        if (sourceTag != null && sameLanguage(sourceTag, target)) {
            val result = found(ctx, lines.map { LyricLine(it, "") }, null)
            writeCache(ctx, result)
            return@withContext result
        }

        translate(ctx, lines, llm, onStage)
    }

    private suspend fun translate(
        ctx: Ctx,
        lines: List<String>,
        llm: LlmConfig?,
        onStage: (String) -> Unit,
    ): LyricsResult.Found {
        var llmFailed = false
        var llmError: String? = null

        if (llm != null) {
            onStage(appContext.getString(R.string.stage_translating))
            try {
                val result = found(ctx, LlmTranslator.translate(lines, ctx.target, llm), Note.TRANSLATED_LLM)
                writeCache(ctx, result)
                return result
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                llmFailed = true // fallback: ML Kit
                llmError = e.message ?: e.javaClass.simpleName
            }
        }

        onStage(
            appContext.getString(
                if (MachineTranslator.needsDownload(ctx.sourceTag, ctx.target)) R.string.stage_translating_mlkit
                else R.string.stage_translating
            )
        )
        return try {
            if (ctx.sourceTag == null) error("language of the song is unknown")
            val translated = MachineTranslator.translate(lines, ctx.sourceTag, ctx.target)
            if (llmFailed) {
                // not cached: the neural network will be tried again next time
                found(ctx, translated, Note.LLM_FAILED_USED_ML_KIT, llmError)
            } else {
                found(ctx, translated, Note.TRANSLATED_ML_KIT).also { writeCache(ctx, it) }
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            // The original is shown but not cached, so the translation will be tried again next time.
            found(
                ctx,
                lines.map { LyricLine(it, "") },
                Note.TRANSLATION_FAILED,
                e.message ?: e.javaClass.simpleName,
            )
        }
    }

    private fun found(ctx: Ctx, lines: List<LyricLine>, note: Note?, detail: String? = null) =
        LyricsResult.Found(ctx.song.url, lines, "lrclib", note, detail)

    /** Whether the song's language (a code like "fr" or "ja-Latn") matches the translation language. */
    private fun sameLanguage(sourceTag: String, target: Lang): Boolean {
        val base = sourceTag.substringBefore('-').lowercase()
        // Latin letters in Japanese/Chinese/Russian and so on are a transcription, so it needs to be translated.
        val romanized = sourceTag.contains("Latn", ignoreCase = true) && target.code in NON_LATIN
        return base == target.code && !romanized
    }

    // ---------- history ----------

    /** All saved songs, newest first. */
    suspend fun history(): List<HistoryItem> = withContext(Dispatchers.IO) {
        (dir.listFiles { f -> f.extension == "json" } ?: emptyArray())
            .mapNotNull { readFile(it)?.item }
            .sortedByDescending { it.savedAt }
    }

    suspend fun entry(key: String): HistoryEntry? = withContext(Dispatchers.IO) {
        readFile(File(dir, "$key.json"))
    }

    suspend fun delete(key: String) = withContext(Dispatchers.IO) {
        File(dir, "$key.json").delete()
        Unit
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dir.listFiles()?.forEach { it.delete() }
        Unit
    }

    // ---------- cache ----------

    private fun readFile(f: File): HistoryEntry? {
        if (!f.exists()) return null
        return try {
            val obj = JSONObject(f.readText())
            val arr = obj.getJSONArray("lines")
            val lines = List(arr.length()) { i ->
                val p = arr.getJSONArray(i)
                LyricLine(p.getString(0), p.getString(1))
            }
            val note = if (obj.isNull("note")) null else Note.valueOf(obj.getString("note"))
            val found = LyricsResult.Found(
                url = obj.getString("url"),
                lines = lines,
                source = obj.getString("source"),
                note = note,
            )
            val item = HistoryItem(
                key = f.nameWithoutExtension,
                artist = obj.getString("artist"),
                title = obj.getString("title"),
                sourceLang = if (obj.isNull("sourceLang")) null else obj.getString("sourceLang"),
                target = obj.getString("target"),
                note = note,
                savedAt = obj.optLong("savedAt", 0L),
            )
            HistoryEntry(item, found)
        } catch (_: Exception) {
            f.delete()
            null
        }
    }

    private fun writeCache(ctx: Ctx, r: LyricsResult.Found) {
        val arr = JSONArray()
        r.lines.forEach { arr.put(JSONArray().put(it.original).put(it.translation)) }
        val obj = JSONObject()
            .put("url", r.url)
            .put("source", r.source)
            .put("note", r.note?.name ?: JSONObject.NULL)
            .put("artist", ctx.song.artist)
            .put("title", ctx.song.title)
            .put("sourceLang", ctx.sourceTag ?: JSONObject.NULL)
            .put("target", ctx.target.code)
            .put("engine", ctx.engine)
            .put("savedAt", System.currentTimeMillis())
            .put("lines", arr)
        File(dir, "${ctx.key}.json").writeText(obj.toString())
    }

    private companion object {
        const val MAX_LINES = 300
        /** How many fallback songs to try after the main one fails. */
        const val MAX_ALTERNATIVES = 1
        const val NOT_FOUND_TTL_MS = 6 * 60 * 60 * 1000L
        val NON_LATIN = setOf("zh", "ja", "ko", "ru", "ar", "hi")
    }
}
