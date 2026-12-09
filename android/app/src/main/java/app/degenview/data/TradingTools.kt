package app.degenview.data

import java.util.UUID
import kotlin.math.sqrt

enum class DrawingTool(val label: String) {
    NONE("Navigation"),
    HORIZONTAL_LINE("Ligne H"),
    VERTICAL_LINE("Ligne V"),
    TREND_LINE("Tendance"),
    RAY("Rayon"),
    RECTANGLE("Rectangle"),
    FIB_RETRACEMENT("Fibonacci"),
    LONG_POSITION("Long R:R"),
    SHORT_POSITION("Short R:R"),
}

sealed class ChartDrawing {
    abstract val id: String

    data class HorizontalLine(
        override val id: String = UUID.randomUUID().toString(),
        val price: Double,
    ) : ChartDrawing()

    data class VerticalLine(
        override val id: String = UUID.randomUUID().toString(),
        val barIndex: Int,
    ) : ChartDrawing()

    data class TrendLine(
        override val id: String = UUID.randomUUID().toString(),
        val startIndex: Int,
        val startPrice: Double,
        val endIndex: Int,
        val endPrice: Double,
        val isRay: Boolean = false,
    ) : ChartDrawing()

    data class RectangleZone(
        override val id: String = UUID.randomUUID().toString(),
        val startIndex: Int,
        val startPrice: Double,
        val endIndex: Int,
        val endPrice: Double,
    ) : ChartDrawing()

    data class FibRetracement(
        override val id: String = UUID.randomUUID().toString(),
        val startIndex: Int,
        val startPrice: Double,
        val endIndex: Int,
        val endPrice: Double,
    ) : ChartDrawing()

    data class PositionBox(
        override val id: String = UUID.randomUUID().toString(),
        val isLong: Boolean,
        val startIndex: Int,
        val entryPrice: Double,
        val takeProfit: Double,
        val stopLoss: Double,
    ) : ChartDrawing()
}

data class IndicatorSettings(
    val showEma20: Boolean = false,
    val showEma50: Boolean = false,
    val showBollinger: Boolean = false,
    val showRsi14: Boolean = false,
)

data class BollingerPoint(
    val upper: Double,
    val middle: Double,
    val lower: Double,
)

object TechnicalIndicators {
    fun heikinAshi(candles: List<Candle>): List<Candle> {
        if (candles.isEmpty()) return emptyList()
        val out = ArrayList<Candle>(candles.size)
        var prevOpen = (candles[0].open + candles[0].close) / 2.0
        var prevClose = (candles[0].open + candles[0].high + candles[0].low + candles[0].close) / 4.0
        for (i in candles.indices) {
            val c = candles[i]
            val haClose = (c.open + c.high + c.low + c.close) / 4.0
            val haOpen = if (i == 0) prevOpen else (prevOpen + prevClose) / 2.0
            val haHigh = maxOf(c.high, haOpen, haClose)
            val haLow = minOf(c.low, haOpen, haClose)
            out.add(c.copy(open = haOpen, high = haHigh, low = haLow, close = haClose))
            prevOpen = haOpen
            prevClose = haClose
        }
        return out
    }

    fun ema(candles: List<Candle>, period: Int): List<Double?> {
        if (candles.size < period || period <= 0) return List(candles.size) { null }
        val result = MutableList<Double?>(candles.size) { null }
        val k = 2.0 / (period + 1)
        var sum = 0.0
        for (i in 0 until period) sum += candles[i].close
        var prev = sum / period
        result[period - 1] = prev
        for (i in period until candles.size) {
            prev = candles[i].close * k + prev * (1.0 - k)
            result[i] = prev
        }
        return result
    }

    fun bollingerBands(candles: List<Candle>, period: Int = 20, mult: Double = 2.0): List<BollingerPoint?> {
        if (candles.size < period) return List(candles.size) { null }
        val out = MutableList<BollingerPoint?>(candles.size) { null }
        for (i in (period - 1) until candles.size) {
            var sum = 0.0
            for (j in (i - period + 1)..i) sum += candles[j].close
            val mean = sum / period
            var sq = 0.0
            for (j in (i - period + 1)..i) {
                val d = candles[j].close - mean
                sq += d * d
            }
            val std = sqrt(sq / period)
            out[i] = BollingerPoint(
                upper = mean + mult * std,
                middle = mean,
                lower = mean - mult * std,
            )
        }
        return out
    }

    fun rsi(candles: List<Candle>, period: Int = 14): List<Double?> {
        if (candles.size <= period) return List(candles.size) { null }
        val result = MutableList<Double?>(candles.size) { null }
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = candles[i].close - candles[i - 1].close
            if (diff >= 0) gainSum += diff else lossSum -= diff
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        result[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))

        for (i in (period + 1) until candles.size) {
            val diff = candles[i].close - candles[i - 1].close
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
            result[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return result
    }
}
