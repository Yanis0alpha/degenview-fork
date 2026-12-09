package app.degenview.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import app.degenview.data.WatchlistGroup
import app.degenview.ui.chart.ChartScreen
import app.degenview.ui.chart.ChartViewModel
import app.degenview.ui.screens.AlertsScreen
import app.degenview.ui.screens.PineStudioScreen
import app.degenview.ui.screens.PortfolioScreen
import app.degenview.ui.screens.SettingsScreen
import app.degenview.ui.screens.WatchlistScreen
import app.degenview.ui.theme.DegenViewColors
import app.degenview.ui.theme.DegenViewTheme

private fun tabIcon(tab: AppTab): ImageVector = when (tab) {
    AppTab.WATCHLIST -> Icons.Rounded.Star
    AppTab.CHART -> Icons.Rounded.CandlestickChart
    AppTab.PORTFOLIO -> Icons.Rounded.AccountBalanceWallet
    AppTab.PINE -> Icons.Rounded.Code
    AppTab.MORE -> Icons.Rounded.Tune
}

@Composable
fun DegenViewApp(
    chartViewModel: ChartViewModel = viewModel(),
) {
    var currentTab by remember { mutableStateOf(AppTab.CHART) }
    var uiHidden by remember { mutableStateOf(false) }
    var moreSubTab by remember { mutableStateOf("ALERTS") }
    var settings by remember { mutableStateOf(AppSettings()) }
    var indicators by remember { mutableStateOf(IndicatorSettings()) }

    val watchlists = remember {
        mutableStateListOf(
            WatchlistGroup(
                name = "Crypto",
                symbols = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT"),
            ),
            WatchlistGroup(
                name = "Altcoins",
                symbols = listOf("DOGEUSDT", "AVAXUSDT", "LINKUSDT", "PEPEUSDT"),
            ),
        )
    }
    var selectedWatchlistId by remember { mutableStateOf(watchlists.first().id) }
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DegenViewColors.Background)
        ) {
            // Main Content (Chart is edge-to-edge full screen; other tabs have top/bottom safe padding)
            when (currentTab) {
                AppTab.CHART -> ChartScreen(
                    viewModel = chartViewModel,
                    settings = settings,
                    alerts = alerts,
                    indicators = indicators,
                    onUpdateIndicators = { indicators = it },
                    onChangeChartType = { type -> settings = settings.copy(chartType = type) },
                    onToggleLive1s = { settings = settings.copy(autoRefresh1s = !settings.autoRefresh1s) },
                    onQuickPaperOrder = { isLong -> openPaperOrder(isLong, 1000.0) },
                    uiHidden = uiHidden,
                    onToggleUiHidden = { uiHidden = !uiHidden },
                    floatingNavBar = {
                        FloatingNavBar(
                            currentTab = currentTab,
                            connectedToTop = true,
                            onSelectTab = { tab ->
                                currentTab = tab
                                uiHidden = false
                            },
                        )
                    },
                )

                AppTab.WATCHLIST -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(bottom = 80.dp)
                ) {
                    WatchlistScreen(
                        watchlists = watchlists,
                        selectedListId = selectedWatchlistId,
                        currentSymbol = chartState.symbol,
                        onSelectList = { selectedWatchlistId = it },
                        onCreateList = { name ->
                            val created = WatchlistGroup(name = name, symbols = listOf("BTCUSDT"))
                            watchlists.add(created)
                            selectedWatchlistId = created.id
                        },
                        onSelectSymbol = { symbol ->
                            chartViewModel.selectSymbol(symbol)
                            currentTab = AppTab.CHART
                        },
                        onAddSymbol = { symbol ->
                            val idx = watchlists.indexOfFirst { it.id == selectedWatchlistId }
                            if (idx >= 0 && symbol !in watchlists[idx].symbols) {
                                watchlists[idx] = watchlists[idx].copy(
                                    symbols = listOf(symbol) + watchlists[idx].symbols
                                )
                            }
                        },
                        onRemoveSymbol = { symbol ->
                            val idx = watchlists.indexOfFirst { it.id == selectedWatchlistId }
                            if (idx >= 0) {
                                watchlists[idx] = watchlists[idx].copy(
                                    symbols = watchlists[idx].symbols.filterNot { it == symbol }
                                )
                            }
                        },
                    )
                }

                AppTab.PORTFOLIO -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(bottom = 80.dp)
                ) {
                    PortfolioScreen(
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
                }

                AppTab.PINE -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(bottom = 80.dp)
                ) {
                    PineStudioScreen(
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
                }

                AppTab.MORE -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(bottom = 80.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DegenViewColors.Surface)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MoreSubTabChip(
                            icon = Icons.Rounded.Notifications,
                            label = "Alertes",
                            active = moreSubTab == "ALERTS",
                            onClick = { moreSubTab = "ALERTS" },
                        )
                        MoreSubTabChip(
                            icon = Icons.Rounded.Settings,
                            label = "Paramètres",
                            active = moreSubTab == "SETTINGS",
                            onClick = { moreSubTab = "SETTINGS" },
                        )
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

            // Reappear FAB when UI is hidden on Chart tab; standalone FloatingNavBar on non-Chart tabs
            if (currentTab == AppTab.CHART && uiHidden) {
                FloatingActionButton(
                    onClick = { uiHidden = false },
                    containerColor = DegenViewColors.Accent,
                    contentColor = DegenViewColors.OnAccent,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = "Afficher l'interface",
                    )
                }
            } else if (currentTab != AppTab.CHART) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .fillMaxWidth()
                ) {
                    FloatingNavBar(
                        currentTab = currentTab,
                        connectedToTop = false,
                        onSelectTab = { tab ->
                            currentTab = tab
                            uiHidden = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingNavBar(
    currentTab: AppTab,
    connectedToTop: Boolean,
    onSelectTab: (AppTab) -> Unit,
) {
    val navShape = if (connectedToTop) {
        RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 26.dp, bottomEnd = 26.dp)
    } else {
        RoundedCornerShape(26.dp)
    }
    Surface(
        shape = navShape,
        color = DegenViewColors.Surface.copy(alpha = 0.94f),
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val pillColor by animateColorAsState(
                    targetValue = if (selected) DegenViewColors.AccentContainer else Color.Transparent,
                    label = "navPill",
                )
                val iconColor by animateColorAsState(
                    targetValue = if (selected) DegenViewColors.OnAccentContainer else DegenViewColors.TextSecondary,
                    label = "navIcon",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) DegenViewColors.TextPrimary else DegenViewColors.TextSecondary,
                    label = "navLabel",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(pillColor)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tabIcon(tab),
                            contentDescription = tab.label,
                            tint = iconColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = tab.label,
                        color = labelColor,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreSubTabChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Color.White else DegenViewColors.TextSecondary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            color = if (active) Color.White else DegenViewColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
