package app.degenview.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.degenview.data.AppSettings
import app.degenview.data.AppTab
import app.degenview.data.PriceAlert
import app.degenview.ui.chart.ChartScreen
import app.degenview.ui.chart.ChartViewModel
import app.degenview.ui.screens.AlertsScreen
import app.degenview.ui.screens.SettingsScreen
import app.degenview.ui.screens.WatchlistScreen
import app.degenview.ui.theme.DegenViewColors
import app.degenview.ui.theme.DegenViewTheme

@Composable
fun DegenViewApp(
    chartViewModel: ChartViewModel = viewModel(),
) {
    var currentTab by remember { mutableStateOf(AppTab.CHART) }
    var settings by remember { mutableStateOf(AppSettings()) }
    val watchlist = remember {
        mutableStateListOf(
            "BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT",
            "XRPUSDT", "DOGEUSDT", "AVAXUSDT", "LINKUSDT", "PEPEUSDT",
        )
    }
    val alerts = remember { mutableStateListOf<PriceAlert>() }
    val chartState by chartViewModel.uiState.collectAsState()

    DegenViewTheme(darkTheme = settings.darkTheme) {
        Scaffold(
            containerColor = DegenViewColors.Background,
            bottomBar = {
                NavigationBar(
                    containerColor = DegenViewColors.Surface,
                ) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Text(tab.icon, fontSize = 18.sp) },
                            label = { Text(tab.label, fontSize = 11.sp) },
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
                        onChangeChartType = { type -> settings = settings.copy(chartType = type) },
                    )

                    AppTab.ALERTS -> AlertsScreen(
                        currentSymbol = chartState.symbol,
                        currentPrice = chartState.candles.lastOrNull()?.close,
                        alerts = alerts,
                        onAddAlert = { alerts.add(0, it) },
                        onToggleAlert = { id ->
                            val idx = alerts.indexOfFirst { it.id == id }
                            if (idx >= 0) alerts[idx] = alerts[idx].copy(enabled = !alerts[idx].enabled)
                        },
                        onDeleteAlert = { id -> alerts.removeAll { it.id == id } },
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        usingRustNativeLib = chartState.usingRustNativeLib,
                        onUpdateSettings = { settings = it },
                    )
                }
            }
        }
    }
}
