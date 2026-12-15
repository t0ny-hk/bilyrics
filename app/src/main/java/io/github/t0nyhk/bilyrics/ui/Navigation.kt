package io.github.t0nyhk.bilyrics.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * The app screens. DETAIL is a song opened from the history, SEARCH is the manual search in lrclib and SEARCH_RESULT
 * is a song picked there.
 */
internal enum class Screen {
    MAIN, HISTORY, DETAIL, SEARCH, SEARCH_RESULT, SETTINGS, ABOUT, PRIVACY, LICENSES, DISCLAIMER
}

/** The main screen with the lyrics; the other pages are opened from the ⋮ menu at the top. */
@Composable
internal fun MainContent(vm: LyricsViewModel, dark: Boolean) {
    var screen by rememberSaveable { mutableStateOf(Screen.MAIN) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    // The history filter is kept here so it is not reset after opening a song and coming back.
    var filterSource by rememberSaveable { mutableStateOf<String?>(null) }
    var filterTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = screen != Screen.MAIN) {
        if (screen == Screen.HISTORY && searching) {
            searching = false
            query = ""
            return@BackHandler
        }
        if (screen == Screen.SEARCH_RESULT) vm.manual.close()
        screen = when (screen) {
            Screen.DETAIL -> Screen.HISTORY
            Screen.SEARCH_RESULT -> Screen.SEARCH
            Screen.PRIVACY, Screen.LICENSES, Screen.DISCLAIMER -> Screen.ABOUT
            else -> Screen.MAIN
        }
    }

    Scaffold { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when (screen) {
                Screen.MAIN -> LyricsPage(vm, onNavigate = { screen = it })
                Screen.HISTORY -> HistoryPage(
                    vm,
                    filterSource,
                    filterTarget,
                    onFilterChange = { source, target ->
                        filterSource = source
                        filterTarget = target
                    },
                    query = query,
                    onQueryChange = { query = it },
                    searching = searching,
                    onSearchingChange = { searching = it },
                    onOpen = {
                        detailKey = it
                        screen = Screen.DETAIL
                    },
                    onBack = { screen = Screen.MAIN },
                )
                Screen.DETAIL -> DetailPage(vm, detailKey, onBack = { screen = Screen.HISTORY })
                Screen.SEARCH -> SearchPage(
                    vm,
                    onBack = { screen = Screen.MAIN },
                    onOpen = { screen = Screen.SEARCH_RESULT },
                )
                Screen.SEARCH_RESULT -> SearchResultPage(
                    vm,
                    onBack = {
                        vm.manual.close()
                        screen = Screen.SEARCH
                    },
                )
                Screen.SETTINGS -> SettingsPage(vm, dark, onBack = { screen = Screen.MAIN })
                Screen.ABOUT -> AboutPage(onBack = { screen = Screen.MAIN }, onOpen = { screen = it })
                Screen.PRIVACY -> PrivacyPage(onBack = { screen = Screen.ABOUT })
                Screen.LICENSES -> LicensesPage(onBack = { screen = Screen.ABOUT })
                Screen.DISCLAIMER -> DisclaimerPage(onBack = { screen = Screen.ABOUT })
            }
        }
    }
}
