package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val FdtLightColorScheme = lightColorScheme(
    primary = Navy800,
    onPrimary = PureWhite,
    primaryContainer = Navy100,
    onPrimaryContainer = Navy900,
    secondary = PrimaryBlue,
    onSecondary = PureWhite,
    secondaryContainer = Navy50,
    onSecondaryContainer = Navy800,
    tertiary = PassGreen,
    onTertiary = PureWhite,
    tertiaryContainer = PassGreenContainer,
    onTertiaryContainer = PassGreen,
    error = FailRed,
    onError = PureWhite,
    errorContainer = FailRedContainer,
    onErrorContainer = FailRed,
    background = Slate50,
    onBackground = Slate900,
    surface = PureWhite,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate700,
    outline = Slate300,
    outlineVariant = Slate200
)

private val FdtDarkColorScheme = darkColorScheme(
    primary = Navy200,
    onPrimary = Navy900,
    primaryContainer = Navy700,
    onPrimaryContainer = PureWhite,
    secondary = Color(0xFF93C5FD),
    onSecondary = Navy900,
    secondaryContainer = Navy800,
    onSecondaryContainer = Navy100,
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color(0xFFBBF7D0),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF08111E),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF101D30),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF182A44),
    onSurfaceVariant = Slate300,
    outline = Color(0xFF334E73),
    outlineVariant = Color(0xFF213756)
)

enum class AppThemeMode(val label: String, val description: String) {
    SYSTEM("System", "Follow device setting"),
    LIGHT("Light", "Clean office view"),
    DARK("Dark", "Low-light & night work"),
    SUNLIGHT("Sunlight", "High-contrast outdoor mode")
}

private val FdtSunlightColorScheme = lightColorScheme(
    primary = Color(0xFF002B7F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF0043A4),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5EEFF),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF0A5C26),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD4F5DE),
    onTertiaryContainer = Color(0xFF00290E),
    error = Color(0xFFB00020),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDADE),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFEEF2F6),
    onSurfaceVariant = Color(0xFF0F172A),
    outline = Color(0xFF111827),
    outlineVariant = Color(0xFF475569)
)

@Composable
fun FdtProTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.SYSTEM -> if (darkTheme) FdtDarkColorScheme else FdtLightColorScheme
        AppThemeMode.LIGHT -> FdtLightColorScheme
        AppThemeMode.DARK -> FdtDarkColorScheme
        AppThemeMode.SUNLIGHT -> FdtSunlightColorScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FdtTypography,
        content = content
    )
}

