package io.github.t0nyhk.bilyrics.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/*
 * The app palette: a teal accent plus white, gray and black shades. All colors are set explicitly, otherwise Material
 * substitutes its own purple-pink defaults (menus, dialogs, switches).
 */

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF7DD3C0),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF005048),
    onPrimaryContainer = Color(0xFFB7F0E4),
    secondary = Color(0xFFB8BCC2),
    onSecondary = Color(0xFF1A1D22),
    secondaryContainer = Color(0xFF3A3F45),
    onSecondaryContainer = Color(0xFFE3E6E8),
    tertiary = Color(0xFF7DD3C0),
    onTertiary = Color(0xFF003731),
    tertiaryContainer = Color(0xFF3A3F45),
    onTertiaryContainer = Color(0xFFE3E6E8),
    background = Color(0xFF0F1115),
    onBackground = Color.White,
    surface = Color(0xFF0F1115),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2C3036),
    onSurfaceVariant = Color(0xFFC4C7CC),
    surfaceTint = Color(0xFF9AA0A6),
    inverseSurface = Color(0xFFE3E6E8),
    inverseOnSurface = Color(0xFF1A1D22),
    inversePrimary = Color(0xFF00796B),
    outline = Color(0xFF8A9096),
    outlineVariant = Color(0xFF3A3F45),
    scrim = Color.Black,
    surfaceBright = Color(0xFF2C3036),
    surfaceDim = Color(0xFF0F1115),
    surfaceContainerLowest = Color(0xFF0A0C0F),
    surfaceContainerLow = Color(0xFF14171B),
    surfaceContainer = Color(0xFF1A1D22),
    surfaceContainerHigh = Color(0xFF22262B),
    surfaceContainerHighest = Color(0xFF2C3036),
)

// Light theme: white background, black text, neutral light gray dialogs and menus.
private val LightScheme = lightColorScheme(
    primary = Color(0xFF00796B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EDE8),
    onPrimaryContainer = Color(0xFF00322D),
    secondary = Color(0xFF5F6368),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E6E8),
    onSecondaryContainer = Color.Black,
    tertiary = Color(0xFF00796B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE3E6E8),
    onTertiaryContainer = Color.Black,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE9ECEF),
    onSurfaceVariant = Color.Black,
    surfaceTint = Color(0xFF757A80),
    inverseSurface = Color(0xFF2E3133),
    inverseOnSurface = Color.White,
    inversePrimary = Color(0xFF7DD3C0),
    outline = Color(0xFF8A9096),
    outlineVariant = Color(0xFFD0D4D8),
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDCDFE1),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F7F8),
    surfaceContainer = Color(0xFFF1F3F4),
    surfaceContainerHigh = Color(0xFFEBEDEF),
    surfaceContainerHighest = Color(0xFFE3E6E8),
)

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
}
