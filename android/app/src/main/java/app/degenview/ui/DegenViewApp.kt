package app.degenview.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.degenview.data.AppSettings
import app.degenview.data.AppTab
import app.degenview.data.ClosedTrade
import app.degenview.data.IndicatorSettings
import app.degenview.data.PaperPosition
import app.degenview.data.PriceAlert
import app.degenview.ui.chart.ChartScreen
import app.degenview.ui.chart.ChartViewModel
import app.degenview.ui.screens.AlertsScreen
import app.degenview.ui.screens.PineStudioScreen
import app.degenview.ui.screens.PortfolioScreen
import app.degenview.ui.screens.SettingsScreen
import app.degenview.ui.screens.WatchlistScreen
import app.degenview.ui.theme.DegenViewColors
import app.degenview.ui.theme.DegenViewTheme

@Composable
fun DegenViewApp(
    chartViewModel: ChartViewModel = viewModel(),
) {
    var currentTab by remember { mutableStateOf(AppTab.CHART) }
    var moreSubTab by remember { mutableStateOf("ALERTS") }
    var settings by remember { mutableStateOf(AppSettings()) }
    var indicators by remember { mutableStateOf(IndicatorSettings()) }

    val watchlist = remember {
        mutableStateListOf(
            "BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT",
            "XRPUSDT", "DOGEUSDT", "AVAXUSDT", "LINKUSDT", "PEPEUSDT",
        )
    }
    val alerts = remember { mutableStateListOf<PriceAlert>() }
    var balanceUsd by remember { mutableDoubleStateOf(10_000.0) }
    val openPositions = remember { mutableStateListOf<PaperPosition>() }
    val closedTrades = remember { mutableStateListOf<ClosedTrade>() }

    val chartState by chartViewModel.uiState.collectAsState()
    val currentPrice = chartState.candles.lastOrNull()?.close

    LaunchedEffect(settings.autoRefresh1s) {
        chartViewModel.setLiveRefreshEnabled(settings.autoRefresh1s)
    }

    fun openPaperOrder(isLong: Boolean, sizeUsd: Double) {
        val price = currentPrice ?: return
        openPositions.add(
            0,
            PaperPosition(
                symbol = chartState.symbol,
                isLong = isLong,
                entryPrice = price,
                sizeUsd = sizeUsd,
            )
        )
    }

    DegenViewTheme(darkTheme = settings.darkTheme) {
        Scaffold(
            containerColor = DegenViewColors.Background,
            bottomBar = {
                NavigationBar(containerColor = DegenViewColors.Surface) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Text(tab.icon, fontSize = 17.sp) },
                            label = { Text(tab.label, fontSize = 10.sp) },
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentTab) {
                    AppTab.WATCHLIST -> WatchlistScreen(
                        watchlist = watchlist,
                        currentSymbol = chartState.symbol,
                        onSelectSymbol = { symbol ->
                            chartViewModel.selectSymbol(symbol)
                            currentTab = AppTab.CHART
                        },
                        onAddSymbol = { symbol ->
                            if (symbol !in watchlist) watchlist.add(0, symbol)
                        },
                        onRemoveSymbol = { symbol ->
                            if (watchlist.size > 1) watchlist.remove(symbol)
                        },
                    )

                    AppTab.CHART -> ChartScreen(
                        viewModel = chartViewModel,
                        settings = settings,
                        alerts = alerts,
                        indicators = indicators,
                        onUpdateIndicators = { indicators = it },
                        onChangeChartType = { type -> settings = settings.copy(chartType = type) },
                        onToggleLive1s = { settings = settings.copy(autoRefresh1s = !settings.autoRefresh1s) },
                        onQuickPaperOrder = { isLong -> openPaperOrder(isLong, 1000.0) },
                    )

                    AppTab.PORTFOLIO -> PortfolioScreen(
                        balanceUsd = balanceUsd,
                        currentSymbol = chartState.symbol,
                        currentPrice = currentPrice,
                        openPositions = openPositions,
                        closedTrades = closedTrades,
                        onOpenOrder = { isLong, size -> openPaperOrder(isLong, size) },
                        onClosePosition = { id ->
                            val pos = openPositions.firstOrNull { it.id == id } ?: return@PortfolioScreen
                            val exit = if (pos.symbol == chartState.symbol && currentPrice != null) currentPrice else pos.entryPrice
                            val pnl = pos.unrealizedPnl(exit)
                            balanceUsd += pnl
                            openPositions.remove(pos)
                            closedTrades.add(
                                0,
                                ClosedTrade(
                                    symbol = pos.symbol,
                                    isLong = pos.isLong,
                                    entryPrice = pos.entryPrice,
                                    exitPrice = exit,
                                    pnlUsd = pnl,
                                )
                            )
                        },
                    )

                    AppTab.PINE -> PineStudioScreen(
                        onApplyPreset = { name ->
                            indicators = when {
                                name.contains("EMA", ignoreCase = true) -> indicators.copy(showEma20 = true, showEma50 = true)
                                name.contains("RSI", ignoreCase = true) -> indicators.copy(showRsi14 = true)
                                name.contains("Bollinger", ignoreCase = true) -> indicators.copy(showBollinger = true)
                                else -> indicators
                            }
                            currentTab = AppTab.CHART
                        }
                    )

                    AppTab.MORE -> Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DegenViewColors.Surface)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            listOf("ALERTS" to "🔔 Alertes", "SETTINGS" to "⚙ Paramètres").forEach { (key, label) ->
                                val active = moreSubTab == key
                                Text(
                                    text = label,
                                    color = if (active) DegenViewColors.TextPrimary else DegenViewColors.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
                                        .clickable { moreSubTab = key }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                        if (moreSubTab == "ALERTS") {
                            AlertsScreen(
                                currentSymbol = chartState.symbol,
                                currentPrice = currentPrice,
                                alerts = alerts,
                                onAddAlert = { alerts.add(0, it) },
                                onToggleAlert = { id ->
                                    val idx = alerts.indexOfFirst { it.id == id }
                                    if (idx >= 0) alerts[idx] = alerts[idx].copy(enabled = !alerts[idx].enabled)
                                },
                                onDeleteAlert = { id -> alerts.removeAll { it.id == id } },
                            )
                        } else {
                            SettingsScreen(
                                settings = settings,
                                usingRustNativeLib = chartState.usingRustNativeLib,
                                onUpdateSettings = { settings = it },
                            )
                        }
                    }
                }
            }
        }
    }
}
