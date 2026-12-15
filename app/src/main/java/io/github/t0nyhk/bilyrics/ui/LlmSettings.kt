package io.github.t0nyhk.bilyrics.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.model.LlmConfig
import io.github.t0nyhk.bilyrics.model.LlmProfile
import io.github.t0nyhk.bilyrics.ui.components.CloseIcon
import io.github.t0nyhk.bilyrics.ui.components.EditIcon

/** Three fields: key, API address (base URL) and model name. Shared by the dialog and the settings. */
@Composable
internal fun LlmFields(
    key: String,
    url: String,
    model: String,
    onKey: (String) -> Unit,
    onUrl: (String) -> Unit,
    onModel: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = key,
            onValueChange = onKey,
            label = { Text(stringResource(R.string.llm_key)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = url,
            onValueChange = onUrl,
            label = { Text(stringResource(R.string.llm_url)) },
            placeholder = { Text("https://api.example.com/v1") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = model,
            onValueChange = onModel,
            label = { Text(stringResource(R.string.llm_model)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The "Neural network" section: the list of saved networks (select, edit, delete) and the "+" button. The first item is
 * "no neural network": then translation goes through ML Kit only.
 */
@Composable
internal fun LlmSection(profiles: List<LlmProfile>, activeId: String?, vm: LyricsViewModel) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }

    // The section is a card: a mint background and a teal border, in the colors of the theme.
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.llm_section_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.llm_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            LlmChoiceRow(
                selected = activeId == null,
                title = stringResource(R.string.llm_none_option),
                onSelect = { vm.selectProfile(null) },
            )
            profiles.forEach { p ->
                LlmChoiceRow(
                    selected = p.id == activeId,
                    title = p.title,
                    onSelect = { vm.selectProfile(p.id) },
                    onEdit = { editingId = p.id },
                    onDelete = { deletingId = p.id },
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { adding = true }, Modifier.fillMaxWidth()) {
                Text("+  " + stringResource(R.string.llm_add))
            }
        }
    }

    if (adding) {
        LlmEditorDialog(
            initial = null,
            onSave = {
                vm.saveProfile(null, it)
                adding = false
            },
            onDismiss = { adding = false },
        )
    }

    profiles.firstOrNull { it.id == editingId }?.let { p ->
        LlmEditorDialog(
            initial = p,
            onSave = {
                vm.saveProfile(p.id, it)
                editingId = null
            },
            onDismiss = { editingId = null },
        )
    }

    profiles.firstOrNull { it.id == deletingId }?.let { p ->
        AlertDialog(
            onDismissRequest = { deletingId = null },
            title = { Text(stringResource(R.string.llm_delete_title)) },
            text = { Text(p.title) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteProfile(p.id)
                    deletingId = null
                }) { Text(stringResource(R.string.delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingId = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/** One list row: a switch, a label and (for neural networks) the "edit" and "delete" icons. */
@Composable
private fun LlmChoiceRow(
    selected: Boolean,
    title: String,
    onSelect: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val editText = stringResource(R.string.llm_edit)
    val deleteText = stringResource(R.string.delete_confirm)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(
            title,
            Modifier.weight(1f).padding(end = 4.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (onEdit != null) {
            IconButton(onClick = onEdit, modifier = Modifier.semantics { contentDescription = editText }) {
                EditIcon()
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = deleteText }) {
                CloseIcon()
            }
        }
    }
}

/** The dialog for adding / editing a neural network: three fields, "Save" and "Cancel". */
@Composable
private fun LlmEditorDialog(initial: LlmProfile?, onSave: (LlmConfig) -> Unit, onDismiss: () -> Unit) {
    var key by rememberSaveable { mutableStateOf(initial?.key.orEmpty()) }
    var url by rememberSaveable { mutableStateOf(initial?.url.orEmpty()) }
    var model by rememberSaveable { mutableStateOf(initial?.model.orEmpty()) }
    val draft = LlmConfig(key.trim(), url.trim(), model.trim())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.llm_dialog_add_title else R.string.llm_dialog_edit_title
                )
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LlmFields(key, url, model, { key = it }, { url = it }, { model = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }, enabled = draft.isConfigured) {
                Text(stringResource(R.string.llm_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
