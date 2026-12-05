package app.degenview.data

enum class DrawingTool(val label: String, val icon: String) {
    NONE("Nav", "✋"),
    HORIZONTAL_LINE("Ligne H", "─"),
    TREND_LINE("Tendance", "╱"),
    LONG_POSITION("Long", "▲"),
    SHORT_POSITION("Short", "▼"),
}

sealed class ChartDrawing {
    data class HorizontalLine(val price: Double) : ChartDrawing()
    data class TrendLine(
        val startIndex: Int,
        val startPrice: Double,
        val endIndex: Int,
        val endPrice: Double,
    ) : ChartDrawing()

    data class PositionBox(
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
    val showRsi14: Boolean = false,
)

object TechnicalIndicators {
    fun ema(candles: List<Candle>, period: Int): List<Double?> {
        if (candles.size < period || period <= 0) return List(candles.size) { null }
        val result = MutableList<Double?>(candles.size) { null }
        val k = 2.0 / (period + 1)
        var sum = 0.0
        for (i in 0 until period) {
            sum += candles[i].close
        }
        var prev = sum / period
        result[period - 1] = prev
        for (i in period until candles.size) {
            prev = candles[i].close * k + prev * (1.0 - k)
            result[i] = prev
        }
        return result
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
