package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = RecoveryGreen,
    onPrimary = Color(0xFF003919),
    primaryContainer = RecoveryContainer,
    onPrimaryContainer = RecoveryGreenLight,
    secondary = StrainOrange,
    onSecondary = Color(0xFF452200),
    secondaryContainer = StrainContainer,
    onSecondaryContainer = StrainAmber,
    tertiary = SleepCyan,
    onTertiary = Color(0xFF00363D),
    tertiaryContainer = SleepContainer,
    onTertiaryContainer = Color(0xFFB2EBF2),
    background = DarkBackground,
    onBackground = TextPrimary,
    surface = DarkSurface,
    onSurface = TextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = DarkBorder,
    outlineVariant = Color(0xFF2C394A)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF008744),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F8E8),
    onPrimaryContainer = Color(0xFF003919),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFECC8),
    onSecondaryContainer = Color(0xFF5A2A00),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF034160),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

@Composable
fun VerveTheme(
    darkTheme: Boolean = true, // Default to sleek athletic dark mode like Bevel/Whoop
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    VerveTheme(darkTheme = darkTheme, content = content)
}
