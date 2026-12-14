package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

private val DarkColorScheme = darkColorScheme(
    primary = GreenGlowPrimary,
    onPrimary = GreenOnDarkPrimary,
    primaryContainer = GreenContainerDark,
    onPrimaryContainer = GreenOnContainerDark,
    secondary = GreenInkLightMuted,
    onSecondary = GreenOnDarkPrimary,
    secondaryContainer = AccentGreenDarkContainer,
    onSecondaryContainer = GreenInkLight,
    tertiary = AccentAmberDark,
    onTertiary = GreenOnDarkPrimary,
    tertiaryContainer = AccentAmberDarkContainer,
    onTertiaryContainer = GreenOnContainerDark,
    background = GrayDarkCanvas,
    onBackground = GreenInkLight,
    surface = GrayDarkSurface,
    onSurface = GreenInkLight,
    surfaceVariant = GrayDarkVariant,
    onSurfaceVariant = GreenInkLightMuted,
    outline = GrayDarkOutline,
    error = ErrorRedDark,
    onError = Color(0xFF470000)
)

private val LightColorScheme = lightColorScheme(
    primary = GreenInkPrimary,
    onPrimary = Color.White,
    primaryContainer = GreenContainerLight,
    onPrimaryContainer = GreenOnContainerLight,
    secondary = AccentGreenSecondary,
    onSecondary = Color.White,
    secondaryContainer = AccentGreenContainer,
    onSecondaryContainer = GreenInkStrong,
    tertiary = AccentAmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AccentAmberContainer,
    onTertiaryContainer = GreenInkStrong,
    background = GrayLightCanvas,
    onBackground = GreenInkStrong,
    surface = GrayLightSurface,
    onSurface = GreenInkStrong,
    surfaceVariant = GrayLightVariant,
    onSurfaceVariant = GreenInkMuted,
    outline = GrayLightOutline,
    error = ErrorRed,
    onError = Color.White
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun KhamVoiceTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
