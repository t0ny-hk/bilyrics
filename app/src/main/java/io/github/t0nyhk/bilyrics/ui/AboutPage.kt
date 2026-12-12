package io.github.t0nyhk.bilyrics.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.ui.components.PageHeader

/** Address of the GitHub repository. */
private const val GITHUB_URL = "https://github.com/t0ny-hk/bilyrics"

private const val YEARS = "2026–2027"
private const val AUTHOR = "Egorov A."

/**
 * About: a card with the icon, name, version, years and author, with outlined buttons below. The version is taken from
 * the build settings (versionName), so the text never has to be changed by hand.
 */
@Composable
internal fun AboutPage(onBack: () -> Unit, onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember { appVersion(context) }

    // The page stays still if everything fits; on a small screen or with a large font, scrolling is enabled.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minH = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = minH).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                PageHeader(stringResource(R.string.menu_about), onBack)

                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // The app icon (a full square without corners, we round it ourselves).
                    Image(
                        painterResource(R.drawable.ic_launcher_full),
                        contentDescription = null,
                        modifier = Modifier.size(120.dp).clip(RoundedCornerShape(28.dp)),
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.about_version, version),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        YEARS,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        AUTHOR,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                Column {
                    AboutButton(R.string.feedback_button) { sendFeedback(context) }
                    AboutButton(R.string.about_github) { uriHandler.openUri(GITHUB_URL) }
                    AboutButton(R.string.about_privacy) { onOpen(Screen.PRIVACY) }
                    AboutButton(R.string.about_licenses) { onOpen(Screen.LICENSES) }
                    AboutButton(R.string.about_disclaimer) { onOpen(Screen.DISCLAIMER) }
                }
            }
        }
    }
}

@Composable
private fun AboutButton(labelRes: Int, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, Modifier.fillMaxWidth()) {
        Text(stringResource(labelRes))
    }
    Spacer(Modifier.height(8.dp))
}

@Suppress("DEPRECATION")
private fun appVersion(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
        .getOrNull() ?: "1.0.0"
