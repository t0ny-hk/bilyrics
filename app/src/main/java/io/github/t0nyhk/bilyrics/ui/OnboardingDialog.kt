package io.github.t0nyhk.bilyrics.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.model.LlmConfig

/** The dialog shown after access is granted: the neural network data can be entered right away or postponed. */
@Composable
internal fun OnboardingDialog(vm: LyricsViewModel) {
    var key by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    val draft = LlmConfig(key.trim(), url.trim(), model.trim())

    AlertDialog(
        onDismissRequest = { vm.finishOnboarding() },
        title = { Text(stringResource(R.string.onboarding_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.onboarding_body), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                LlmFields(key, url, model, { key = it }, { url = it }, { model = it })
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    vm.saveProfile(null, draft)
                    vm.finishOnboarding()
                },
                enabled = draft.isConfigured,
            ) { Text(stringResource(R.string.llm_save)) }
        },
        dismissButton = {
            TextButton(onClick = { vm.finishOnboarding() }) { Text(stringResource(R.string.onboarding_later)) }
        },
    )
}
