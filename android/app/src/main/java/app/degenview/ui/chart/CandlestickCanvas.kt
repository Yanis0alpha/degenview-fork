package app.degenview.ui.chart

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import app.degenview.data.Candle
import app.degenview.data.ChartDrawing
import app.degenview.data.ChartTimeframe
import app.degenview.data.DrawingTool
import app.degenview.data.IndicatorSettings
import app.degenview.data.PriceMark
import app.degenview.data.TechnicalIndicators
import app.degenview.ui.theme.DegenViewColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose candlestick chart rendered on a GPU-accelerated [Canvas].
 * Supports:
 * - Auto-scale toggle (free vertical + horizontal pan & zoom when disabled)
 * - Logarithmic price scale (delegated to Rust `degenview-chart-core`)
 * - Drawing tools: Horizontal Line, Trend Line, Long/Short Risk-Reward Position boxes
 * - Technical indicators: EMA 20, EMA 50, RSI 14 sub-pane
 * - Tap crosshair inspection & bottom time axis
 */
@Composable
fun CandlestickCanvas(
    candles: List<Candle>,
    timeframe: ChartTimeframe,
    autoScale: Boolean,
    logScale: Boolean,
    resetSignal: Int,
    activeTool: DrawingTool,
    drawings: List<ChartDrawing>,
    indicators: IndicatorSettings,
    computePriceMarks: (top: Double, bottom: Double, heightPx: Float, fontSizePx: Float, logarithmic: Boolean) -> List<PriceMark>,
    onAddDrawing: (ChartDrawing) -> Unit,
    onSelectCandle: (Candle?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var visibleCount by remember(candles) { mutableFloatStateOf(60f) }
    var scrollOffset by remember(candles) { mutableFloatStateOf(0f) }
    var crosshairX by remember(candles) { mutableStateOf<Float?>(null) }

    // Manual price bounds used when autoScale == false
    var manualTop by remember(candles) { mutableDoubleStateOf(Double.NaN) }
    var manualBottom by remember(candles) { mutableDoubleStateOf(Double.NaN) }

    // Pending first tap for 2-point TrendLine tool
    var pendingTrendStart by remember(candles, activeTool) { mutableStateOf<Pair<Int, Double>?>(null) }

    LaunchedEffect(resetSignal) {
        visibleCount = 60f
        scrollOffset = 0f
        manualTop = Double.NaN
        manualBottom = Double.NaN
        crosshairX = null
        onSelectCandle(null)
    }

    val ema20 = remember(candles, indicators.showEma20) {
        if (indicators.showEma20) TechnicalIndicators.ema(candles, 20) else emptyList()
    }
    val ema50 = remember(candles, indicators.showEma50) {
        if (indicators.showEma50) TechnicalIndicators.ema(candles, 50) else emptyList()
    }
    val rsi14 = remember(candles, indicators.showRsi14) {
        if (indicators.showRsi14) TechnicalIndicators.rsi(candles, 14) else emptyList()
    }

    val labelPaintRegular = remember {
        Paint().apply {
            isAntiAlias = true
            color = DegenViewColors.TextSecondary.toArgb()
            textSize = 25f
            typeface = Typeface.MONOSPACE
        }
    }
    val labelPaintBold = remember {
        Paint().apply {
            isAntiAlias = true
            color = DegenViewColors.TextPrimary.toArgb()
            textSize = 25f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val badgePaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = Color.White.toArgb()
            textSize = 23f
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

    // Helper to compute auto bounds for current visible slice
    fun computeAutoBounds(): Pair<Double, Double> {
        if (candles.isEmpty()) return 1.0 to 0.0
        val count = visibleCount.roundToInt().coerceIn(1, candles.size)
        val endIndex = (candles.size - scrollOffset.roundToInt()).coerceIn(count, candles.size)
        val startIndex = (endIndex - count).coerceAtLeast(0)
        var minP = Double.POSITIVE_INFINITY
        var maxP = Double.NEGATIVE_INFINITY
        for (i in startIndex until endIndex) {
            minP = min(minP, candles[i].low)
            maxP = max(maxP, candles[i].high)
        }
        val pad = ((maxP - minP) * 0.08).coerceAtLeast(1e-6)
        return (maxP + pad) to (minP - pad)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
            .pointerInput(candles, activeTool, autoScale, logScale, indicators.showRsi14) {
                detectTapGestures(
                    onTap = { offset ->
                        if (candles.isEmpty()) return@detectTapGestures
                        val priceAxisWidth = 152f
                        val timeAxisHeight = 44f
                        val rsiHeight = if (indicators.showRsi14) size.height * 0.20f else 0f
                        val chartWidth = (size.width - priceAxisWidth).coerceAtLeast(1f)
                        val plotHeight = (size.height - timeAxisHeight - rsiHeight).coerceAtLeast(1f)
                        val volumeHeight = plotHeight * 0.16f
                        val priceHeight = plotHeight - volumeHeight

                        val count = visibleCount.roundToInt().coerceIn(1, candles.size)
                        val endIndex = (candles.size - scrollOffset.roundToInt()).coerceIn(count, candles.size)
                        val startIndex = (endIndex - count).coerceAtLeast(0)
                        val sliceSize = (endIndex - startIndex).coerceAtLeast(1)

                        val (autoTop, autoBot) = computeAutoBounds()
                        val topPrice = if (!autoScale && manualTop.isFinite()) manualTop else autoTop
                        val botPrice = if (!autoScale && manualBottom.isFinite()) manualBottom else autoBot

                        fun yToPrice(y: Float): Double {
                            val frac = (y / priceHeight).toDouble()
                            return if (logScale && topPrice > 0.0 && botPrice > 0.0) {
                                val topLn = ln(topPrice)
                                val botLn = ln(botPrice)
                                exp(topLn - frac * (topLn - botLn))
                            } else {
                                topPrice - frac * (topPrice - botPrice)
                            }
                        }

                        val stepX = chartWidth / sliceSize
                        val barIdx = (startIndex + (offset.x / stepX).toInt()).coerceIn(0, candles.lastIndex)
                        val tappedPrice = yToPrice(offset.y)

                        when (activeTool) {
                            DrawingTool.NONE -> {
                                crosshairX = if (crosshairX != null && abs(crosshairX!! - offset.x) < 24f) {
                                    onSelectCandle(null)
                                    null
                                } else {
                                    offset.x
                                }
                            }
                            DrawingTool.HORIZONTAL_LINE -> {
                                onAddDrawing(ChartDrawing.HorizontalLine(tappedPrice))
                            }
                            DrawingTool.TREND_LINE -> {
                                val start = pendingTrendStart
                                if (start == null) {
                                    pendingTrendStart = barIdx to tappedPrice
                                } else {
                                    onAddDrawing(
                                        ChartDrawing.TrendLine(
                                            startIndex = start.first,
                                            startPrice = start.second,
                                            endIndex = barIdx,
                                            endPrice = tappedPrice,
                                        )
                                    )
                                    pendingTrendStart = null
                                }
                            }
                            DrawingTool.LONG_POSITION -> {
                                val risk = (topPrice - botPrice) * 0.08
                                onAddDrawing(
                                    ChartDrawing.PositionBox(
                                        isLong = true,
                                        startIndex = barIdx,
                                        entryPrice = tappedPrice,
                                        takeProfit = tappedPrice + risk * 2.0,
                                        stopLoss = tappedPrice - risk,
                                    )
                                )
                            }
                            DrawingTool.SHORT_POSITION -> {
                                val risk = (topPrice - botPrice) * 0.08
                                onAddDrawing(
                                    ChartDrawing.PositionBox(
                                        isLong = false,
                                        startIndex = barIdx,
                                        entryPrice = tappedPrice,
                                        takeProfit = tappedPrice - risk * 2.0,
                                        stopLoss = tappedPrice + risk,
                                    )
                                )
                            }
                        }
                    }
                )
            }
            .pointerInput(candles, autoScale) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (candles.isEmpty()) return@detectTransformGestures
                    crosshairX = null
                    onSelectCandle(null)

                    // Horizontal zoom & pan
                    if (zoom != 1f) {
                        visibleCount = (visibleCount / zoom)
                            .coerceIn(15f, candles.size.toFloat().coerceAtLeast(15f))
                    }
                    val pxPerBar = (size.width / visibleCount).coerceAtLeast(1f)
                    val maxOffset = (candles.size - visibleCount).coerceAtLeast(0f)
                    scrollOffset = (scrollOffset + pan.x / pxPerBar).coerceIn(0f, maxOffset)

                    // Free vertical pan & vertical zoom when Auto-Scale is OFF
                    if (!autoScale) {
                        if (!manualTop.isFinite() || !manualBottom.isFinite()) {
                            val (t, b) = computeAutoBounds()
                            manualTop = t
                            manualBottom = b
                        }
                        val range = (manualTop - manualBottom).coerceAtLeast(1e-6)
                        val deltaPrice = (pan.y / size.height.coerceAtLeast(1)) * range
                        manualTop += deltaPrice
                        manualBottom += deltaPrice

                        if (zoom != 1f) {
                            val mid = (manualTop + manualBottom) / 2.0
                            val newHalf = ((manualTop - manualBottom) / 2.0) / zoom.toDouble()
                            manualTop = mid + newHalf
                            manualBottom = mid - newHalf
                        }
                    } else {
                        manualTop = Double.NaN
                        manualBottom = Double.NaN
                    }
                }
            }
    ) {
        if (candles.isEmpty()) return@Canvas

        val priceAxisWidth = 152f
        val timeAxisHeight = 44f
        val rsiHeight = if (indicators.showRsi14) size.height * 0.20f else 0f
        val chartWidth = (size.width - priceAxisWidth).coerceAtLeast(1f)
        val plotHeight = (size.height - timeAxisHeight - rsiHeight).coerceAtLeast(1f)
        val volumeHeight = plotHeight * 0.16f
        val priceHeight = plotHeight - volumeHeight

        val count = visibleCount.roundToInt().coerceIn(1, candles.size)
        val endIndex = (candles.size - scrollOffset.roundToInt()).coerceIn(count, candles.size)
        val startIndex = (endIndex - count).coerceAtLeast(0)
        val slice = candles.subList(startIndex, endIndex)
        if (slice.isEmpty()) return@Canvas

        val (autoTop, autoBot) = computeAutoBounds()
        val topPrice = if (!autoScale && manualTop.isFinite()) manualTop else autoTop
        val bottomPrice = if (!autoScale && manualBottom.isFinite()) manualBottom else autoBot
        val priceRange = (topPrice - bottomPrice).coerceAtLeast(1e-6)

        var maxVolume = 0.0
        for (c in slice) maxVolume = max(maxVolume, c.volume)

        fun priceToY(price: Double): Float {
            return if (logScale && topPrice > 0.0 && bottomPrice > 0.0 && price > 0.0) {
                val topLn = ln(topPrice)
                val botLn = ln(bottomPrice)
                (((topLn - ln(price)) / (topLn - botLn)) * priceHeight).toFloat()
            } else {
                (((topPrice - price) / priceRange) * priceHeight).toFloat()
            }
        }

        val stepX = chartWidth / slice.size
        fun indexToX(globalIndex: Int): Float = (globalIndex - startIndex) * stepX + stepX / 2f

        // 1. Price grid & Rust-computed axis labels
        val marks = computePriceMarks(topPrice, bottomPrice, priceHeight, labelPaintRegular.textSize, logScale)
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
                    chartWidth + 10f,
                    y + paint.textSize * 0.35f,
                    paint,
                )
            }
        }

        // Axis dividers
        drawLine(
            color = DegenViewColors.Border,
            start = Offset(chartWidth, 0f),
            end = Offset(chartWidth, size.height - timeAxisHeight),
            strokeWidth = 1.5f,
        )
        drawLine(
            color = DegenViewColors.Border,
            start = Offset(0f, plotHeight),
            end = Offset(size.width, plotHeight),
            strokeWidth = 1.5f,
        )

        // 2. Candles, volume bars & time labels
        val bodyWidth = (stepX * 0.68f).coerceAtLeast(2f)
        val labelEvery = max(1, slice.size / 4)

        slice.forEachIndexed { idx, candle ->
            val centerX = idx * stepX + stepX / 2f
            val color = if (candle.isUp) DegenViewColors.Bullish else DegenViewColors.Bearish

            if (maxVolume > 0.0) {
                val volH = ((candle.volume / maxVolume) * (volumeHeight * 0.85f)).toFloat()
                drawRect(
                    color = color.copy(alpha = 0.25f),
                    topLeft = Offset(centerX - bodyWidth / 2f, plotHeight - volH),
                    size = Size(bodyWidth, volH),
                )
            }

            val highY = priceToY(candle.high)
            val lowY = priceToY(candle.low)
            drawLine(
                color = color,
                start = Offset(centerX, highY),
                end = Offset(centerX, lowY),
                strokeWidth = (stepX * 0.12f).coerceIn(1.5f, 3f),
            )

            val openY = priceToY(candle.open)
            val closeY = priceToY(candle.close)
            val topY = min(openY, closeY)
            val bodyH = max(2f, abs(closeY - openY))
            drawRect(
                color = color,
                topLeft = Offset(centerX - bodyWidth / 2f, topY),
                size = Size(bodyWidth, bodyH),
            )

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
                        (centerX - 30f).coerceAtLeast(4f),
                        size.height - timeAxisHeight * 0.28f,
                        labelPaintRegular,
                    )
                }
            }
        }

        // 3. EMA Overlays
        fun drawLineOverlay(series: List<Double?>, color: Color) {
            if (series.isEmpty()) return
            val path = Path()
            var started = false
            for (idx in slice.indices) {
                val v = series.getOrNull(startIndex + idx) ?: continue
                val x = idx * stepX + stepX / 2f
                val y = priceToY(v)
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
            }
            if (started) {
                drawPath(path = path, color = color, style = Stroke(width = 2.5f))
            }
        }
        if (indicators.showEma20) drawLineOverlay(ema20, Color(0xFFFFB74D))
        if (indicators.showEma50) drawLineOverlay(ema50, Color(0xFF4FC3F7))

        // 4. User Drawings
        for (drawing in drawings) {
            when (drawing) {
                is ChartDrawing.HorizontalLine -> {
                    val y = priceToY(drawing.price)
                    if (y in 0f..priceHeight) {
                        drawLine(
                            color = DegenViewColors.Accent,
                            start = Offset(0f, y),
                            end = Offset(chartWidth, y),
                            strokeWidth = 2.5f,
                        )
                        drawRect(
                            color = DegenViewColors.Accent,
                            topLeft = Offset(chartWidth + 2f, y - 16f),
                            size = Size(priceAxisWidth - 4f, 32f),
                        )
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText(
                                formatPrice(drawing.price),
                                chartWidth + 10f,
                                y + 8f,
                                badgePaint,
                            )
                        }
                    }
                }
                is ChartDrawing.TrendLine -> {
                    val x1 = indexToX(drawing.startIndex)
                    val y1 = priceToY(drawing.startPrice)
                    val x2 = indexToX(drawing.endIndex)
                    val y2 = priceToY(drawing.endPrice)
                    drawLine(
                        color = Color(0xFFFFCA28),
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = 3f,
                    )
                    drawCircle(Color(0xFFFFCA28), radius = 6f, center = Offset(x1, y1))
                    drawCircle(Color(0xFFFFCA28), radius = 6f, center = Offset(x2, y2))
                }
                is ChartDrawing.PositionBox -> {
                    val xStart = indexToX(drawing.startIndex)
                    val boxWidth = (stepX * 14f).coerceAtLeast(80f)
                    val entryY = priceToY(drawing.entryPrice)
                    val tpY = priceToY(drawing.takeProfit)
                    val slY = priceToY(drawing.stopLoss)

                    // Profit zone (green)
                    drawRect(
                        color = DegenViewColors.Bullish.copy(alpha = 0.22f),
                        topLeft = Offset(xStart, min(entryY, tpY)),
                        size = Size(boxWidth, abs(tpY - entryY)),
                    )
                    // Loss zone (red)
                    drawRect(
                        color = DegenViewColors.Bearish.copy(alpha = 0.22f),
                        topLeft = Offset(xStart, min(entryY, slY)),
                        size = Size(boxWidth, abs(slY - entryY)),
                    )
                    // Entry line
                    drawLine(
                        color = Color.White,
                        start = Offset(xStart, entryY),
                        end = Offset(xStart + boxWidth, entryY),
                        strokeWidth = 2f,
                    )
                    drawIntoCanvas { canvas ->
                        val tag = if (drawing.isLong) "LONG R:R 2.0" else "SHORT R:R 2.0"
                        canvas.nativeCanvas.drawText(
                            tag,
                            xStart + 6f,
                            entryY - 6f,
                            badgePaint,
                        )
                    }
                }
            }
        }

        // Pending first point indicator for TrendLine
        pendingTrendStart?.let { (idx, price) ->
            drawCircle(
                color = Color(0xFFFFCA28),
                radius = 8f,
                center = Offset(indexToX(idx), priceToY(price)),
            )
        }

        // 5. RSI 14 Sub-Pane
        if (indicators.showRsi14 && rsiHeight > 20f) {
            val rsiTop = plotHeight + 4f
            val rsiBot = plotHeight + rsiHeight - 4f
            fun rsiToY(v: Double): Float = rsiTop + ((100.0 - v) / 100.0 * (rsiBot - rsiTop)).toFloat()

            val y70 = rsiToY(70.0)
            val y30 = rsiToY(30.0)
            drawLine(DegenViewColors.Bearish.copy(alpha = 0.4f), Offset(0f, y70), Offset(chartWidth, y70), 1f, pathEffect = dashEffect)
            drawLine(DegenViewColors.Bullish.copy(alpha = 0.4f), Offset(0f, y30), Offset(chartWidth, y30), 1f, pathEffect = dashEffect)

            val rsiPath = Path()
            var started = false
            for (idx in slice.indices) {
                val v = rsi14.getOrNull(startIndex + idx) ?: continue
                val x = idx * stepX + stepX / 2f
                val y = rsiToY(v)
                if (!started) {
                    rsiPath.moveTo(x, y)
                    started = true
                } else {
                    rsiPath.lineTo(x, y)
                }
            }
            if (started) {
                drawPath(rsiPath, color = Color(0xFFBA68C8), style = Stroke(width = 2.2f))
            }
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText("RSI 14", 8f, rsiTop + 22f, labelPaintRegular)
                canvas.nativeCanvas.drawText("70", chartWidth + 10f, y70 + 8f, labelPaintRegular)
                canvas.nativeCanvas.drawText("30", chartWidth + 10f, y30 + 8f, labelPaintRegular)
            }
        }

        // 6. Last price dashed line
        val lastCandle = slice.last()
        val lastY = priceToY(lastCandle.close)
        val lastColor: Color = if (lastCandle.isUp) DegenViewColors.Bullish else DegenViewColors.Bearish
        if (lastY in 0f..priceHeight) {
            drawLine(
                color = lastColor.copy(alpha = 0.75f),
                start = Offset(0f, lastY),
                end = Offset(chartWidth, lastY),
                strokeWidth = 1.5f,
                pathEffect = dashEffect,
            )
        }

        // 7. Crosshair inspection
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
