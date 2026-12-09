package app.degenview.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.degenview.ui.theme.DegenViewColors
import app.degenview.ui.theme.LocalUiOpacity
import com.hoko.blur.HokoBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Real-time Android 9+ backdrop blur using PixelCopy + HokoBlur (SCHEME_NATIVE / MODE_STACK),
 * with a crash-free translucent tint controlled by [LocalUiOpacity].
 */
@Composable
fun FrostedSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    blurRadius: Int = 14,
    shadowElevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val opacity = LocalUiOpacity.current
    val base = DegenViewColors.Surface

    var windowRect by remember { mutableStateOf<Rect?>(null) }
    var blurredBg by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(windowRect) {
        val rect = windowRect ?: return@LaunchedEffect
        val activity = context.findActivity() ?: return@LaunchedEffect
        val window = activity.window ?: return@LaunchedEffect
        if (rect.width() < 8 || rect.height() < 8) return@LaunchedEffect

        // Refresh blurred backdrop periodically while visible (non-recursive, crash-safe)
        while (true) {
            val captured = captureWindowRegion(window, rect)
            if (captured != null) {
                val blurred = withContext(Dispatchers.Default) {
                    runCatching {
                        HokoBlur.with(context)
                            .scheme(HokoBlur.SCHEME_NATIVE)
                            .mode(HokoBlur.MODE_STACK)
                            .radius(blurRadius.coerceIn(1, 25))
                            .sampleFactor(4f)
                            .forceCopy(true)
                            .blur(captured)
                    }.getOrNull()
                }
                captured.recycle()
                if (blurred != null) {
                    blurredBg = blurred.asImageBitmap()
                }
            }
            delay(350L)
        }
    }

    val glassBrush = Brush.verticalGradient(
        colors = listOf(
            base.copy(alpha = (opacity * 0.78f).coerceIn(0.20f, 0.96f)),
            base.copy(alpha = (opacity * 0.88f).coerceIn(0.25f, 0.98f)),
        )
    )

    Surface(
        shape = shape,
        color = Color.Transparent,
        shadowElevation = shadowElevation,
        border = BorderStroke(1.dp, DegenViewColors.TextPrimary.copy(alpha = 0.14f)),
        modifier = modifier.onGloballyPositioned { coords ->
            val b = coords.boundsInWindow()
            val newRect = Rect(
                b.left.toInt().coerceAtLeast(0),
                b.top.toInt().coerceAtLeast(0),
                b.right.toInt().coerceAtLeast(1),
                b.bottom.toInt().coerceAtLeast(1),
            )
            if (newRect.width() > 8 && newRect.height() > 8 && newRect != windowRect) {
                windowRect = newRect
            }
        },
    ) {
        Box(modifier = Modifier.clip(shape)) {
            blurredBg?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Box(
                modifier = Modifier.background(glassBrush),
                content = content,
            )
        }
    }
}

private suspend fun captureWindowRegion(
    window: android.view.Window,
    srcRect: Rect,
): Bitmap? = suspendCancellableCoroutine { cont ->
    try {
        val w = (srcRect.width() / 2).coerceAtLeast(4)
        val h = (srcRect.height() / 2).coerceAtLeast(4)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        PixelCopy.request(
            window,
            srcRect,
            bitmap,
            { result ->
                if (result == PixelCopy.SUCCESS) {
                    cont.resume(bitmap)
                } else {
                    bitmap.recycle()
                    cont.resume(null)
                }
            },
            Handler(Looper.getMainLooper()),
        )
    } catch (_: Throwable) {
        cont.resume(null)
    }
}
