package io.github.yellomush.pickle.ui.theme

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
import androidx.compose.material3.Shapes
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.yellomush.pickle.R
import androidx.compose.ui.unit.dp
import io.github.yellomush.pickle.data.ThemeMode
import kotlin.math.abs

/**
 * Pastel colour blocks. Text on them is always [TunerColors.ink], in light and dark mode,
 * so every block reads the same way.
 */
@Immutable
data class Pastels(
    val yellow: Color,
    val pink: Color,
    val lilac: Color,
    val mint: Color,
    val peach: Color,
    val coral: Color,
    val sage: Color,
    val sky: Color,
) {
    /** For lists without a meaning per item: cycles through the blocks. */
    fun cycle(i: Int): Color = listOf(yellow, pink, lilac, mint, peach, sky, sage, coral)[Math.floorMod(i, 8)]
}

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
    /** Plain cards ("paper"): white on cream, charcoal in dark mode. */
    val glass: Color,
    val heroGradient: List<Color>,
    val isDark: Boolean,
    val pastel: Pastels,
    /** Near-black used for text on pastel blocks and for the pill buttons and bottom bar. */
    val ink: Color,
)

private val Ink = Color(0xFF17151F)
private val Cream = Color(0xFFFBF6EC)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E1FF),
    onPrimaryContainer = Ink,
    secondary = Color(0xFFE0457F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF7C6DD),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF1F8F72),
    onTertiary = Color.White,
    background = Cream,
    onBackground = Ink,
    surface = Cream,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEFE8DA),
    onSurfaceVariant = Color(0xFF5C5866),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    outline = Color(0xFFD9D2C3),
    outlineVariant = Color(0xFFE8E1D2),
)

// Dark mode is neutral black/grey (no purple tint); pastels and status colours carry the colour.
private val DarkBg = Color(0xFF0A0A0A)
private val DarkPaper = Color(0xFF1A1A1A)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFF6F0E3),
    onPrimary = Ink,
    primaryContainer = Color(0xFF2A2A2A),
    onPrimaryContainer = Color(0xFFF6F0E3),
    secondary = Color(0xFFFF8DB8),
    onSecondary = Ink,
    secondaryContainer = Color(0xFF2E2E2E),
    onSecondaryContainer = Color(0xFFF6F0E3),
    tertiary = Color(0xFF7FE0C3),
    onTertiary = Ink,
    background = DarkBg,
    onBackground = Color(0xFFF6F0E3),
    surface = DarkBg,
    onSurface = Color(0xFFF6F0E3),
    surfaceVariant = Color(0xFF262626),
    onSurfaceVariant = Color(0xFFB5B5B5),
    surfaceContainer = DarkPaper,
    surfaceContainerHigh = Color(0xFF262626),
    outline = Color(0xFF4A4A4A),
    outlineVariant = Color(0xFF2E2E2E),
)

private val LightPastels = Pastels(
    yellow = Color(0xFFF7DD72), pink = Color(0xFFF5BCD9), lilac = Color(0xFFC9C2FA), mint = Color(0xFFBFE6D6),
    peach = Color(0xFFFAD2B1), coral = Color(0xFFF6A39A), sage = Color(0xFFC6D79A), sky = Color(0xFFBCD2F5),
)

// Slightly deeper so the blocks don't glare on charcoal; text on them stays ink.
private val DarkPastels = Pastels(
    yellow = Color(0xFFE9CC5C), pink = Color(0xFFE6A6C7), lilac = Color(0xFFB2AAF0), mint = Color(0xFFA6D6C3),
    peach = Color(0xFFEDBD97), coral = Color(0xFFE88D84), sage = Color(0xFFB2C582), sky = Color(0xFFA6BFE8),
)

private val LightTunerColors = TunerColors(
    inTune = Color(0xFF1E9E5A), close = Color(0xFFDB8E10), off = Color(0xFFE0484D),
    root = Color(0xFFE0457F), third = Color(0xFF1F9E80), fifth = Color(0xFFE39A12),
    seventh = Color(0xFF6E5FE6), other = Color(0xFF8A8597),
    backgroundGradient = listOf(Cream, Cream),
    glass = Color.White,
    heroGradient = listOf(LightPastels.lilac, LightPastels.pink),
    isDark = false,
    pastel = LightPastels,
    ink = Ink,
)

private val DarkTunerColors = TunerColors(
    inTune = Color(0xFF4FD68E), close = Color(0xFFFFC145), off = Color(0xFFFF6B70),
    root = Color(0xFFFF6FA5), third = Color(0xFF4FD8B8), fifth = Color(0xFFFFB627),
    seventh = Color(0xFFA99CFF), other = Color(0xFF9E9E9E),
    backgroundGradient = listOf(DarkBg, DarkBg),
    glass = DarkPaper,
    heroGradient = listOf(DarkPastels.lilac, DarkPastels.pink),
    isDark = true,
    pastel = DarkPastels,
    ink = Ink,
)

val LocalTunerColors = staticCompositionLocalOf { LightTunerColors }

val Outfit = FontFamily(
    Font(R.font.outfit_light, FontWeight.Light),
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold),
    Font(R.font.outfit_extrabold, FontWeight.ExtraBold),
)

private val AppTypography = Typography().run {
    fun TextStyle.outfit(weight: FontWeight, tracking: Double = 0.0) =
        copy(fontFamily = Outfit, fontWeight = weight, letterSpacing = if (tracking == 0.0) letterSpacing else tracking.sp)
    copy(
        displayLarge = displayLarge.outfit(FontWeight.ExtraBold, -1.0),
        displayMedium = displayMedium.outfit(FontWeight.ExtraBold, -0.8),
        displaySmall = displaySmall.outfit(FontWeight.Bold, -0.6),
        headlineLarge = headlineLarge.outfit(FontWeight.Bold, -0.6),
        headlineMedium = headlineMedium.outfit(FontWeight.Bold, -0.4),
        headlineSmall = headlineSmall.outfit(FontWeight.SemiBold, -0.2),
        titleLarge = titleLarge.outfit(FontWeight.SemiBold),
        titleMedium = titleMedium.outfit(FontWeight.SemiBold),
        titleSmall = titleSmall.outfit(FontWeight.Medium),
        bodyLarge = bodyLarge.outfit(FontWeight.Normal),
        bodyMedium = bodyMedium.outfit(FontWeight.Normal),
        bodySmall = bodySmall.outfit(FontWeight.Normal),
        labelLarge = labelLarge.outfit(FontWeight.SemiBold),
        labelMedium = labelMedium.outfit(FontWeight.Medium),
        labelSmall = labelSmall.outfit(FontWeight.Medium),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun TunerTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    CompositionLocalProvider(LocalTunerColors provides if (dark) DarkTunerColors else LightTunerColors) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/** Full-screen background behind every screen (flat cream / charcoal). */
@Composable
fun GradientBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = LocalTunerColors.current.backgroundGradient
    // Transparent Scaffolds/Surfaces inherit LocalContentColor, so set it for the whole tree here.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(modifier.fillMaxSize().background(Brush.linearGradient(colors))) { content() }
    }
}

/** Plain "paper" card: white on cream (charcoal in dark mode), large rounded corners, no shadow. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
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
