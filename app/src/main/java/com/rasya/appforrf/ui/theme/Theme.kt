package com.rasya.appforrf.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF006B66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7F2EC),
    onPrimaryContainer = Color(0xFF00201E),
    secondary = Color(0xFFB54B3F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDAD5),
    onSecondaryContainer = Color(0xFF3F0302),
    tertiary = Color(0xFF3266A3),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD3E4FF),
    onTertiaryContainer = Color(0xFF001C38),
    background = Color(0xFFF7F9F7),
    onBackground = Color(0xFF191C1B),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE1E7E4),
    onSurface = Color(0xFF191C1B),
    onSurfaceVariant = Color(0xFF414947),
    outline = Color(0xFF6F7976),
    outlineVariant = Color(0xFFC1C9C5),
    error = Color(0xFFB3261E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF82D5CE),
    onPrimary = Color(0xFF003735),
    primaryContainer = Color(0xFF00504C),
    onPrimaryContainer = Color(0xFFAAF0EA),
    secondary = Color(0xFFFFB3A9),
    onSecondary = Color(0xFF680E0A),
    secondaryContainer = Color(0xFF8D2922),
    onSecondaryContainer = Color(0xFFFFDAD5),
    tertiary = Color(0xFFA4C9FF),
    onTertiary = Color(0xFF00315D),
    tertiaryContainer = Color(0xFF174A79),
    onTertiaryContainer = Color(0xFFD3E4FF),
    background = Color(0xFF101311),
    onBackground = Color(0xFFE0E3E0),
    surface = Color(0xFF171A18),
    surfaceVariant = Color(0xFF404846),
    onSurface = Color(0xFFE0E3E0),
    onSurfaceVariant = Color(0xFFBFC9C5),
    outline = Color(0xFF8B9490),
    outlineVariant = Color(0xFF404846),
    error = Color(0xFFFFB4AB)
)

@Composable
fun AppForRFTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
