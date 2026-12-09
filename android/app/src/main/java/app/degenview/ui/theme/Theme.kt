package app.degenview.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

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
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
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
    onAccent = Color.White,
    accentContainer = Color(0xFF1E3A8A),
    onAccentContainer = Color(0xFFDBEAFE),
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
    onAccent = Color.White,
    accentContainer = Color(0xFFDBEAFE),
    onAccentContainer = Color(0xFF1E3A8A),
    warning = Color(0xFFF59E0B),
)

val LocalDegenPalette = staticCompositionLocalOf { DarkPalette }
val LocalUiOpacity = staticCompositionLocalOf { 0.85f }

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
    val OnAccent @Composable get() = LocalDegenPalette.current.onAccent
    val AccentContainer @Composable get() = LocalDegenPalette.current.accentContainer
    val OnAccentContainer @Composable get() = LocalDegenPalette.current.onAccentContainer
    val Warning @Composable get() = LocalDegenPalette.current.warning
}

@Composable
fun DegenViewTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = true,
    uiOpacity: Float = 0.85f,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = DarkPalette.accent,
            onPrimary = DarkPalette.onAccent,
            primaryContainer = DarkPalette.accentContainer,
            onPrimaryContainer = DarkPalette.onAccentContainer,
            background = DarkPalette.background,
            surface = DarkPalette.surface,
            surfaceVariant = DarkPalette.surfaceVariant,
            onBackground = DarkPalette.textPrimary,
            onSurface = DarkPalette.textPrimary,
            onSurfaceVariant = DarkPalette.textSecondary,
        )
        else -> lightColorScheme(
            primary = LightPalette.accent,
            onPrimary = LightPalette.onAccent,
            primaryContainer = LightPalette.accentContainer,
            onPrimaryContainer = LightPalette.onAccentContainer,
            background = LightPalette.background,
            surface = LightPalette.surface,
            surfaceVariant = LightPalette.surfaceVariant,
            onBackground = LightPalette.textPrimary,
            onSurface = LightPalette.textPrimary,
            onSurfaceVariant = LightPalette.textSecondary,
        )
    }

    val base = if (darkTheme) DarkPalette else LightPalette
    val palette = base.copy(
        surface = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) colorScheme.surfaceContainerHigh else base.surface,
        surfaceVariant = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) colorScheme.surfaceContainerHighest else base.surfaceVariant,
        accent = colorScheme.primary,
        onAccent = colorScheme.onPrimary,
        accentContainer = colorScheme.primaryContainer,
        onAccentContainer = colorScheme.onPrimaryContainer,
        textPrimary = colorScheme.onSurface,
        textSecondary = colorScheme.onSurfaceVariant,
    )

    CompositionLocalProvider(
        LocalDegenPalette provides palette,
        LocalUiOpacity provides uiOpacity.coerceIn(0.3f, 1.0f),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
