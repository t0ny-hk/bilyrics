package io.github.t0nyhk.bilyrics

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.t0nyhk.bilyrics.service.MediaListenerService
import io.github.t0nyhk.bilyrics.ui.LyricsViewModel
import io.github.t0nyhk.bilyrics.ui.MainContent
import io.github.t0nyhk.bilyrics.ui.OnboardingDialog
import io.github.t0nyhk.bilyrics.ui.PermissionScreen
import io.github.t0nyhk.bilyrics.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var listenerGranted by mutableStateOf(false)
    private var showTilePrompt by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: LyricsViewModel = viewModel()
            val override by vm.darkOverride.collectAsStateWithLifecycle()
            val onboardingDone by vm.onboardingDone.collectAsStateWithLifecycle()
            val dark = override ?: isSystemInDarkTheme()

            LaunchedEffect(listenerGranted, onboardingDone) {
                if (listenerGranted && onboardingDone) showTilePromptIfNeeded()
            }

            AppTheme(dark) {
                if (listenerGranted) {
                    MainContent(vm, dark)
                    if (!onboardingDone) OnboardingDialog(vm)
                } else {
                    PermissionScreen(
                        onOpenSettings = {
                            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        },
                    )
                }

                if (showTilePrompt) {
                    AlertDialog(
                        onDismissRequest = { dismissTilePrompt() },
                        title = { Text(stringResource(R.string.tile_prompt_title)) },
                        text = { Text(stringResource(R.string.tile_prompt_body)) },
                        confirmButton = {
                            TextButton(onClick = { confirmTilePrompt() }) {
                                Text(stringResource(R.string.tile_prompt_add))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { dismissTilePrompt() }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        listenerGranted = NotificationManagerCompat
            .getEnabledListenerPackages(this)
            .contains(packageName)
        if (listenerGranted) ensureListenerBound()
    }

    /**
     * Show BiLyrics' themed explanation first. Android's own confirmation is
     * still required and is displayed only after the user chooses Add.
     */
    private fun showTilePromptIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val prefs = getSharedPreferences(TILE_PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_TILE_PROMPTED, false)) return
        showTilePrompt = true
    }

    private fun dismissTilePrompt() {
        getSharedPreferences(TILE_PREFS, MODE_PRIVATE)
            .edit().putBoolean(KEY_TILE_PROMPTED, true).apply()
        showTilePrompt = false
    }

    private fun confirmTilePrompt() {
        dismissTilePrompt()
        requestTileAddition()
    }

    private fun requestTileAddition() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, TileService::class.java),
            getString(R.string.tile_label),
            TileIcon.create(this),
            mainExecutor,
        ) {
            // Android handles the user's decision. Settings remains available for another attempt.
        }
    }

    private fun ensureListenerBound() {
        lifecycleScope.launch {
            delay(BIND_WAIT_MS)
            if (!MediaListenerService.connected.value) MediaListenerService.rebind(applicationContext)
        }
    }

    private companion object {
        const val TILE_PREFS = "quick_settings_tile"
        const val KEY_TILE_PROMPTED = "tile_add_prompted"
    }
}

private const val BIND_WAIT_MS = 2_000L
