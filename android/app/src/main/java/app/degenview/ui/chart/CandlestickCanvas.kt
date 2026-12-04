package app.degenview.ui.chart

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import app.degenview.data.Candle
import app.degenview.data.ChartTimeframe
import app.degenview.data.PriceMark
import app.degenview.ui.theme.DegenViewColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose candlestick chart rendered on a GPU-accelerated [Canvas].
 * Supports horizontal pan, pinch-to-zoom, tap crosshair inspection, bottom time axis,
 * and Rust-computed price axis marks (`degenview-chart-core`).
 */
@Composable
fun CandlestickCanvas(
    candles: List<Candle>,
    timeframe: ChartTimeframe,
    computePriceMarks: (top: Double, bottom: Double, heightPx: Float, fontSizePx: Float) -> List<PriceMark>,
    onSelectCandle: (Candle?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var visibleCount by remember(candles) { mutableFloatStateOf(60f) }
    var scrollOffset by remember(candles) { mutableFloatStateOf(0f) }
    var crosshairX by remember(candles) { mutableStateOf<Float?>(null) }

    val labelPaintRegular = remember {
        Paint().apply {
            isAntiAlias = true
            color = DegenViewColors.TextSecondary.toArgb()
            textSize = 26f
            typeface = Typeface.MONOSPACE
        }
    }
    val labelPaintBold = remember {
        Paint().apply {
            isAntiAlias = true
            color = DegenViewColors.TextPrimary.toArgb()
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val timeFormatter = remember(timeframe) {
        val pattern = when (timeframe) {
            ChartTimeframe.D1 -> "dd MMM"
            ChartTimeframe.H4 -> "dd MMM HH:mm"
            else -> "HH:mm"
        }
        SimpleDateFormat(pattern, Locale.getDefault())
    }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
            .pointerInput(candles) {
                detectTapGestures(
                    onTap = { offset ->
                        crosshairX = if (crosshairX != null && kotlin.math.abs(crosshairX!! - offset.x) < 24f) {
                            onSelectCandle(null)
                            null
                        } else {
                            offset.x
                        }
                    }
                )
            }
            .pointerInput(candles) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (candles.isEmpty()) return@detectTransformGestures
                    crosshairX = null
                    onSelectCandle(null)
                    if (zoom != 1f) {
                        visibleCount = (visibleCount / zoom)
                            .coerceIn(15f, candles.size.toFloat().coerceAtLeast(15f))
                    }
                    val pxPerBar = (size.width / visibleCount).coerceAtLeast(1f)
                    val maxOffset = (candles.size - visibleCount).coerceAtLeast(0f)
                    scrollOffset = (scrollOffset + pan.x / pxPerBar).coerceIn(0f, maxOffset)
                }
            }
    ) {
        if (candles.isEmpty()) return@Canvas

        val priceAxisWidth = 152f
        val timeAxisHeight = 46f
        val chartWidth = (size.width - priceAxisWidth).coerceAtLeast(1f)
        val plotHeight = (size.height - timeAxisHeight).coerceAtLeast(1f)
        val volumeHeight = plotHeight * 0.18f
        val priceHeight = plotHeight - volumeHeight

        val count = visibleCount.roundToInt().coerceIn(1, candles.size)
        val endIndex = (candles.size - scrollOffset.roundToInt()).coerceIn(count, candles.size)
        val startIndex = (endIndex - count).coerceAtLeast(0)
        val slice = candles.subList(startIndex, endIndex)
        if (slice.isEmpty()) return@Canvas

        var minPrice = Double.POSITIVE_INFINITY
        var maxPrice = Double.NEGATIVE_INFINITY
        var maxVolume = 0.0
        for (c in slice) {
            minPrice = min(minPrice, c.low)
            maxPrice = max(maxPrice, c.high)
            maxVolume = max(maxVolume, c.volume)
        }
        val pad = ((maxPrice - minPrice) * 0.08).coerceAtLeast(1e-6)
        val topPrice = maxPrice + pad
        val bottomPrice = minPrice - pad
        val priceRange = topPrice - bottomPrice

        fun priceToY(price: Double): Float {
            return (((topPrice - price) / priceRange) * priceHeight).toFloat()
        }

        // 1. Price grid & Rust-computed axis labels
        val marks = computePriceMarks(topPrice, bottomPrice, priceHeight, labelPaintRegular.textSize)
        for (mark in marks) {
            val y = priceToY(mark.value)
            if (y < 0f || y > priceHeight) continue
            drawLine(
                color = DegenViewColors.Border.copy(alpha = 0.45f),
                start = Offset(0f, y),
                end = Offset(chartWidth, y),
                strokeWidth = 1f,
            )
            drawIntoCanvas { canvas ->
                val paint = if (mark.bold) labelPaintBold else labelPaintRegular
                canvas.nativeCanvas.drawText(
                    formatPrice(mark.value),
                    chartWidth + 12f,
                    y + paint.textSize * 0.35f,
                    paint,
                )
            }
        }

        // Axis dividers
        drawLine(
            color = DegenViewColors.Border,
            start = Offset(chartWidth, 0f),
            end = Offset(chartWidth, plotHeight),
            strokeWidth = 1.5f,
        )
        drawLine(
            color = DegenViewColors.Border,
            start = Offset(0f, plotHeight),
            end = Offset(size.width, plotHeight),
            strokeWidth = 1.5f,
        )

        // 2. Candles, volume bars & time labels
        val stepX = chartWidth / slice.size
        val bodyWidth = (stepX * 0.68f).coerceAtLeast(2f)
        val labelEvery = max(1, (slice.size / 4))

        slice.forEachIndexed { idx, candle ->
            val centerX = idx * stepX + stepX / 2f
            val color = if (candle.isUp) DegenViewColors.Bullish else DegenViewColors.Bearish

            // Volume bar
            if (maxVolume > 0.0) {
                val volH = ((candle.volume / maxVolume) * (volumeHeight * 0.85f)).toFloat()
                drawRect(
                    color = color.copy(alpha = 0.28f),
                    topLeft = Offset(centerX - bodyWidth / 2f, plotHeight - volH),
                    size = Size(bodyWidth, volH),
                )
            }

            // Wick
            val highY = priceToY(candle.high)
            val lowY = priceToY(candle.low)
            drawLine(
                color = color,
                start = Offset(centerX, highY),
                end = Offset(centerX, lowY),
                strokeWidth = (stepX * 0.12f).coerceIn(1.5f, 3f),
            )

            // Body
            val openY = priceToY(candle.open)
            val closeY = priceToY(candle.close)
            val topY = min(openY, closeY)
            val bodyH = max(2f, kotlin.math.abs(closeY - openY))
            drawRect(
                color = color,
                topLeft = Offset(centerX - bodyWidth / 2f, topY),
                size = Size(bodyWidth, bodyH),
            )

            // Time axis tick & label
            if (idx % labelEvery == 0 && centerX < chartWidth - 60f) {
                drawLine(
                    color = DegenViewColors.Border.copy(alpha = 0.3f),
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, plotHeight),
                    strokeWidth = 1f,
                )
                drawIntoCanvas { canvas ->
                    val label = timeFormatter.format(Date(candle.openTime))
                    canvas.nativeCanvas.drawText(
                        label,
                        (centerX - 32f).coerceAtLeast(4f),
                        plotHeight + timeAxisHeight * 0.68f,
                        labelPaintRegular,
                    )
                }
            }
        }

        // 3. Last price dashed line
        val lastCandle = slice.last()
        val lastY = priceToY(lastCandle.close)
        val lastColor: Color = if (lastCandle.isUp) DegenViewColors.Bullish else DegenViewColors.Bearish
        drawLine(
            color = lastColor.copy(alpha = 0.75f),
            start = Offset(0f, lastY),
            end = Offset(chartWidth, lastY),
            strokeWidth = 1.5f,
            pathEffect = dashEffect,
        )

        // 4. Crosshair inspection
        crosshairX?.let { cx ->
            val clampedIdx = (cx / stepX).toInt().coerceIn(0, slice.lastIndex)
            val selected = slice[clampedIdx]
            onSelectCandle(selected)
            val snapX = clampedIdx * stepX + stepX / 2f
            val snapY = priceToY(selected.close)
            drawLine(
                color = DegenViewColors.TextSecondary.copy(alpha = 0.8f),
                start = Offset(snapX, 0f),
                end = Offset(snapX, plotHeight),
                strokeWidth = 1.2f,
                pathEffect = dashEffect,
            )
            drawLine(
                color = DegenViewColors.TextSecondary.copy(alpha = 0.8f),
                start = Offset(0f, snapY),
                end = Offset(chartWidth, snapY),
                strokeWidth = 1.2f,
                pathEffect = dashEffect,
            )
        }
    }
}

private fun formatPrice(price: Double): String {
    return when {
        price >= 1000.0 -> String.format("%.1f", price)
        price >= 1.0 -> String.format("%.2f", price)
        else -> String.format("%.5f", price)
    }
}
