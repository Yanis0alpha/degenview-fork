package app.degenview.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.degenview.ui.theme.DegenViewColors
import app.degenview.ui.theme.LocalUiOpacity
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Real-time backdrop blur surface compatible with Android 9 (API 28) via BlurView + RenderScriptBlur,
 * and Android 12+ via RenderEffectBlur. Tint opacity is controlled by [LocalUiOpacity].
 */
@Composable
fun FrostedSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    blurRadius: Float = 18f,
    shadowElevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val opacity = LocalUiOpacity.current
    val base = DegenViewColors.Surface
    val overlayArgb = base.copy(alpha = (opacity * 0.72f).coerceIn(0.15f, 0.92f)).toArgb()

    Surface(
        shape = shape,
        color = Color.Transparent,
        shadowElevation = shadowElevation,
        border = BorderStroke(1.dp, DegenViewColors.TextPrimary.copy(alpha = 0.14f)),
        modifier = modifier,
    ) {
        Box(modifier = Modifier.clip(shape)) {
            AndroidView(
                modifier = Modifier.matchParentSize(),
                factory = { ctx ->
                    val blurView = BlurView(ctx)
                    val root = ctx.findActivity()?.window?.decorView?.findViewById<ViewGroup>(android.R.id.content)
                    if (root != null) {
                        val algo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            RenderEffectBlur()
                        } else {
                            @Suppress("DEPRECATION")
                            RenderScriptBlur(ctx)
                        }
                        blurView.setupWith(root, algo)
                            .setBlurRadius(blurRadius.coerceIn(1f, 25f))
                            .setOverlayColor(overlayArgb)
                            .setBlurAutoUpdate(true)
                    }
                    blurView
                },
                update = { blurView ->
                    blurView.setOverlayColor(overlayArgb)
                },
            )
            Box(
                modifier = Modifier.background(Color.Transparent),
                content = content,
            )
        }
    }
}
