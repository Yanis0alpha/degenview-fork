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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import app.degenview.data.AppSettings
import app.degenview.data.Candle
import app.degenview.data.ChartDrawing
import app.degenview.data.ChartTimeframe
import app.degenview.data.ChartType
import app.degenview.data.DrawingTool
import app.degenview.data.IndicatorSettings
import app.degenview.data.PriceAlert
import app.degenview.data.PriceMark
import app.degenview.data.TechnicalIndicators
import app.degenview.ui.theme.LocalDegenPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class DragHandle { BODY, START, END, TP, SL }

@Composable
fun CandlestickCanvas(
    chartKey: String,
    candles: List<Candle>,
    timeframe: ChartTimeframe,
    settings: AppSettings,
    autoScale: Boolean,
    logScale: Boolean,
    resetSignal: Int,
    activeTool: DrawingTool,
    drawings: List<ChartDrawing>,
    selectedDrawingId: String?,
    alerts: List<PriceAlert>,
    indicators: IndicatorSettings,
    computePriceMarks: (top: Double, bottom: Double, heightPx: Float, fontSizePx: Float, logarithmic: Boolean) -> List<PriceMark>,
    onAddDrawing: (ChartDrawing) -> Unit,
    onUpdateDrawing: (ChartDrawing) -> Unit,
    onSelectDrawing: (String?) -> Unit,
    onSelectCandle: (Candle?) -> Unit,
    onDisableAutoScale: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalDegenPalette.current
    val displayCandles = remember(candles, settings.chartType) {
        if (settings.chartType == ChartType.HEIKIN_ASHI) TechnicalIndicators.heikinAshi(candles) else candles
    }
    val latestCandles by rememberUpdatedState(displayCandles)

    var visibleCount by remember(chartKey) { mutableFloatStateOf(60f) }
    var scrollOffset by remember(chartKey) { mutableFloatStateOf(0f) }
    var crosshairX by remember(chartKey) { mutableStateOf<Float?>(null) }

    var manualTop by remember(chartKey) { mutableDoubleStateOf(Double.NaN) }
    var manualBottom by remember(chartKey) { mutableDoubleStateOf(Double.NaN) }
    // Pending first tap for 2-point tools (TrendLine, Ray, Rectangle, Fibonacci)
    var pendingAnchor by remember(chartKey, activeTool) { mutableStateOf<Pair<Int, Double>?>(null) }

    var activeDragHandle by remember { mutableStateOf<DragHandle?>(null) }

    LaunchedEffect(resetSignal) {
        visibleCount = 60f
        scrollOffset = 0f
        manualTop = Double.NaN
        manualBottom = Double.NaN
        crosshairX = null
        onSelectCandle(null)
    }

    val ema20 = remember(displayCandles, indicators.showEma20) {
        if (indicators.showEma20) TechnicalIndicators.ema(displayCandles, 20) else emptyList()
    }
    val ema50 = remember(displayCandles, indicators.showEma50) {
        if (indicators.showEma50) TechnicalIndicators.ema(displayCandles, 50) else emptyList()
    }
    val bollinger = remember(displayCandles, indicators.showBollinger) {
        if (indicators.showBollinger) TechnicalIndicators.bollingerBands(displayCandles, 20, 2.0) else emptyList()
    }
    val rsi14 = remember(displayCandles, indicators.showRsi14) {
        if (indicators.showRsi14) TechnicalIndicators.rsi(displayCandles, 14) else emptyList()
    }

    val labelPaintRegular = remember(palette) {
        Paint().apply {
            isAntiAlias = true
            color = palette.textSecondary.toArgb()
            textSize = 24f
            typeface = Typeface.MONOSPACE
        }
    }
    val labelPaintBold = remember(palette) {
        Paint().apply {
            isAntiAlias = true
            color = palette.textPrimary.toArgb()
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val badgePaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = Color.White.toArgb()
            textSize = 22f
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

    fun computeAutoBounds(): Pair<Double, Double> {
        if (displayCandles.isEmpty()) return 1.0 to 0.0
        val count = visibleCount.roundToInt().coerceIn(1, displayCandles.size)
        val endIndex = (displayCandles.size - scrollOffset.roundToInt()).coerceIn(count, displayCandles.size)
        val startIndex = (endIndex - count).coerceAtLeast(0)
        var minP = Double.POSITIVE_INFINITY
        var maxP = Double.NEGATIVE_INFINITY
        for (i in startIndex until endIndex) {
            minP = min(minP, displayCandles[i].low)
            maxP = max(maxP, displayCandles[i].high)
        }
        val pad = ((maxP - minP) * 0.08).coerceAtLeast(1e-6)
        return (maxP + pad) to (minP - pad)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .pointerInput(chartKey, activeTool, drawings, selectedDrawingId, autoScale, logScale, indicators.showRsi14) {
                detectTapGestures(
                    onTap = { offset ->
                        val curCandles = latestCandles
                        if (curCandles.isEmpty()) return@detectTapGestures
                        val priceAxisWidth = 152f
                        val timeAxisHeight = 44f
                        val rsiHeight = if (indicators.showRsi14) size.height * 0.20f else 0f
                        val chartWidth = (size.width - priceAxisWidth).coerceAtLeast(1f)
                        val plotHeight = (size.height - timeAxisHeight - rsiHeight).coerceAtLeast(1f)
                        val volumeHeight = if (settings.showVolume) plotHeight * 0.16f else 0f
                        val priceHeight = plotHeight - volumeHeight

                        val count = visibleCount.roundToInt().coerceIn(1, curCandles.size)
                        val endIndex = (curCandles.size - scrollOffset.roundToInt()).coerceIn(count, curCandles.size)
                        val startIndex = (endIndex - count).coerceAtLeast(0)
                        val sliceSize = (endIndex - startIndex).coerceAtLeast(1)
                        val stepX = chartWidth / sliceSize

                        val (autoTop, autoBot) = computeAutoBounds()
                        val topPrice = if (!autoScale && manualTop.isFinite()) manualTop else autoTop
                        val botPrice = if (!autoScale && manualBottom.isFinite()) manualBottom else autoBot
                        val priceRange = (topPrice - botPrice).coerceAtLeast(1e-6)

                        fun priceToY(p: Double): Float =
                            if (logScale && topPrice > 0.0 && botPrice > 0.0 && p > 0.0) {
                                val topLn = ln(topPrice)
                                val botLn = ln(botPrice)
                                (((topLn - ln(p)) / (topLn - botLn)) * priceHeight).toFloat()
                            } else {
                                (((topPrice - p) / priceRange) * priceHeight).toFloat()
                            }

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

                        fun indexToX(globalIndex: Int): Float = (globalIndex - startIndex) * stepX + stepX / 2f

                        val barIdx = (startIndex + (offset.x / stepX).toInt()).coerceIn(0, curCandles.lastIndex)
                        val tappedPrice = yToPrice(offset.y)

                        if (activeTool == DrawingTool.NONE) {
                            // Hit-test existing drawings so user can select & drag them!
                            var hitId: String? = null
                            var hitHandle: DragHandle? = null
                            for (d in drawings.asReversed()) {
                                when (d) {
                                    is ChartDrawing.HorizontalLine -> {
                                        if (abs(priceToY(d.price) - offset.y) < 34f) {
                                            hitId = d.id
                                            hitHandle = DragHandle.BODY
                                            break
                                        }
                                    }
                                    is ChartDrawing.VerticalLine -> {
                                        if (abs(indexToX(d.barIndex) - offset.x) < 34f) {
                                            hitId = d.id
                                            hitHandle = DragHandle.BODY
                                            break
                                        }
                                    }
                                    is ChartDrawing.TrendLine -> {
                                        val x1 = indexToX(d.startIndex)
                                        val y1 = priceToY(d.startPrice)
                                        val x2 = indexToX(d.endIndex)
                                        val y2 = priceToY(d.endPrice)
                                        when {
                                            hypot(offset.x - x1, offset.y - y1) < 42f -> {
                                                hitId = d.id; hitHandle = DragHandle.START
                                            }
                                            hypot(offset.x - x2, offset.y - y2) < 42f -> {
                                                hitId = d.id; hitHandle = DragHandle.END
                                            }
                                        }
                                        if (hitId != null) break
                                    }
                                    is ChartDrawing.RectangleZone -> {
                                        val x1 = indexToX(d.startIndex)
                                        val y1 = priceToY(d.startPrice)
                                        val x2 = indexToX(d.endIndex)
                                        val y2 = priceToY(d.endPrice)
                                        if (offset.x in min(x1, x2)..max(x1, x2) && offset.y in min(y1, y2)..max(y1, y2)) {
                                            hitId = d.id; hitHandle = DragHandle.BODY; break
                                        }
                                    }
                                    is ChartDrawing.FibRetracement -> {
                                        val y1 = priceToY(d.startPrice)
                                        val y2 = priceToY(d.endPrice)
                                        if (offset.y in (min(y1, y2) - 20f)..(max(y1, y2) + 20f)) {
                                            hitId = d.id; hitHandle = DragHandle.BODY; break
                                        }
                                    }
                                    is ChartDrawing.PositionBox -> {
                                        val xStart = indexToX(d.startIndex)
                                        val boxWidth = (stepX * 14f).coerceAtLeast(80f)
                                        if (offset.x in (xStart - 20f)..(xStart + boxWidth + 20f)) {
                                            when {
                                                abs(priceToY(d.takeProfit) - offset.y) < 34f -> {
                                                    hitId = d.id; hitHandle = DragHandle.TP
                                                }
                                                abs(priceToY(d.stopLoss) - offset.y) < 34f -> {
                                                    hitId = d.id; hitHandle = DragHandle.SL
                                                }
                                                abs(priceToY(d.entryPrice) - offset.y) < 34f -> {
                                                    hitId = d.id; hitHandle = DragHandle.BODY
                                                }
                                            }
                                            if (hitId != null) break
                                        }
                                    }
                                }
                            }

                            if (hitId != null) {
                                onSelectDrawing(hitId)
                                activeDragHandle = hitHandle
                                crosshairX = null
                                onSelectCandle(null)
                            } else {
                                onSelectDrawing(null)
                                activeDragHandle = null
                                crosshairX = if (crosshairX != null && abs(crosshairX!! - offset.x) < 24f) {
                                    onSelectCandle(null)
                                    null
                                } else {
                                    offset.x
                                }
                            }
                            return@detectTapGestures
                        }

                        // Create new drawing
                        when (activeTool) {
                            DrawingTool.HORIZONTAL_LINE -> {
                                val line = ChartDrawing.HorizontalLine(price = tappedPrice)
                                onAddDrawing(line)
                                onSelectDrawing(line.id)
                                activeDragHandle = DragHandle.BODY
                            }
                            DrawingTool.VERTICAL_LINE -> {
                                val line = ChartDrawing.VerticalLine(barIndex = barIdx)
                                onAddDrawing(line)
                                onSelectDrawing(line.id)
                                activeDragHandle = DragHandle.BODY
                            }
                            DrawingTool.TREND_LINE, DrawingTool.RAY -> {
                                val start = pendingAnchor
                                if (start == null) {
                                    pendingAnchor = barIdx to tappedPrice
                                } else {
                                    val line = ChartDrawing.TrendLine(
                                        startIndex = start.first,
                                        startPrice = start.second,
                                        endIndex = barIdx,
                                        endPrice = tappedPrice,
                                        isRay = activeTool == DrawingTool.RAY,
                                    )
                                    onAddDrawing(line)
                                    onSelectDrawing(line.id)
                                    pendingAnchor = null
                                }
                            }
                            DrawingTool.RECTANGLE -> {
                                val start = pendingAnchor
                                if (start == null) {
                                    pendingAnchor = barIdx to tappedPrice
                                } else {
                                    val rect = ChartDrawing.RectangleZone(
                                        startIndex = start.first,
                                        startPrice = start.second,
                                        endIndex = barIdx,
                                        endPrice = tappedPrice,
                                    )
                                    onAddDrawing(rect)
                                    onSelectDrawing(rect.id)
                                    pendingAnchor = null
                                }
                            }
                            DrawingTool.FIB_RETRACEMENT -> {
                                val start = pendingAnchor
                                if (start == null) {
                                    pendingAnchor = barIdx to tappedPrice
                                } else {
                                    val fib = ChartDrawing.FibRetracement(
                                        startIndex = start.first,
                                        startPrice = start.second,
                                        endIndex = barIdx,
                                        endPrice = tappedPrice,
                                    )
                                    onAddDrawing(fib)
                                    onSelectDrawing(fib.id)
                                    pendingAnchor = null
                                }
                            }
                            DrawingTool.LONG_POSITION -> {
                                val risk = (topPrice - botPrice) * 0.08
                                val box = ChartDrawing.PositionBox(
                                    isLong = true,
                                    startIndex = barIdx,
                                    entryPrice = tappedPrice,
                                    takeProfit = tappedPrice + risk * 2.0,
                                    stopLoss = tappedPrice - risk,
                                )
                                onAddDrawing(box)
                                onSelectDrawing(box.id)
                                activeDragHandle = DragHandle.BODY
                            }
                            DrawingTool.SHORT_POSITION -> {
                                val risk = (topPrice - botPrice) * 0.08
                                val box = ChartDrawing.PositionBox(
                                    isLong = false,
                                    startIndex = barIdx,
                                    entryPrice = tappedPrice,
                                    takeProfit = tappedPrice - risk * 2.0,
                                    stopLoss = tappedPrice + risk,
                                )
                                onAddDrawing(box)
                                onSelectDrawing(box.id)
                                activeDragHandle = DragHandle.BODY
                            }
                            DrawingTool.NONE -> Unit
                        }
                    }
                )
            }
            .pointerInput(chartKey, autoScale, selectedDrawingId, drawings, activeDragHandle, indicators.showRsi14) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val curCandles = latestCandles
                    if (curCandles.isEmpty()) return@detectTransformGestures
                    crosshairX = null
                    onSelectCandle(null)

                    // Vertical zoom when dragging on the right price axis bar (TradingView style):
                    // Drag UP -> stretch candles taller | Drag DOWN -> compress candles
                    if (centroid.x >= size.width - 164f) {
                        if (autoScale) onDisableAutoScale()
                        if (!manualTop.isFinite() || !manualBottom.isFinite()) {
                            val (t, b) = computeAutoBounds()
                            manualTop = t
                            manualBottom = b
                        }
                        val mid = (manualTop + manualBottom) / 2.0
                        val half = ((manualTop - manualBottom) / 2.0).coerceAtLeast(1e-6)
                        val factor = exp((pan.y / 140f).toDouble()).coerceIn(0.75, 1.35)
                        val newHalf = (half * factor).coerceAtLeast(1e-6)
                        manualTop = mid + newHalf
                        manualBottom = mid - newHalf
                        return@detectTransformGestures
                    }

                    // If a drawing is selected and user drags (no pinch zoom), move the drawing!
                    val selId = selectedDrawingId
                    if (selId != null && zoom == 1f) {
                        val drawing = drawings.firstOrNull { it.id == selId }
                        if (drawing != null) {
                            val rsiHeight = if (indicators.showRsi14) size.height * 0.20f else 0f
                            val plotHeight = (size.height - 44f - rsiHeight).coerceAtLeast(1f)
                            val volumeHeight = if (settings.showVolume) plotHeight * 0.16f else 0f
                            val priceHeight = (plotHeight - volumeHeight).coerceAtLeast(1f)
                            val (autoTop, autoBot) = computeAutoBounds()
                            val topP = if (!autoScale && manualTop.isFinite()) manualTop else autoTop
                            val botP = if (!autoScale && manualBottom.isFinite()) manualBottom else autoBot
                            val dPrice = -(pan.y / priceHeight) * (topP - botP)
                            val pxPerBar = ((size.width - 152f) / visibleCount).coerceAtLeast(1f)
                            val dBars = (pan.x / pxPerBar).roundToInt()

                            val updated = when (drawing) {
                                is ChartDrawing.HorizontalLine -> drawing.copy(price = drawing.price + dPrice)
                                is ChartDrawing.VerticalLine -> drawing.copy(
                                    barIndex = (drawing.barIndex + dBars).coerceIn(0, curCandles.lastIndex)
                                )
                                is ChartDrawing.TrendLine -> when (activeDragHandle) {
                                    DragHandle.START -> drawing.copy(
                                        startIndex = (drawing.startIndex + dBars).coerceIn(0, curCandles.lastIndex),
                                        startPrice = drawing.startPrice + dPrice,
                                    )
                                    DragHandle.END -> drawing.copy(
                                        endIndex = (drawing.endIndex + dBars).coerceIn(0, curCandles.lastIndex),
                                        endPrice = drawing.endPrice + dPrice,
                                    )
                                    else -> drawing.copy(
                                        startIndex = (drawing.startIndex + dBars).coerceIn(0, curCandles.lastIndex),
                                        endIndex = (drawing.endIndex + dBars).coerceIn(0, curCandles.lastIndex),
                                        startPrice = drawing.startPrice + dPrice,
                                        endPrice = drawing.endPrice + dPrice,
                                    )
                                }
                                is ChartDrawing.RectangleZone -> drawing.copy(
                                    startIndex = (drawing.startIndex + dBars).coerceIn(0, curCandles.lastIndex),
                                    endIndex = (drawing.endIndex + dBars).coerceIn(0, curCandles.lastIndex),
                                    startPrice = drawing.startPrice + dPrice,
                                    endPrice = drawing.endPrice + dPrice,
                                )
                                is ChartDrawing.FibRetracement -> drawing.copy(
                                    startIndex = (drawing.startIndex + dBars).coerceIn(0, curCandles.lastIndex),
                                    endIndex = (drawing.endIndex + dBars).coerceIn(0, curCandles.lastIndex),
                                    startPrice = drawing.startPrice + dPrice,
                                    endPrice = drawing.endPrice + dPrice,
                                )
                                is ChartDrawing.PositionBox -> when (activeDragHandle) {
                                    DragHandle.TP -> drawing.copy(takeProfit = drawing.takeProfit + dPrice)
                                    DragHandle.SL -> drawing.copy(stopLoss = drawing.stopLoss + dPrice)
                                    else -> drawing.copy(
                                        startIndex = (drawing.startIndex + dBars).coerceIn(0, curCandles.lastIndex),
                                        entryPrice = drawing.entryPrice + dPrice,
                                        takeProfit = drawing.takeProfit + dPrice,
                                        stopLoss = drawing.stopLoss + dPrice,
                                    )
                                }
                            }
                            onUpdateDrawing(updated)
                            return@detectTransformGestures
                        }
                    }

                    // Normal chart pan & zoom
                    if (zoom != 1f) {
                        visibleCount = (visibleCount / zoom)
                            .coerceIn(15f, curCandles.size.toFloat().coerceAtLeast(15f))
                    }
                    val pxPerBar = (size.width / visibleCount).coerceAtLeast(1f)
                    val maxOffset = (curCandles.size - visibleCount).coerceAtLeast(0f)
                    scrollOffset = (scrollOffset + pan.x / pxPerBar).coerceIn(0f, maxOffset)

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
        if (displayCandles.isEmpty()) return@Canvas

        val priceAxisWidth = 152f
        val timeAxisHeight = 44f
        val rsiHeight = if (indicators.showRsi14) size.height * 0.20f else 0f
        val chartWidth = (size.width - priceAxisWidth).coerceAtLeast(1f)
        val plotHeight = (size.height - timeAxisHeight - rsiHeight).coerceAtLeast(1f)
        val volumeHeight = if (settings.showVolume) plotHeight * 0.16f else 0f
        val priceHeight = plotHeight - volumeHeight

        val count = visibleCount.roundToInt().coerceIn(1, displayCandles.size)
        val endIndex = (displayCandles.size - scrollOffset.roundToInt()).coerceIn(count, displayCandles.size)
        val startIndex = (endIndex - count).coerceAtLeast(0)
        val slice = displayCandles.subList(startIndex, endIndex)
        if (slice.isEmpty()) return@Canvas

        val (autoTop, autoBot) = computeAutoBounds()
        val topPrice = if (!autoScale && manualTop.isFinite()) manualTop else autoTop
        val bottomPrice = if (!autoScale && manualBottom.isFinite()) manualBottom else autoBot
        val priceRange = (topPrice - bottomPrice).coerceAtLeast(1e-6)

        var maxVolume = 0.0
        if (settings.showVolume) {
            for (c in slice) maxVolume = max(maxVolume, c.volume)
        }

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
            if (settings.showGrid) {
                drawLine(
                    color = palette.border.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(chartWidth, y),
                    strokeWidth = 1f,
                )
            }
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
        drawLine(palette.border, Offset(chartWidth, 0f), Offset(chartWidth, size.height - timeAxisHeight), 1.5f)
        drawLine(palette.border, Offset(0f, plotHeight), Offset(size.width, plotHeight), 1.5f)

        // 2. Price series (Candles / Heikin Ashi / Line / Area) & Volume
        val bodyWidth = (stepX * 0.68f).coerceAtLeast(2f)
        val labelEvery = max(1, slice.size / 4)

        if (settings.chartType == ChartType.LINE || settings.chartType == ChartType.AREA) {
            val linePath = Path()
            val areaPath = Path()
            slice.forEachIndexed { idx, candle ->
                val x = idx * stepX + stepX / 2f
                val y = priceToY(candle.close)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    areaPath.moveTo(x, priceHeight)
                    areaPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    areaPath.lineTo(x, y)
                }
                if (idx == slice.lastIndex) {
                    areaPath.lineTo(x, priceHeight)
                    areaPath.close()
                }
            }
            if (settings.chartType == ChartType.AREA) {
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.accent.copy(alpha = 0.35f), Color.Transparent),
                        startY = 0f,
                        endY = priceHeight,
                    )
                )
            }
            drawPath(path = linePath, color = palette.accent, style = Stroke(width = 3f))
        }

        slice.forEachIndexed { idx, candle ->
            val centerX = idx * stepX + stepX / 2f
            val color = if (candle.isUp) palette.bullish else palette.bearish

            if (settings.showVolume && maxVolume > 0.0) {
                val volH = ((candle.volume / maxVolume) * (volumeHeight * 0.85f)).toFloat()
                drawRect(
                    color = color.copy(alpha = 0.25f),
                    topLeft = Offset(centerX - bodyWidth / 2f, plotHeight - volH),
                    size = Size(bodyWidth, volH),
                )
            }

            if (settings.chartType == ChartType.CANDLES || settings.chartType == ChartType.HEIKIN_ASHI) {
                val highY = priceToY(candle.high)
                val lowY = priceToY(candle.low)
                drawLine(color, Offset(centerX, highY), Offset(centerX, lowY), (stepX * 0.12f).coerceIn(1.5f, 3f))

                val openY = priceToY(candle.open)
                val closeY = priceToY(candle.close)
                drawRect(
                    color = color,
                    topLeft = Offset(centerX - bodyWidth / 2f, min(openY, closeY)),
                    size = Size(bodyWidth, max(2f, abs(closeY - openY))),
                )
            }

            if (idx % labelEvery == 0 && centerX < chartWidth - 60f) {
                if (settings.showGrid) {
                    drawLine(palette.border.copy(alpha = 0.3f), Offset(centerX, 0f), Offset(centerX, plotHeight), 1f)
                }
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

        // 3. Overlays (EMA 20, EMA 50, Bollinger Bands)
        fun drawLineOverlay(series: List<Double?>, color: Color, width: Float = 2.4f) {
            if (series.isEmpty()) return
            val path = Path()
            var started = false
            for (idx in slice.indices) {
                val v = series.getOrNull(startIndex + idx) ?: continue
                val x = idx * stepX + stepX / 2f
                val y = priceToY(v)
                if (!started) {
                    path.moveTo(x, y); started = true
                } else {
                    path.lineTo(x, y)
                }
            }
            if (started) drawPath(path, color = color, style = Stroke(width = width))
        }
        if (indicators.showEma20) drawLineOverlay(ema20, Color(0xFFFFB74D))
        if (indicators.showEma50) drawLineOverlay(ema50, Color(0xFF4FC3F7))
        if (indicators.showBollinger) {
            drawLineOverlay(bollinger.map { it?.upper }, Color(0xFF29B6F6).copy(alpha = 0.7f), 1.8f)
            drawLineOverlay(bollinger.map { it?.middle }, Color(0xFFFF7043).copy(alpha = 0.7f), 1.5f)
            drawLineOverlay(bollinger.map { it?.lower }, Color(0xFF29B6F6).copy(alpha = 0.7f), 1.8f)
        }

        // 4. Price Alert Lines
        for (alert in alerts.filter { it.enabled }) {
            val y = priceToY(alert.targetPrice)
            if (y in 0f..priceHeight) {
                drawLine(
                    color = palette.warning,
                    start = Offset(0f, y),
                    end = Offset(chartWidth, y),
                    strokeWidth = 2f,
                    pathEffect = dashEffect,
                )
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText("ALERT ${formatPrice(alert.targetPrice)}", 8f, y - 6f, badgePaint)
                }
            }
        }

        // 5. User Drawings (with selection glow & draggable handles)
        for (drawing in drawings) {
            val isSelected = drawing.id == selectedDrawingId
            when (drawing) {
                is ChartDrawing.HorizontalLine -> {
                    val y = priceToY(drawing.price)
                    if (y in 0f..priceHeight) {
                        val lineColor = if (isSelected) Color(0xFFFFCA28) else palette.accent
                        drawLine(lineColor, Offset(0f, y), Offset(chartWidth, y), if (isSelected) 3.5f else 2.5f)
                        if (isSelected) {
                            drawCircle(lineColor, radius = 10f, center = Offset(chartWidth * 0.5f, y))
                        }
                        drawRect(lineColor, Offset(chartWidth + 2f, y - 16f), Size(priceAxisWidth - 4f, 32f))
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText(formatPrice(drawing.price), chartWidth + 10f, y + 8f, badgePaint)
                        }
                    }
                }
                is ChartDrawing.VerticalLine -> {
                    val x = indexToX(drawing.barIndex)
                    if (x in 0f..chartWidth) {
                        val lineColor = if (isSelected) Color(0xFFFFCA28) else palette.accent
                        drawLine(lineColor, Offset(x, 0f), Offset(x, plotHeight), if (isSelected) 3.5f else 2.2f)
                        if (isSelected) {
                            drawCircle(lineColor, radius = 9f, center = Offset(x, priceHeight * 0.5f))
                        }
                    }
                }
                is ChartDrawing.TrendLine -> {
                    val x1 = indexToX(drawing.startIndex)
                    val y1 = priceToY(drawing.startPrice)
                    val x2 = indexToX(drawing.endIndex)
                    val y2 = priceToY(drawing.endPrice)
                    val color = if (isSelected) Color.White else Color(0xFFFFCA28)
                    if (drawing.isRay && x2 != x1) {
                        val slope = (y2 - y1) / (x2 - x1)
                        val farX = if (x2 > x1) chartWidth else 0f
                        val farY = y1 + slope * (farX - x1)
                        drawLine(color, Offset(x1, y1), Offset(farX, farY), if (isSelected) 4f else 3f)
                    } else {
                        drawLine(color, Offset(x1, y1), Offset(x2, y2), if (isSelected) 4f else 3f)
                    }
                    drawCircle(color, radius = if (isSelected) 11f else 6f, center = Offset(x1, y1))
                    drawCircle(color, radius = if (isSelected) 11f else 6f, center = Offset(x2, y2))
                }
                is ChartDrawing.RectangleZone -> {
                    val x1 = indexToX(drawing.startIndex)
                    val y1 = priceToY(drawing.startPrice)
                    val x2 = indexToX(drawing.endIndex)
                    val y2 = priceToY(drawing.endPrice)
                    val rectColor = if (isSelected) Color(0xFFFFCA28) else palette.accent
                    drawRect(
                        color = rectColor.copy(alpha = 0.20f),
                        topLeft = Offset(min(x1, x2), min(y1, y2)),
                        size = Size(abs(x2 - x1).coerceAtLeast(8f), abs(y2 - y1).coerceAtLeast(8f)),
                    )
                    drawRect(
                        color = rectColor,
                        topLeft = Offset(min(x1, x2), min(y1, y2)),
                        size = Size(abs(x2 - x1).coerceAtLeast(8f), abs(y2 - y1).coerceAtLeast(8f)),
                        style = Stroke(width = if (isSelected) 3f else 2f),
                    )
                }
                is ChartDrawing.FibRetracement -> {
                    val xLeft = min(indexToX(drawing.startIndex), indexToX(drawing.endIndex)).coerceAtLeast(0f)
                    val xRight = max(indexToX(drawing.startIndex), indexToX(drawing.endIndex)).coerceAtMost(chartWidth)
                    val levels = listOf(0.0, 0.236, 0.382, 0.5, 0.618, 0.786, 1.0)
                    val diff = drawing.endPrice - drawing.startPrice
                    for (lvl in levels) {
                        val p = drawing.endPrice - diff * lvl
                        val y = priceToY(p)
                        if (y in 0f..priceHeight) {
                            val c = if (lvl == 0.5 || lvl == 0.618) Color(0xFFFFCA28) else palette.accent.copy(alpha = 0.8f)
                            drawLine(c, Offset(xLeft, y), Offset(xRight.coerceAtLeast(xLeft + 120f), y), 1.8f)
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawText(
                                    "${String.format("%.3f", lvl)} (${formatPrice(p)})",
                                    xLeft + 6f,
                                    y - 4f,
                                    badgePaint,
                                )
                            }
                        }
                    }
                }
                is ChartDrawing.PositionBox -> {
                    val xStart = indexToX(drawing.startIndex)
                    val boxWidth = (stepX * 14f).coerceAtLeast(80f)
                    val entryY = priceToY(drawing.entryPrice)
                    val tpY = priceToY(drawing.takeProfit)
                    val slY = priceToY(drawing.stopLoss)

                    drawRect(
                        color = palette.bullish.copy(alpha = if (isSelected) 0.32f else 0.22f),
                        topLeft = Offset(xStart, min(entryY, tpY)),
                        size = Size(boxWidth, abs(tpY - entryY)),
                    )
                    drawRect(
                        color = palette.bearish.copy(alpha = if (isSelected) 0.32f else 0.22f),
                        topLeft = Offset(xStart, min(entryY, slY)),
                        size = Size(boxWidth, abs(slY - entryY)),
                    )
                    drawLine(Color.White, Offset(xStart, entryY), Offset(xStart + boxWidth, entryY), 2.5f)
                    if (isSelected) {
                        drawCircle(palette.bullish, 9f, Offset(xStart + boxWidth / 2f, tpY))
                        drawCircle(Color.White, 9f, Offset(xStart + boxWidth / 2f, entryY))
                        drawCircle(palette.bearish, 9f, Offset(xStart + boxWidth / 2f, slY))
                    }
                    val risk = abs(drawing.entryPrice - drawing.stopLoss).coerceAtLeast(1e-6)
                    val rr = abs(drawing.takeProfit - drawing.entryPrice) / risk
                    drawIntoCanvas { canvas ->
                        val tag = "${if (drawing.isLong) "LONG" else "SHORT"} R:R ${String.format("%.1f", rr)}"
                        canvas.nativeCanvas.drawText(tag, xStart + 6f, entryY - 6f, badgePaint)
                    }
                }
            }
        }

        pendingAnchor?.let { (idx, price) ->
            drawCircle(Color(0xFFFFCA28), radius = 9f, center = Offset(indexToX(idx), priceToY(price)))
        }

        // 6. RSI 14 Sub-Pane
        if (indicators.showRsi14 && rsiHeight > 20f) {
            val rsiTop = plotHeight + 4f
            val rsiBot = plotHeight + rsiHeight - 4f
            fun rsiToY(v: Double): Float = rsiTop + ((100.0 - v) / 100.0 * (rsiBot - rsiTop)).toFloat()
            val y70 = rsiToY(70.0)
            val y30 = rsiToY(30.0)
            drawLine(palette.bearish.copy(alpha = 0.4f), Offset(0f, y70), Offset(chartWidth, y70), 1f, pathEffect = dashEffect)
            drawLine(palette.bullish.copy(alpha = 0.4f), Offset(0f, y30), Offset(chartWidth, y30), 1f, pathEffect = dashEffect)

            val rsiPath = Path()
            var started = false
            for (idx in slice.indices) {
                val v = rsi14.getOrNull(startIndex + idx) ?: continue
                val x = idx * stepX + stepX / 2f
                val y = rsiToY(v)
                if (!started) { rsiPath.moveTo(x, y); started = true } else rsiPath.lineTo(x, y)
            }
            if (started) drawPath(rsiPath, color = Color(0xFFBA68C8), style = Stroke(width = 2.2f))
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText("RSI 14", 8f, rsiTop + 22f, labelPaintRegular)
                canvas.nativeCanvas.drawText("70", chartWidth + 10f, y70 + 8f, labelPaintRegular)
                canvas.nativeCanvas.drawText("30", chartWidth + 10f, y30 + 8f, labelPaintRegular)
            }
        }

        // 7. Live price + countdown pill (always from the REAL latest candle)
        //    + secondary pill for the last visible closed candle when scrolled into the past
        if (settings.showLastPriceLine) {
            val liveCandle = displayCandles.last()
            val liveY = priceToY(liveCandle.close)
            val liveColor = if (liveCandle.isUp) palette.bullish else palette.bearish
            val isScrolledToPast = endIndex < displayCandles.size

            // Secondary pill when scrolled into the past (shows the last visible closed candle)
            if (isScrolledToPast) {
                val visibleLast = slice.last()
                val visY = priceToY(visibleLast.close)
                if (visY in 0f..priceHeight) {
                    drawLine(palette.textSecondary.copy(alpha = 0.55f), Offset(0f, visY), Offset(chartWidth, visY), 1.2f, pathEffect = dashEffect)
                    val visPillH = 44f
                    val visTop = (visY - visPillH / 2f).coerceIn(2f, (priceHeight - visPillH - 2f).coerceAtLeast(2f))
                    drawRoundRect(
                        color = palette.surfaceVariant,
                        topLeft = Offset(chartWidth + 4f, visTop),
                        size = Size(priceAxisWidth - 8f, visPillH),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawText(
                            formatPrice(visibleLast.close),
                            chartWidth + 12f,
                            visTop + 19f,
                            labelPaintBold,
                        )
                        canvas.nativeCanvas.drawText(
                            "Clôturée",
                            chartWidth + 12f,
                            visTop + 37f,
                            labelPaintRegular,
                        )
                    }
                }
            }

            // Primary Live Price + Countdown pill (clamped to top/bottom of axis if scrolled away)
            if (liveY in 0f..priceHeight) {
                drawLine(liveColor.copy(alpha = 0.8f), Offset(0f, liveY), Offset(chartWidth, liveY), 1.5f, pathEffect = dashEffect)
            }
            val pillH = 52f
            val pillTop = (liveY - pillH / 2f).coerceIn(2f, (priceHeight - pillH - 2f).coerceAtLeast(2f))
            drawRoundRect(
                color = liveColor,
                topLeft = Offset(chartWidth + 4f, pillTop),
                size = Size(priceAxisWidth - 8f, pillH),
                cornerRadius = CornerRadius(12f, 12f),
            )
            val remainingMs = (liveCandle.closeTime - System.currentTimeMillis()).coerceAtLeast(0L)
            val countdown = formatCountdown(remainingMs)
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText(
                    formatPrice(liveCandle.close),
                    chartWidth + 12f,
                    pillTop + 21f,
                    badgePaint,
                )
                canvas.nativeCanvas.drawText(
                    countdown,
                    chartWidth + 12f,
                    pillTop + 43f,
                    badgePaint,
                )
            }
        }

        // 8. Crosshair
        crosshairX?.let { cx ->
            val clampedIdx = (cx / stepX).toInt().coerceIn(0, slice.lastIndex)
            val selected = slice[clampedIdx]
            onSelectCandle(selected)
            val snapX = clampedIdx * stepX + stepX / 2f
            val snapY = priceToY(selected.close)
            drawLine(palette.textSecondary.copy(alpha = 0.8f), Offset(snapX, 0f), Offset(snapX, plotHeight), 1.2f, pathEffect = dashEffect)
            drawLine(palette.textSecondary.copy(alpha = 0.8f), Offset(0f, snapY), Offset(chartWidth, snapY), 1.2f, pathEffect = dashEffect)
        }
    }
}

private fun formatCountdown(remainingMs: Long): String {
    val totalSec = remainingMs / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format("%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

private fun formatPrice(price: Double): String {
    return when {
        price >= 1000.0 -> String.format("%.1f", price)
        price >= 1.0 -> String.format("%.2f", price)
        else -> String.format("%.5f", price)
    }
}
