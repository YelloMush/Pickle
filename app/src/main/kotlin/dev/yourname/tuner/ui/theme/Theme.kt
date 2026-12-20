package dev.yourname.tuner.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.yourname.tuner.data.ThemeMode

/** Tuner-specific semantic colours, separate from Material's roles. */
@Immutable
data class TunerColors(
    val inTune: Color,
    val close: Color,
    val off: Color,
)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF5B3FD9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DEFF),
    onPrimaryContainer = Color(0xFF1B0B5C),
    secondary = Color(0xFFC2185B),
    onSecondary = Color.White,
    background = Color(0xFFF7F5FF),
    onBackground = Color(0xFF1A1730),
    surface = Color(0xFFF7F5FF),
    onSurface = Color(0xFF1A1730),
    surfaceVariant = Color(0xFFE5E0F5),
    onSurfaceVariant = Color(0xFF4A4560),
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFBCAEFF),
    onPrimary = Color(0xFF2A1580),
    primaryContainer = Color(0xFF412AA8),
    onPrimaryContainer = Color(0xFFE6DEFF),
    secondary = Color(0xFFFF8FB8),
    onSecondary = Color(0xFF5C0030),
    background = Color(0xFF120E22),
    onBackground = Color(0xFFE8E3FA),
    surface = Color(0xFF120E22),
    onSurface = Color(0xFFE8E3FA),
    surfaceVariant = Color(0xFF2C2645),
    onSurfaceVariant = Color(0xFFC9C2E0),
)

// Light variants are darker so they keep >= 3:1 contrast on the light background.
private val LightTunerColors = TunerColors(inTune = Color(0xFF15803D), close = Color(0xFFB45309), off = Color(0xFFC81E3A))
private val DarkTunerColors = TunerColors(inTune = Color(0xFF3DDC97), close = Color(0xFFFFC145), off = Color(0xFFFF6B7A))

val LocalTunerColors = staticCompositionLocalOf { LightTunerColors }

@Composable
fun TunerTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    CompositionLocalProvider(LocalTunerColors provides if (dark) DarkTunerColors else LightTunerColors) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
    }
}
