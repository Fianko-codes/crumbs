package com.crumbs.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = Crust,
    onPrimary = Paper,
    primaryContainer = Butter,
    onPrimaryContainer = CrustDeep,
    secondary = InkSoft,
    onSecondary = Paper,
    secondaryContainer = Butter,
    onSecondaryContainer = CrustDeep,
    tertiary = Leaf,
    onTertiary = Paper,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = PaperDim,
    onSurfaceVariant = InkSoft,
    outline = InkSoft,
    outlineVariant = PaperLine,
)

private val DarkColorScheme = darkColorScheme(
    primary = Toast,
    onPrimary = Night,
    primaryContainer = NightLine,
    onPrimaryContainer = Butter,
    secondary = CreamSoft,
    onSecondary = Night,
    secondaryContainer = NightLine,
    onSecondaryContainer = Butter,
    tertiary = LeafBright,
    onTertiary = Night,
    background = Night,
    onBackground = Cream,
    surface = Night,
    onSurface = Cream,
    surfaceVariant = NightRaised,
    onSurfaceVariant = CreamSoft,
    outline = CreamSoft,
    outlineVariant = NightLine,
)

@Composable
fun CrumbsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content,
    )
}
