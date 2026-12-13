package io.github.jqssun.airplay.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.jqssun.airplay.ui.TvColors

private val colors = darkColorScheme(
    primary = TvColors.accent, onPrimary = Color(0xFF0E2027),
    primaryContainer = Color(0xFF305059), onPrimaryContainer = TvColors.ink,
    secondaryContainer = TvColors.raised, onSecondaryContainer = TvColors.ink,
    background = TvColors.bg, onBackground = TvColors.ink,
    surface = TvColors.bg, onSurface = TvColors.ink,
    surfaceVariant = TvColors.row, onSurfaceVariant = TvColors.sub,
    surfaceContainerLow = TvColors.row, surfaceContainer = TvColors.row,
    surfaceContainerHigh = TvColors.raised, surfaceContainerHighest = TvColors.raised,
    outline = Color(0xFF5F6A70), outlineVariant = Color(0xFF333B40),
)

@Composable
fun AirPlayTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors, content = content)
