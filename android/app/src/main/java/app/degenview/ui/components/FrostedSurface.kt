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
import app.degenview.ui.theme.LocalUiOpacity

/**
 * Crash-free translucent glass surface controlled by [LocalUiOpacity] (Android 8/9+ safe).
 */
@Composable
fun FrostedSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    shadowElevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val opacity = LocalUiOpacity.current
    val base = DegenViewColors.Surface
    val glassBrush = Brush.verticalGradient(
        colors = listOf(
            base.copy(alpha = (opacity * 0.90f).coerceIn(0.25f, 1.0f)),
            base.copy(alpha = opacity.coerceIn(0.30f, 1.0f)),
        )
    )
    Surface(
        shape = shape,
        color = Color.Transparent,
        shadowElevation = shadowElevation,
        border = BorderStroke(1.dp, DegenViewColors.TextPrimary.copy(alpha = 0.14f)),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.background(glassBrush),
            content = content,
        )
    }
}
