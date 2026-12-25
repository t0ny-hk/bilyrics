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
    private var tileSetupComplete by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tileSetupComplete = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            TileState.isPromptHandled(this)

        setContent {
            val systemDark = isSystemInDarkTheme()

            LaunchedEffect(listenerGranted, tileSetupComplete) {
                if (listenerGranted && !tileSetupComplete) {
                    showTilePrompt = true
                }
            }

            AppTheme(systemDark) {
                // Do not even create the lyrics ViewModel until the Quick Settings
                // choice is complete. Its collectors start looking up and translating
                // the current track as soon as the ViewModel is created.
                if (listenerGranted && tileSetupComplete) {
                    val vm: LyricsViewModel = viewModel()
                    val override by vm.darkOverride.collectAsStateWithLifecycle()
                    val onboardingDone by vm.onboardingDone.collectAsStateWithLifecycle()
                    val dark = override ?: systemDark

                    AppTheme(dark) {
                        MainContent(vm, dark)
                        if (!onboardingDone) OnboardingDialog(vm)
                    }
                } else if (!listenerGranted) {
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

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            TileState.isPromptHandled(this)
        ) {
            tileSetupComplete = true
        }

        if (listenerGranted && tileSetupComplete) ensureListenerBound()
    }

    /** The user's decision is remembered; declining never triggers another automatic prompt. */
    private fun dismissTilePrompt() {
        TileState.markPromptHandled(this)
        showTilePrompt = false
        tileSetupComplete = true
        if (listenerGranted) ensureListenerBound()
    }

    /**
     * Show BiLyrics' themed explanation first. The main lyrics UI remains gated
     * until Android returns the result of its own tile confirmation dialog.
     */
    private fun confirmTilePrompt() {
        showTilePrompt = false
        val statusBarManager = getSystemService(StatusBarManager::class.java)
        if (statusBarManager == null) {
            dismissTilePrompt()
            return
        }

        statusBarManager.requestAddTileService(
            ComponentName(this, TileService::class.java),
            getString(R.string.tile_label),
            TileIcon.create(this),
            mainExecutor,
        ) { result ->
            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
            ) {
                TileState.setAdded(this, true)
            }
            TileState.markPromptHandled(this)
            tileSetupComplete = true
            if (listenerGranted) ensureListenerBound()
        }
    }

    private fun ensureListenerBound() {
        lifecycleScope.launch {
            delay(BIND_WAIT_MS)
            if (!MediaListenerService.connected.value) {
                MediaListenerService.rebind(applicationContext)
            }
        }
    }
}

private const val BIND_WAIT_MS = 2_000L
