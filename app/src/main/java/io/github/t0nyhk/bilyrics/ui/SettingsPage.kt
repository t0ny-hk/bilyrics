package io.github.t0nyhk.bilyrics.ui

import android.app.StatusBarManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.TileService
import io.github.t0nyhk.bilyrics.TileIcon
import io.github.t0nyhk.bilyrics.TileState
import io.github.t0nyhk.bilyrics.translate.Lang
import io.github.t0nyhk.bilyrics.ui.components.PageHeader

@Composable
internal fun SettingsPage(vm: LyricsViewModel, dark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var tileAdded by remember { mutableStateOf(TileState.isAdded(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                tileAdded = TileState.isAdded(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val hide by vm.hideTranslation.collectAsStateWithLifecycle()
    val fontIndex by vm.fontSize.collectAsStateWithLifecycle()
    val target by vm.targetLang.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val activeId by vm.activeId.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    var showTileHelp by remember { mutableStateOf(false) }
    var showTilePrompt by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        PageHeader(stringResource(R.string.settings_title), onBack)
        Spacer(Modifier.height(16.dp))

        // The language the songs are translated into.
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.setting_target_language),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            LanguagePicker(target, vm::setTargetLang)
        }

        SettingRow(stringResource(R.string.setting_hide_translation), hide, vm::setHideTranslation)
        SettingRow(stringResource(R.string.setting_dark_theme), dark, vm::setDarkTheme)

        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.setting_font_size), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        // A vertical list: the labels always fit at any language and system font size.
        FONT_LABEL_IDS.forEachIndexed { i, labelId ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { vm.setFontSize(i) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = i == fontIndex, onClick = { vm.setFontSize(i) })
                Text(stringResource(labelId), style = MaterialTheme.typography.bodyLarge)
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.tile_section_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.tile_section_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            enabled = !tileAdded,
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    showTilePrompt = true
                } else {
                    showTileHelp = true
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (tileAdded) R.string.tile_added_status else R.string.tile_add_button))
        }

        Spacer(Modifier.height(24.dp))
        LlmSection(profiles, activeId, vm)
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = { confirmClear = true }, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.clear_history))
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showTilePrompt) {
        AlertDialog(
            onDismissRequest = { showTilePrompt = false },
            title = { Text(stringResource(R.string.tile_prompt_title)) },
            text = { Text(stringResource(R.string.tile_prompt_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showTilePrompt = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                            ComponentName(context, TileService::class.java),
                            context.getString(R.string.tile_label),
                            TileIcon.create(context),
                            context.mainExecutor,
                        ) { result ->
                            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                                result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                            ) {
                                TileState.setAdded(context, true)
                            }
                            tileAdded = TileState.isAdded(context)
                        }
                    }
                }) {
                    Text(stringResource(R.string.tile_prompt_add))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTilePrompt = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showTileHelp) {
        AlertDialog(
            onDismissRequest = { showTileHelp = false },
            title = { Text(stringResource(R.string.tile_manual_title)) },
            text = { Text(stringResource(R.string.tile_manual_body)) },
            confirmButton = {
                TextButton(onClick = { showTileHelp = false }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_title)) },
            text = { Text(stringResource(R.string.clear_body)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearHistory()
                    confirmClear = false
                }) { Text(stringResource(R.string.clear_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/** A drop-down list of translation languages. The names are shown in the languages themselves. */
@Composable
private fun LanguagePicker(current: Lang, onSelect: (Lang) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) { Text(current.nativeName) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Lang.entries.forEach { lang ->
                DropdownMenuItem(
                    text = { Text(lang.nativeName) },
                    onClick = {
                        onSelect(lang)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
