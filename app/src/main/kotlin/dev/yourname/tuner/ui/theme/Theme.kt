package dev.yourname.tuner.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.yourname.tuner.data.ThemeMode
import kotlin.math.abs

/** App-specific colours that Material's roles don't cover. */
@Immutable
data class TunerColors(
    val inTune: Color,
    val close: Color,
    val off: Color,
    /** Fretboard dots, by scale degree. */
    val root: Color,
    val third: Color,
    val fifth: Color,
    val seventh: Color,
    val other: Color,
    val backgroundGradient: List<Color>,
    val glass: Color,
    val heroGradient: List<Color>,
    val isDark: Boolean,
)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF5B3FD9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4DBFF),
    onPrimaryContainer = Color(0xFF1B0B5C),
    secondary = Color(0xFFD61F69),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E6),
    onSecondaryContainer = Color(0xFF3E0020),
    tertiary = Color(0xFF00897B),
    onTertiary = Color.White,
    background = Color(0xFFF6F2FF),
    onBackground = Color(0xFF1A1730),
    surface = Color(0xFFF6F2FF),
    onSurface = Color(0xFF1A1730),
    surfaceVariant = Color(0xFFE7E0F7),
    onSurfaceVariant = Color(0xFF4A4560),
    surfaceContainer = Color(0xFFFFFFFF),
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFB4A3FF),
    onPrimary = Color(0xFF2A1580),
    primaryContainer = Color(0xFF4A30C2),
    onPrimaryContainer = Color(0xFFEDE6FF),
    secondary = Color(0xFFFF7EB0),
    onSecondary = Color(0xFF5C0030),
    secondaryContainer = Color(0xFF8A1048),
    onSecondaryContainer = Color(0xFFFFD9E6),
    tertiary = Color(0xFF4FE3D2),
    onTertiary = Color(0xFF003731),
    background = Color(0xFF0F0A24),
    onBackground = Color(0xFFEDE8FF),
    surface = Color(0xFF0F0A24),
    onSurface = Color(0xFFEDE8FF),
    surfaceVariant = Color(0xFF2C2548),
    onSurfaceVariant = Color(0xFFCBC3E6),
    surfaceContainer = Color(0xFF1C1538),
)

private val LightTunerColors = TunerColors(
    inTune = Color(0xFF0F8A47), close = Color(0xFFB45309), off = Color(0xFFC81E3A),
    root = Color(0xFFD61F69), third = Color(0xFF00897B), fifth = Color(0xFFD97706),
    seventh = Color(0xFF5B3FD9), other = Color(0xFF6B6785),
    backgroundGradient = listOf(Color(0xFFF3EEFF), Color(0xFFFCEFF6), Color(0xFFEAF6FF)),
    glass = Color(0xD9FFFFFF),
    heroGradient = listOf(Color(0xFF6A4DF4), Color(0xFFD61F69)),
    isDark = false,
)

private val DarkTunerColors = TunerColors(
    inTune = Color(0xFF3DDC97), close = Color(0xFFFFC145), off = Color(0xFFFF6B7A),
    root = Color(0xFFFF4F9A), third = Color(0xFF2EE6D6), fifth = Color(0xFFFFB020),
    seventh = Color(0xFFA78BFF), other = Color(0xFF8E88B0),
    backgroundGradient = listOf(Color(0xFF0E0922), Color(0xFF1C0F45), Color(0xFF2A0D3A)),
    glass = Color(0xB31C1538),
    heroGradient = listOf(Color(0xFF6A4DF4), Color(0xFFE0337E)),
    isDark = true,
)

val LocalTunerColors = staticCompositionLocalOf { LightTunerColors }

private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontWeight = FontWeight.Black),
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun TunerTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    CompositionLocalProvider(LocalTunerColors provides if (dark) DarkTunerColors else LightTunerColors) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = AppTypography, content = content)
    }
}

/** Full-screen diagonal gradient behind every screen. */
@Composable
fun GradientBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = LocalTunerColors.current.backgroundGradient
    // Transparent Scaffolds/Surfaces inherit LocalContentColor, so set it for the whole tree here.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(modifier.fillMaxSize().background(Brush.linearGradient(colors))) { content() }
    }
}

/** Translucent rounded card that lets the background gradient show through. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = LocalTunerColors.current.glass,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) { content() }
}

/**
 * Continuous tuning colour: green inside ±5 ¢, blending to amber by ±20 ¢ and to red by ±50 ¢.
 */
fun TunerColors.forCents(cents: Double, inTune: Boolean): Color {
    val c = abs(cents)
    return when {
        inTune || c <= 5 -> this.inTune
        c <= 20 -> lerp(this.inTune, close, ((c - 5) / 15).toFloat())
        else -> lerp(close, off, ((c - 20) / 30).toFloat().coerceAtMost(1f))
    }
}

/** Fretboard colour for a scale degree given as semitones above the root. */
fun TunerColors.forDegree(semitones: Int?): Color = when (semitones) {
    null -> seventh
    0 -> root
    3, 4 -> third
    6, 7, 8 -> fifth
    10, 11 -> seventh
    else -> other
}
