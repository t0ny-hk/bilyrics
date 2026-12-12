package io.github.t0nyhk.bilyrics.translate

import com.google.mlkit.nl.translate.TranslateLanguage
import java.util.Locale

/**
 * Languages the songs can be translated into. [nativeName] is the language's name in itself (the usual way in language
 * pickers), [englishName] is a hint for the neural network.
 */
enum class Lang(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val mlKitCode: String,
) {
    EN("en", "English", "English", TranslateLanguage.ENGLISH),
    ZH("zh", "中文", "Simplified Chinese", TranslateLanguage.CHINESE),
    RU("ru", "Русский", "Russian", TranslateLanguage.RUSSIAN),
    KO("ko", "한국어", "Korean", TranslateLanguage.KOREAN),
    JA("ja", "日本語", "Japanese", TranslateLanguage.JAPANESE),
    DE("de", "Deutsch", "German", TranslateLanguage.GERMAN),
    FR("fr", "Français", "French", TranslateLanguage.FRENCH),
    IT("it", "Italiano", "Italian", TranslateLanguage.ITALIAN),
    AR("ar", "العربية", "Arabic", TranslateLanguage.ARABIC),
    HI("hi", "हिन्दी", "Hindi", TranslateLanguage.HINDI),
    ES("es", "Español", "Spanish", TranslateLanguage.SPANISH),
    PT("pt", "Português", "Portuguese", TranslateLanguage.PORTUGUESE);

    companion object {
        fun fromCode(code: String?): Lang? = Lang.entries.firstOrNull { it.code == code }

        /** The system language if it is in the list, otherwise English. */
        fun fromSystem(): Lang = fromCode(Locale.getDefault().language) ?: EN
    }
}
