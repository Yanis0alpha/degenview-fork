package app.degenview.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import app.degenview.ui.theme.LocalDegenPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive organic background shapes (pill, scalloped flower/cookie, radial glow orbs)
 * so translucent & blurred cards/lists show depth and glass refraction clearly.
 */
@Composable
fun M3ExpressiveBackdrop(
    modifier: Modifier = Modifier,
) {
    val palette = LocalDegenPalette.current
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // 1. Top-right glowing accent orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.accent.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(w * 0.85f, h * 0.14f),
                radius = w * 0.65f,
            ),
            radius = w * 0.65f,
            center = Offset(w * 0.85f, h * 0.14f),
        )

        // 2. Center-left M3 Expressive 8-lobe scalloped shape (cookie/flower)
        val cx = w * 0.18f
        val cy = h * 0.46f
        val outerR = w * 0.34f
        val innerR = w * 0.27f
        val lobes = 8
        val steps = 120
        val cookiePath = Path()
        for (i in 0..steps) {
            val angle = (2.0 * PI * i) / steps
            val r = innerR + (outerR - innerR) * (0.5 + 0.5 * cos(lobes * angle)).toFloat()
            val x = cx + r * cos(angle).toFloat()
            val y = cy + r * sin(angle).toFloat()
            if (i == 0) cookiePath.moveTo(x, y) else cookiePath.lineTo(x, y)
        }
        cookiePath.close()
        drawPath(
            path = cookiePath,
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.bullish.copy(alpha = 0.34f),
                    palette.accent.copy(alpha = 0.24f),
                ),
                start = Offset(cx - outerR, cy - outerR),
                end = Offset(cx + outerR, cy + outerR),
            ),
        )

        // 3. Bottom-right rotated M3 Expressive rounded pill
        rotate(degrees = -22f, pivot = Offset(w * 0.78f, h * 0.78f)) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.warning.copy(alpha = 0.30f),
                        palette.bearish.copy(alpha = 0.26f),
                    ),
                    start = Offset(w * 0.45f, h * 0.66f),
                    end = Offset(w * 1.05f, h * 0.90f),
                ),
                topLeft = Offset(w * 0.46f, h * 0.68f),
                size = Size(w * 0.62f, h * 0.20f),
                cornerRadius = CornerRadius(120f, 120f),
            )
        }
    }
}
