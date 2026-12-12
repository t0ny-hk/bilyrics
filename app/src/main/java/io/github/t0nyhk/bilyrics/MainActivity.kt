package io.github.t0nyhk.bilyrics

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.t0nyhk.bilyrics.ui.LyricsViewModel
import io.github.t0nyhk.bilyrics.ui.MainContent
import io.github.t0nyhk.bilyrics.ui.OnboardingDialog
import io.github.t0nyhk.bilyrics.ui.PermissionScreen
import io.github.t0nyhk.bilyrics.ui.theme.AppTheme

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
    }
}
