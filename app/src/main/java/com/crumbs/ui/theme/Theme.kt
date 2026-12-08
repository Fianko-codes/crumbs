package com.crumbs.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// One look in light and dark: paper is paper, and the counter under it is always dark.
private val ReceiptColors = lightColorScheme(
    primary = Ink,
    onPrimary = Paper,
    secondary = InkFaded,
    onSecondary = Paper,
    tertiary = StampRed,
    background = Counter,
    onBackground = CounterText,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Paper,
    onSurfaceVariant = InkFaded,
    outline = Ink,
    outlineVariant = PaperRule,
    error = StampRed,
)

@Composable
fun CrumbsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ReceiptColors, typography = Typography, content = content)
}
