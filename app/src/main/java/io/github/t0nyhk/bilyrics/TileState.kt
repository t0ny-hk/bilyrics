package io.github.t0nyhk.bilyrics

import android.content.Context

/**
 * Persists the user's one-time Quick Settings onboarding choice and the
 * current tile installation state reported by TileService callbacks.
 */
internal object TileState {

    private const val PREFS = "quick_settings_tile"
    private const val KEY_PROMPT_HANDLED = "tile_add_prompted"
    private const val KEY_TILE_ADDED = "tile_added"

    fun isPromptHandled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PROMPT_HANDLED, false)

    fun markPromptHandled(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PROMPT_HANDLED, true)
            .apply()
    }

    fun isAdded(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_TILE_ADDED, false)

    fun setAdded(context: Context, added: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_TILE_ADDED, added)
            .apply()
    }
}
