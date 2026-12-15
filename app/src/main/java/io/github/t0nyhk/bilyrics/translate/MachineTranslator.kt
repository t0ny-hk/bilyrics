package io.github.t0nyhk.bilyrics.translate

import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import io.github.t0nyhk.bilyrics.model.LyricLine
import kotlinx.coroutines.tasks.await

/**
 * Google ML Kit: detects the song's language and translates on the phone (free, no keys). A model (~30 MB) is
 * downloaded the first time a language is used; after that it works offline.
 */
object MachineTranslator {

    /** Song language code (for example "fr" or "ja-Latn"), or null if it could not be detected. */
    suspend fun detectLanguage(lines: List<String>): String? {
        val sample = lines.filter { it.isNotBlank() }.take(15).joinToString(". ")
        val identifier = LanguageIdentification.getClient()
        val tag = try {
            identifier.identifyLanguage(sample).await()
        } finally {
            identifier.close()
        }
        return tag.takeIf { it != "und" }
    }

    /**
     * Whether anything has to be downloaded for this language pair (ML Kit translates through English, so models of the
     * source, the target and, if neither is English, English are needed). If the check failed, we assume nothing needs
     * to be downloaded (the plain text is shown).
     */
    suspend fun needsDownload(sourceTag: String?, target: Lang): Boolean = try {
        val source = sourceTag?.let { TranslateLanguage.fromLanguageTag(it.substringBefore('-')) }
        if (source == null) false
        else {
            val manager = RemoteModelManager.getInstance()
            val codes = setOf(source, target.mlKitCode, TranslateLanguage.ENGLISH)
            codes.any { code ->
                !manager.isModelDownloaded(TranslateRemoteModel.Builder(code).build()).await()
            }
        }
    } catch (e: Exception) {
        false
    }

    /** Translates the lines from [sourceTag] into [target]. Throws an exception on failure. */
    suspend fun translate(lines: List<String>, sourceTag: String, target: Lang): List<LyricLine> {
        val source = TranslateLanguage.fromLanguageTag(sourceTag.substringBefore('-'))
            ?: error("language not supported: $sourceTag")

        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(target.mlKitCode)
                .build()
        )
        try {
            withDownloadTimeout(MODEL_DOWNLOAD_TIMEOUT_MS) { translator.downloadModelIfNeeded().await() }
            return lines.map { line ->
                if (line.isBlank()) LyricLine("", "")
                else LyricLine(line, translator.translate(line).await())
            }
        } finally {
            translator.close()
        }
    }
}
