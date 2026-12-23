package io.github.t0nyhk.bilyrics

import android.content.ComponentName
import android.content.Intent
import android.app.StatusBarManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: LyricsViewModel = viewModel()
            val override by vm.darkOverride.collectAsStateWithLifecycle()
            val onboardingDone by vm.onboardingDone.collectAsStateWithLifecycle()
            // The theme follows the system until the user switches it.
            val dark = override ?: isSystemInDarkTheme()

            // Offer the Quick Settings tile once, after the existing first-run dialog has been dismissed.
            LaunchedEffect(listenerGranted, onboardingDone) {
                if (listenerGranted && onboardingDone) requestTileAdditionIfNeeded()
            }

            AppTheme(dark) {
                if (listenerGranted) {
                    MainContent(vm, dark)
                    // Right after access is granted we offer to connect a neural network (once).
                    if (!onboardingDone) OnboardingDialog(vm)
                } else {
                    PermissionScreen(
                        onOpenSettings = {
                            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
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
     * Android 13+ owns the confirmation UI for adding a Quick Settings tile.
     * Remember the attempt so declining or dismissing it does not cause another
     * automatic prompt. The Settings screen always offers a manual retry.
     */
    private fun requestTileAdditionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

        val prefs = getSharedPreferences(TILE_PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_TILE_PROMPTED, false)) return

        // Save before opening the system dialog to prevent duplicate prompts on recreation.
        prefs.edit().putBoolean(KEY_TILE_PROMPTED, true).apply()

        getSystemService(StatusBarManager::class.java).requestAddTileService(

            ComponentName(this, TileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_launcher_monochrome),
            mainExecutor,
        ) {
            // The user's choice is handled by Android. A declined request can be retried in Settings.
        }
    }

    /**
     * After the app data was cleared (or the app was force-stopped) the access is still granted, but the system does
     * not bind the service again, and the app would say "play a song" forever. If the service has not connected soon
     * after the start, ask the system to bind it.
     */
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

/** How long the system gets to bind the service by itself after the app starts. */
private const val BIND_WAIT_MS = 2_000L
