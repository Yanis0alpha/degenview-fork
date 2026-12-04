package app.degenview.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object DegenViewColors {
    val Background = Color(0xFF0B0E11)
    val Surface = Color(0xFF131722)
    val SurfaceVariant = Color(0xFF1E222D)
    val Border = Color(0xFF2A2E39)
    val TextPrimary = Color(0xFFD1D4DC)
    val TextSecondary = Color(0xFF787B86)
    val Bullish = Color(0xFF26A69A)
    val Bearish = Color(0xFFEF5350)
    val Accent = Color(0xFF2962FF)
}

private val DarkColors = darkColorScheme(
    primary = DegenViewColors.Accent,
    background = DegenViewColors.Background,
    surface = DegenViewColors.Surface,
    surfaceVariant = DegenViewColors.SurfaceVariant,
    onBackground = DegenViewColors.TextPrimary,
    onSurface = DegenViewColors.TextPrimary,
    onSurfaceVariant = DegenViewColors.TextSecondary,
)

@Composable
fun DegenViewTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
