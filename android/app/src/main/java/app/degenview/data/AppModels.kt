package app.degenview.data

enum class AppTab(val label: String, val icon: String) {
    WATCHLIST("Marchés", "★"),
    CHART("Graphique", "📊"),
    ALERTS("Alertes", "🔔"),
    SETTINGS("Paramètres", "⚙"),
}

enum class ChartType(val label: String) {
    CANDLES("Bougies"),
    HEIKIN_ASHI("Heikin Ashi"),
    LINE("Ligne"),
    AREA("Aire"),
}

data class PriceAlert(
    val id: String,
    val symbol: String,
    val targetPrice: Double,
    val above: Boolean,
    val enabled: Boolean = true,
)

data class AppSettings(
    val darkTheme: Boolean = true,
    val showGrid: Boolean = true,
    val showVolume: Boolean = true,
    val showLastPriceLine: Boolean = true,
    val chartType: ChartType = ChartType.CANDLES,
)
