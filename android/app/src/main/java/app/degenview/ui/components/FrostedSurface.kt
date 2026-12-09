package app.degenview.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.degenview.ui.theme.DegenViewColors

/**
 * Android 9+ (API 26+) compatible frosted-glass / translucent surface.
 * Uses a layered translucent gradient + subtle specular border so floating bars
 * have a crisp glassmorphism look even on Android 9 where RenderEffect blur (API 31) is unavailable.
 */
@Composable
fun FrostedSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    shadowElevation: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val base = DegenViewColors.Surface
    val glassBrush = Brush.verticalGradient(
        colors = listOf(
            base.copy(alpha = 0.76f),
            base.copy(alpha = 0.88f),
        )
    )
    Surface(
        shape = shape,
        color = Color.Transparent,
        shadowElevation = shadowElevation,
        border = BorderStroke(1.dp, DegenViewColors.TextPrimary.copy(alpha = 0.12f)),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.background(glassBrush),
            content = content,
        )
    }
}
