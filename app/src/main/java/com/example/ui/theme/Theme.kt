package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = TextDark,
    primaryContainer = GoldDark,
    onPrimaryContainer = TextWhite,
    secondary = GlitchPurple,
    onSecondary = TextWhite,
    secondaryContainer = GlitchPurpleLight,
    onSecondaryContainer = TextWhite,
    tertiary = EmeraldSuccess,
    onTertiary = TextDark,
    background = DarkBg,
    onBackground = TextWhite,
    surface = DarkSurface,
    onSurface = TextWhite,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextMuted,
    error = RubyError,
    onError = TextWhite
)

private val HighContrastColorScheme = darkColorScheme(
    primary = HighContrastGold,
    onPrimary = TextDark,
    primaryContainer = GoldPrimary,
    onPrimaryContainer = HighContrastText,
    secondary = HighContrastCyan,
    onSecondary = TextDark,
    secondaryContainer = NinjaPurple,
    onSecondaryContainer = HighContrastText,
    tertiary = HighContrastSuccess,
    onTertiary = TextDark,
    background = HighContrastBg,
    onBackground = HighContrastText,
    surface = HighContrastSurface,
    onSurface = HighContrastText,
    surfaceVariant = HighContrastSurfaceVariant,
    onSurfaceVariant = HighContrastTextMuted,
    error = HighContrastError,
    onError = TextDark
)

@Composable
fun WebtopiaTheme(
    largeFontMode: Boolean = false,
    highContrastMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (highContrastMode) HighContrastColorScheme else DarkColorScheme
    val typography = buildWebtopiaTypography(largeFontMode)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    WebtopiaTheme(content = content)
}
