package io.github.t0nyhk.bilyrics.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.t0nyhk.bilyrics.R
import io.github.t0nyhk.bilyrics.ui.components.PageHeader

private const val APACHE_URL = "https://www.apache.org/licenses/LICENSE-2.0"
private const val MLKIT_TERMS_URL = "https://developers.google.com/ml-kit/terms"

/** Third-party components: name and license (the same in all languages). */
private val LICENSES = listOf(
    "Jetpack Compose, Material 3, AndroidX" to "Apache License 2.0 · Google",
    "Kotlin, kotlinx.coroutines" to "Apache License 2.0 · JetBrains",
    "Google ML Kit (Translate, Language ID)" to "ML Kit Terms of Service · Google",
    "LRCLIB (lrclib.net)" to "Open lyrics database, public API",
)

/** A page with a title and scrollable text. */
@Composable
private fun TextPage(titleRes: Int, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        PageHeader(stringResource(titleRes), onBack)
        Spacer(Modifier.height(16.dp))
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun PrivacyPage(onBack: () -> Unit) {
    TextPage(R.string.title_privacy, onBack) {
        Text(
            stringResource(R.string.privacy_edition),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        listOf(
            R.string.privacy_s1, R.string.privacy_s2, R.string.privacy_s3, R.string.privacy_s4,
            R.string.privacy_s5, R.string.privacy_s6, R.string.privacy_s7,
        ).forEach { Section(stringResource(it)) }
        Section(stringResource(R.string.privacy_s8, FEEDBACK_EMAIL))
    }
}

@Composable
internal fun DisclaimerPage(onBack: () -> Unit) {
    TextPage(R.string.about_disclaimer, onBack) {
        listOf(
            R.string.disclaimer_s1, R.string.disclaimer_s2, R.string.disclaimer_s3,
            R.string.disclaimer_s4, R.string.disclaimer_s5,
        ).forEach { Section(stringResource(it)) }
        Section(stringResource(R.string.disclaimer_s6, FEEDBACK_EMAIL))
    }
}

/** A document section: the first line is a bold heading, the other lines are paragraphs. */
@Composable
private fun Section(text: String) {
    val lines = text.split("\n")
    Text(lines.first(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    lines.drop(1).forEach {
        Text(it, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(6.dp))
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
internal fun LicensesPage(onBack: () -> Unit) {
    TextPage(R.string.title_licenses, onBack) {
        Text(stringResource(R.string.licenses_intro), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))
        LICENSES.forEach { (name, license) ->
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                license,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
        }
        LinkLine(stringResource(R.string.licenses_apache, APACHE_URL), APACHE_URL)
        Spacer(Modifier.height(8.dp))
        LinkLine(stringResource(R.string.licenses_mlkit, MLKIT_TERMS_URL), MLKIT_TERMS_URL)
    }
}

/** A line where the address [url] inside [text] is a clickable link. */
@Composable
private fun LinkLine(text: String, url: String) {
    val style = TextLinkStyles(
        SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    )
    val annotated = buildAnnotatedString {
        append(text)
        val start = text.indexOf(url)
        if (start >= 0) addLink(LinkAnnotation.Url(url, style), start, start + url.length)
    }
    Text(
        annotated,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
