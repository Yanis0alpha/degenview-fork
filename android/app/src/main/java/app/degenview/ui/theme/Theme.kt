package app.degenview.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class DegenPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val bullish: Color,
    val bearish: Color,
    val accent: Color,
    val warning: Color,
)

val DarkPalette = DegenPalette(
    background = Color(0xFF0B0E11),
    surface = Color(0xFF131722),
    surfaceVariant = Color(0xFF1E222D),
    border = Color(0xFF2A2E39),
    textPrimary = Color(0xFFD1D4DC),
    textSecondary = Color(0xFF787B86),
    bullish = Color(0xFF26A69A),
    bearish = Color(0xFFEF5350),
    accent = Color(0xFF2962FF),
    warning = Color(0xFFFFB74D),
)

val LightPalette = DegenPalette(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFF4F6F9),
    surfaceVariant = Color(0xFFE6EAF0),
    border = Color(0xFFD1D5DB),
    textPrimary = Color(0xFF131722),
    textSecondary = Color(0xFF6B7280),
    bullish = Color(0xFF089981),
    bearish = Color(0xFFF23645),
    accent = Color(0xFF2962FF),
    warning = Color(0xFFF59E0B),
)

val LocalDegenPalette = staticCompositionLocalOf { DarkPalette }

object DegenViewColors {
    val Background @Composable get() = LocalDegenPalette.current.background
    val Surface @Composable get() = LocalDegenPalette.current.surface
    val SurfaceVariant @Composable get() = LocalDegenPalette.current.surfaceVariant
    val Border @Composable get() = LocalDegenPalette.current.border
    val TextPrimary @Composable get() = LocalDegenPalette.current.textPrimary
    val TextSecondary @Composable get() = LocalDegenPalette.current.textSecondary
    val Bullish @Composable get() = LocalDegenPalette.current.bullish
    val Bearish @Composable get() = LocalDegenPalette.current.bearish
    val Accent @Composable get() = LocalDegenPalette.current.accent
    val Warning @Composable get() = LocalDegenPalette.current.warning
}

@Composable
fun DegenViewTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.surfaceVariant,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.surfaceVariant,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
        )
    }

    CompositionLocalProvider(LocalDegenPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
