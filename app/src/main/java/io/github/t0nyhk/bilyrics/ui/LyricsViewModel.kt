package io.github.t0nyhk.bilyrics.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.data.LrcLib
import io.github.t0nyhk.bilyrics.data.LyricsRepository
import io.github.t0nyhk.bilyrics.data.SecretStore
import io.github.t0nyhk.bilyrics.model.HistoryEntry
import io.github.t0nyhk.bilyrics.model.HistoryItem
import io.github.t0nyhk.bilyrics.model.LlmConfig
import io.github.t0nyhk.bilyrics.model.LlmProfile
import io.github.t0nyhk.bilyrics.model.LyricsResult
import io.github.t0nyhk.bilyrics.model.Note
import io.github.t0nyhk.bilyrics.model.Track
import io.github.t0nyhk.bilyrics.service.NowPlaying
import io.github.t0nyhk.bilyrics.translate.Lang
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

sealed interface UiState {
    data object Idle : UiState
    data class Loading(val stage: String) : UiState
    data class Done(val result: LyricsResult) : UiState
}

/**
 * Turns the reports of a lookup into what the screen shows: before the lyrics are found it is a "loading" screen, and
 * once they are found the lyrics stay on the screen while the translation is going, with the current stage as a chip.
 */
internal class LoadProgress(private val publish: (UiState) -> Unit) {
    private val preview = AtomicReference<LyricsResult.Found?>(null)

    /** The original lyrics were found: show them at once. */
    fun onPreview(found: LyricsResult.Found) {
        preview.set(found)
        publish(UiState.Done(found))
    }

    /** The app started the next stage. */
    fun onStage(stage: String) {
        val found = preview.get()
        publish(if (found == null) UiState.Loading(stage) else UiState.Done(found.copy(progress = stage)))
    }
}

/**
 * Whether a swipe down should look the song up again. A translation that failed is repeated (a neural network that
 * failed only matters if one is connected); a song that was translated, or has nothing to translate, is left as it is.
 */
internal fun LyricsResult.worthRetrying(llmConfigured: Boolean): Boolean = when (this) {
    is LyricsResult.Error, LyricsResult.NotFound -> true
    is LyricsResult.Found -> when (note) {
        Note.TRANSLATION_FAILED -> true
        Note.LLM_PARTLY_FAILED, Note.LLM_FAILED_USED_ML_KIT -> llmConfigured
        else -> false
    }
}

class LyricsViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = LyricsRepository(app)
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /**
     * The song shown in the header: the one the lyrics were actually obtained for. Usually it is what is playing, but
     * if it has no lyrics and another session was playing real music, that one is shown.
     */
    private val _shown = MutableStateFlow<Track?>(null)
    val track: StateFlow<Track?> = _shown.asStateFlow()

    private val _state = MutableStateFlow<UiState>(UiState.Idle)
    val state: StateFlow<UiState> = _state.asStateFlow()

    // ---------- appearance settings ----------

    private val _hideTranslation = MutableStateFlow(prefs.getBoolean(KEY_HIDE, false))
    val hideTranslation: StateFlow<Boolean> = _hideTranslation.asStateFlow()

    /** null = the user has not chosen anything, the theme follows the system. */
    private val _darkOverride = MutableStateFlow(
        if (prefs.contains(KEY_DARK)) prefs.getBoolean(KEY_DARK, false) else null
    )
    val darkOverride: StateFlow<Boolean?> = _darkOverride.asStateFlow()

    /** 0 = small, 1 = medium, 2 = large. */
    private val _fontSize = MutableStateFlow(prefs.getInt(KEY_FONT, 1))
    val fontSize: StateFlow<Int> = _fontSize.asStateFlow()

    fun setHideTranslation(value: Boolean) {
        _hideTranslation.value = value
        prefs.edit().putBoolean(KEY_HIDE, value).apply()
    }

    fun setDarkTheme(value: Boolean) {
        _darkOverride.value = value
        prefs.edit().putBoolean(KEY_DARK, value).apply()
    }

    fun setFontSize(index: Int) {
        _fontSize.value = index
        prefs.edit().putInt(KEY_FONT, index).apply()
    }

    // ---------- translation ----------

    /**
     * The language the songs are translated into. By default it is the system language (if it is in the list),
     * otherwise English.
     */
    private val _targetLang = MutableStateFlow(
        Lang.fromCode(prefs.getString(KEY_TARGET, null)) ?: Lang.fromSystem()
    )
    val targetLang: StateFlow<Lang> = _targetLang.asStateFlow()

    fun setTargetLang(lang: Lang) {
        _targetLang.value = lang
        prefs.edit().putString(KEY_TARGET, lang.code).apply()
    }

    // ---------- neural networks: the list and the active one (null = ML Kit only) ----------

    private val _profiles = MutableStateFlow(loadProfiles())
    val profiles: StateFlow<List<LlmProfile>> = _profiles.asStateFlow()

    private val _activeId = MutableStateFlow(prefs.getString(KEY_ACTIVE, null))
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    /** Settings of the active neural network (empty if ML Kit is selected). */
    private val _llm = MutableStateFlow(activeConfig(_profiles.value, _activeId.value))
    val llm: StateFlow<LlmConfig> = _llm.asStateFlow()

    private fun activeConfig(list: List<LlmProfile>, active: String?) =
        list.firstOrNull { it.id == active }?.config ?: LlmConfig()

    private fun loadProfiles(): List<LlmProfile> {
        val raw = prefs.getString(KEY_PROFILES, null)
        if (raw == null) {
            // Only one neural network used to be supported: move it to the list.
            val old = LlmConfig(
                key = prefs.getString(KEY_LLM_KEY, null)?.let { SecretStore.decrypt(it) }.orEmpty(),
                url = prefs.getString(KEY_LLM_URL, null).orEmpty(),
                model = prefs.getString(KEY_LLM_MODEL, null).orEmpty(),
            )
            val list = if (old.isConfigured) listOf(LlmProfile(newId(), old.key, old.url, old.model)) else emptyList()
            persist(list, list.firstOrNull()?.id)
            prefs.edit().remove(KEY_LLM_KEY).remove(KEY_LLM_URL).remove(KEY_LLM_MODEL).apply()
            return list
        }
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                LlmProfile(
                    id = o.getString("id"),
                    key = SecretStore.decrypt(o.getString("key")).orEmpty(),
                    url = o.getString("url"),
                    model = o.getString("model"),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist(list: List<LlmProfile>, active: String?) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("key", SecretStore.encrypt(it.key))
                    .put("url", it.url)
                    .put("model", it.model)
            )
        }
        val editor = prefs.edit().putString(KEY_PROFILES, arr.toString())
        if (active == null) editor.remove(KEY_ACTIVE) else editor.putString(KEY_ACTIVE, active)
        editor.apply()
    }

    private fun newId() = UUID.randomUUID().toString()

    private fun updateProfiles(list: List<LlmProfile>, active: String?) {
        persist(list, active)
        _profiles.value = list
        _activeId.value = active
        _llm.value = activeConfig(list, active)
    }

    /** [id] == null adds a new network (and selects it right away), otherwise the existing one is changed. */
    fun saveProfile(id: String?, cfg: LlmConfig) {
        val list = _profiles.value
        if (id == null) {
            val p = LlmProfile(newId(), cfg.key, cfg.url, cfg.model)
            updateProfiles(list + p, p.id)
        } else {
            updateProfiles(
                list.map { if (it.id == id) it.copy(key = cfg.key, url = cfg.url, model = cfg.model) else it },
                _activeId.value,
            )
        }
    }

    /** If the active neural network is deleted, switch to ML Kit. */
    fun deleteProfile(id: String) {
        updateProfiles(
            _profiles.value.filter { it.id != id },
            _activeId.value.takeIf { it != id },
        )
    }

    /** [id] == null means translation with ML Kit only. */
    fun selectProfile(id: String?) {
        updateProfiles(_profiles.value, id)
    }

    // ---------- "connect a neural network" dialog (shown once) ----------

    /** The manual search in lrclib; a picked song is translated with the current language and neural network. */
    internal val manual = ManualSearch(
        scope = viewModelScope,
        findSongs = LrcLib::searchSongs,
        translate = { song, onPreview, onStage ->
            repo.loadSong(song, _targetLang.value, _llm.value.takeIf { it.isConfigured }, onPreview, onStage)
        },
    )

    private val _onboardingDone = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING, false))
    val onboardingDone: StateFlow<Boolean> = _onboardingDone.asStateFlow()

    fun finishOnboarding() {
        _onboardingDone.value = true
        prefs.edit().putBoolean(KEY_ONBOARDING, true).apply()
    }

    // ---------- history ----------

    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    fun loadHistory() {
        viewModelScope.launch { _history.value = repo.history() }
    }

    fun deleteFromHistory(key: String) {
        viewModelScope.launch {
            repo.delete(key)
            _history.value = repo.history()
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
            _history.value = emptyList()
        }
    }

    suspend fun readEntry(key: String): HistoryEntry? = repo.entry(key)

    // ---------- texts ----------

    private val retryTick = MutableStateFlow(0)

    /** Repeat the search (after a network error). */
    fun retry() {
        retryTick.value++
    }

    /**
     * A swipe down: repeat the neural network translation if it did not answer last time. If the song is already
     * translated by a neural network (or there is nothing to translate with / nothing to translate), nothing happens.
     */
    fun refresh() {
        val s = _state.value as? UiState.Done ?: return
        val r = s.result
        if (r is LyricsResult.NotFound) {
            // A swipe down searches for the song again (otherwise "not found" is remembered for a few hours).
            (listOfNotNull(NowPlaying.track.value) + NowPlaying.alternatives.value)
                .forEach { repo.forgetNotFound(it) }
        }
        if (r.worthRetrying(_llm.value.isConfigured)) retryTick.value++
    }

    private data class Request(val track: Track?, val target: Lang, val llm: LlmConfig)

    init {
        viewModelScope.launch {
            combine(
                // React only to a song change, not to pause/play.
                NowPlaying.track.distinctUntilChanged { a, b -> a?.artist == b?.artist && a?.title == b?.title },
                _targetLang,
                _llm,
                retryTick,
                _onboardingDone,
            ) { t, lang, cfg, _, ready ->
                // Nothing is searched, translated or downloaded until the "connect a neural network" dialog has been
                // closed: before that the user has not finished setting the app up (and could not yet pick a service).
                Request(t.takeIf { ready }, lang, cfg)
            }
                .collectLatest { r ->
                    val t = r.track
                    if (t == null) {
                        _shown.value = null
                        _state.value = UiState.Idle
                    } else {
                        val app = getApplication<Application>()
                        _shown.value = t
                        _state.value = UiState.Loading(app.getString(R.string.stage_searching))
                        val progress = LoadProgress { _state.value = it }
                        val loaded = repo.load(
                            t,
                            NowPlaying.alternatives.value,
                            r.target,
                            r.llm.takeIf { it.isConfigured },
                            onPreview = progress::onPreview,
                            onStage = progress::onStage,
                        )
                        _shown.value = loaded.track
                        _state.value = UiState.Done(loaded.result)
                    }
                }
        }
    }

    private companion object {
        const val KEY_HIDE = "hide_translation"
        const val KEY_DARK = "dark_theme"
        const val KEY_FONT = "font_size"
        const val KEY_TARGET = "target_lang"
        const val KEY_LLM_KEY = "llm_key_enc"
        const val KEY_LLM_URL = "llm_url"
        const val KEY_LLM_MODEL = "llm_model"
        const val KEY_ONBOARDING = "onboarding_done"
        const val KEY_PROFILES = "llm_profiles"
        const val KEY_ACTIVE = "llm_active"
    }
}
