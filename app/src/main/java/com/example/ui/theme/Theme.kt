package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Terang"),
    DARK("Gelap")
}

private val ESmapaLightColorScheme = lightColorScheme(
    primary = SmapaBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE9FC),
    onPrimaryContainer = Color(0xFF0A2E5C),
    secondary = SmapaSky,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8F1FD),
    onSecondaryContainer = Color(0xFF003B5C),
    tertiary = SmapaGreen,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE7F5CC),
    onTertiaryContainer = Color(0xFF284600),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceContainer,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFDDE6F4),
    outline = LightOutline,
    outlineVariant = Color(0xFFE6EDF6),
    error = AlpaColor,
    onError = Color.White,
    errorContainer = AlpaContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val ESmapaDarkColorScheme = darkColorScheme(
    primary = Color(0xFF7FB3F5),
    onPrimary = Color(0xFF08274D),
    primaryContainer = Color(0xFF153E75),
    onPrimaryContainer = Color(0xFFDCE9FC),
    secondary = SmapaSkyLight,
    onSecondary = Color(0xFF00344F),
    secondaryContainer = Color(0xFF0A4A6B),
    onSecondaryContainer = Color(0xFFCDEEFF),
    tertiary = SmapaGreenBright,
    onTertiary = Color(0xFF1E3600),
    tertiaryContainer = Color(0xFF335406),
    onTertiaryContainer = Color(0xFFE1F7B5),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF080E1A),
    surfaceContainerLow = Color(0xFF10192A),
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceContainer,
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = Color(0xFF202E47),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = AlpaContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ESmapaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) ESmapaDarkColorScheme else ESmapaLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
