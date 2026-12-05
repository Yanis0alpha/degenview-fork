package app.degenview.data

data class Candle(
    val openTime: Long,
    val closeTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
) {
    val isUp: Boolean get() = close >= open
}

data class PriceMark(
    val value: Double,
    val bold: Boolean,
)

enum class ChartTimeframe(val label: String, val binanceInterval: String) {
    M1("1m", "1m"),
    M5("5m", "5m"),
    M15("15m", "15m"),
    H1("1h", "1h"),
    H4("4h", "4h"),
    D1("1D", "1d"),
}

data class ChartUiState(
    val sourceSlug: String = "BINANCE",
    val symbol: String = "BTCUSDT",
    val timeframe: ChartTimeframe = ChartTimeframe.H1,
    val candles: List<Candle> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val usingRustNativeLib: Boolean = false,
)
