package app.degenview.data

import java.util.UUID

enum class AppTab(val label: String) {
    WATCHLIST("Marchés"),
    CHART("Graphique"),
    PORTFOLIO("Portfolio"),
    PINE("Pine"),
    SETTINGS("Paramètres"),
}

enum class ChartType(val label: String) {
    CANDLES("Bougies"),
    HEIKIN_ASHI("Heikin Ashi"),
    LINE("Ligne"),
    AREA("Aire"),
}

data class PriceAlert(
    val id: String = UUID.randomUUID().toString(),
    val symbol: String,
    val targetPrice: Double,
    val above: Boolean,
    val enabled: Boolean = true,
)

data class WatchlistGroup(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val symbols: List<String>,
)

data class PaperPosition(
    val id: String = UUID.randomUUID().toString(),
    val symbol: String,
    val isLong: Boolean,
    val entryPrice: Double,
    val sizeUsd: Double,
    val openedAtMs: Long = System.currentTimeMillis(),
) {
    fun unrealizedPnl(currentPrice: Double): Double {
        if (entryPrice <= 0.0) return 0.0
        val pct = (currentPrice - entryPrice) / entryPrice
        return sizeUsd * (if (isLong) pct else -pct)
    }
}

data class ClosedTrade(
    val id: String = UUID.randomUUID().toString(),
    val symbol: String,
    val isLong: Boolean,
    val entryPrice: Double,
    val exitPrice: Double,
    val pnlUsd: Double,
)

data class PineScriptItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val code: String,
)

data class AppSettings(
    val darkTheme: Boolean = true,
    val autoRefresh1s: Boolean = true,
    val showGrid: Boolean = true,
    val showVolume: Boolean = true,
    val showLastPriceLine: Boolean = true,
    val chartType: ChartType = ChartType.CANDLES,
    val uiOpacity: Float = 0.85f,
)
