package app.degenview.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.data.AppSettings
import app.degenview.data.Candle
import app.degenview.data.ChartDrawing
import app.degenview.data.ChartTimeframe
import app.degenview.data.ChartType
import app.degenview.data.DrawingTool
import app.degenview.data.IndicatorSettings
import app.degenview.data.PriceAlert
import app.degenview.ui.theme.DegenViewColors
import kotlinx.coroutines.delay

private enum class ActiveSheet { NONE, TIMEFRAME, TOOLS, INDICATORS }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChartScreen(
    viewModel: ChartViewModel,
    settings: AppSettings,
    alerts: List<PriceAlert>,
    indicators: IndicatorSettings,
    onUpdateIndicators: (IndicatorSettings) -> Unit,
    onChangeChartType: (ChartType) -> Unit,
    onToggleLive1s: () -> Unit,
    onQuickPaperOrder: (isLong: Boolean) -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    var inspectedCandle by remember(state.symbol, state.timeframe) { mutableStateOf<Candle?>(null) }
    var showSymbolDialog by remember { mutableStateOf(false) }
    var customSymbolInput by remember { mutableStateOf(state.symbol) }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }

    var autoScale by remember { mutableStateOf(true) }
    var logScale by remember { mutableStateOf(false) }
    var resetSignal by remember { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf(DrawingTool.NONE) }
    val drawings = remember(state.symbol) { mutableStateListOf<ChartDrawing>() }
    var selectedDrawingId by remember(state.symbol) { mutableStateOf<String?>(null) }

    var replayMode by remember { mutableStateOf(false) }
    var replayPlaying by remember { mutableStateOf(false) }
    var replayCount by remember(state.symbol, state.timeframe) { mutableIntStateOf(80) }

    LaunchedEffect(replayMode, replayPlaying, state.candles.size) {
        if (replayMode && replayPlaying) {
            while (replayMode && replayPlaying && replayCount < state.candles.size) {
                delay(650L)
                replayCount = (replayCount + 1).coerceAtMost(state.candles.size)
            }
            replayPlaying = false
        }
    }

    val displayedCandles = remember(state.candles, replayMode, replayCount) {
        if (replayMode && state.candles.size > 20) {
            state.candles.take(replayCount.coerceIn(20, state.candles.size))
        } else {
            state.candles
        }
    }

    val activeCandle = inspectedCandle ?: displayedCandles.lastOrNull()
    val symbolAlerts = remember(alerts, state.symbol) { alerts.filter { it.symbol == state.symbol } }

    // Symbol Search Dialog
    if (showSymbolDialog) {
        AlertDialog(
            onDismissRequest = { showSymbolDialog = false },
            title = { Text("Changer de paire (Binance)") },
            text = {
                OutlinedTextField(
                    value = customSymbolInput,
                    onValueChange = { customSymbolInput = it.uppercase() },
                    singleLine = true,
                    placeholder = { Text("ex: BTCUSDT, ETHUSDT, PEPEUSDT") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = customSymbolInput.trim().uppercase()
                        if (cleaned.isNotEmpty()) viewModel.selectSymbol(cleaned)
                        showSymbolDialog = false
                    }
                ) { Text("Charger") }
            },
            dismissButton = {
                TextButton(onClick = { showSymbolDialog = false }) { Text("Annuler") }
            }
        )
    }

    // Bottom Sheets (Timeframe / Trading Tools / Indicators & Chart Type)
    if (activeSheet != ActiveSheet.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = ActiveSheet.NONE },
            containerColor = DegenViewColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (activeSheet) {
                    ActiveSheet.TIMEFRAME -> {
                        Text(
                            text = "Intervalle de temps",
                            color = DegenViewColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ChartTimeframe.entries.forEach { tf ->
                                SheetChip(
                                    label = tf.label,
                                    active = tf == state.timeframe,
                                    onClick = {
                                        viewModel.selectTimeframe(tf)
                                        activeSheet = ActiveSheet.NONE
                                    },
                                )
                            }
                        }
                    }

                    ActiveSheet.TOOLS -> {
                        Text(
                            text = "Outils de dessin & trading",
                            color = DegenViewColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DrawingTool.entries.forEach { tool ->
                                SheetChip(
                                    label = "${tool.icon} ${tool.label}",
                                    active = activeTool == tool,
                                    onClick = {
                                        activeTool = tool
                                        if (tool != DrawingTool.NONE) selectedDrawingId = null
                                        activeSheet = ActiveSheet.NONE
                                    },
                                )
                            }
                        }
                        if (drawings.isNotEmpty()) {
                            Text(
                                text = "🗑 Supprimer tous les tracés (${drawings.size})",
                                color = DegenViewColors.Bearish,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DegenViewColors.SurfaceVariant)
                                    .clickable {
                                        drawings.clear()
                                        selectedDrawingId = null
                                        activeSheet = ActiveSheet.NONE
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }

                    ActiveSheet.INDICATORS -> {
                        Text(
                            text = "Type de graphique",
                            color = DegenViewColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ChartType.entries.forEach { ct ->
                                SheetChip(
                                    label = ct.label,
                                    active = settings.chartType == ct,
                                    onClick = { onChangeChartType(ct) },
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Indicateurs techniques",
                            color = DegenViewColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SheetChip("EMA 20", indicators.showEma20) {
                                onUpdateIndicators(indicators.copy(showEma20 = !indicators.showEma20))
                            }
                            SheetChip("EMA 50", indicators.showEma50) {
                                onUpdateIndicators(indicators.copy(showEma50 = !indicators.showEma50))
                            }
                            SheetChip("Bollinger (20)", indicators.showBollinger) {
                                onUpdateIndicators(indicators.copy(showBollinger = !indicators.showBollinger))
                            }
                            SheetChip("RSI 14", indicators.showRsi14) {
                                onUpdateIndicators(indicators.copy(showRsi14 = !indicators.showRsi14))
                            }
                        }
                    }

                    ActiveSheet.NONE -> Unit
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
    ) {
        // 1. Compact Top Bar: Price + % + LIVE 1s + BUY/SELL + AUTO/LOG/Replay/Reset
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DegenViewColors.Surface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (activeCandle != null) {
                    val priceColor = if (activeCandle.isUp) DegenViewColors.Bullish else DegenViewColors.Bearish
                    val pct = if (activeCandle.open != 0.0) {
                        ((activeCandle.close - activeCandle.open) / activeCandle.open) * 100.0
                    } else 0.0
                    Text(
                        text = formatHeaderPrice(activeCandle.close),
                        color = priceColor,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = String.format("%+.2f%%", pct),
                        color = priceColor,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Text(
                    text = if (settings.autoRefresh1s) "● 1s" else "PAUSE",
                    color = if (settings.autoRefresh1s) DegenViewColors.Bullish else DegenViewColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(DegenViewColors.SurfaceVariant)
                        .clickable { onToggleLive1s() }
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ToolChip("AUTO", autoScale) { autoScale = !autoScale }
                ToolChip("LOG", logScale) { logScale = !logScale }
                ToolChip("⏪", replayMode) {
                    replayMode = !replayMode
                    replayPlaying = false
                    if (replayMode) replayCount = (state.candles.size / 2).coerceAtLeast(25)
                }
                ToolChip("⟲", false) {
                    autoScale = true
                    resetSignal++
                }
            }
        }

        // 2. Compact OHLC + Quick BUY/SELL
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DegenViewColors.Background)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (activeCandle != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OhlcTag("O", activeCandle.open)
                    OhlcTag("H", activeCandle.high)
                    OhlcTag("L", activeCandle.low)
                    OhlcTag("C", activeCandle.close)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "BUY",
                    color = DegenViewColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(DegenViewColors.Bullish)
                        .clickable { onQuickPaperOrder(true) }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Text(
                    text = "SELL",
                    color = DegenViewColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(DegenViewColors.Bearish)
                        .clickable { onQuickPaperOrder(false) }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }

        // 3. Bar Replay Controls (when active)
        if (replayMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DegenViewColors.SurfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Bar Replay (${displayedCandles.size}/${state.candles.size})",
                    color = DegenViewColors.Warning,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolChip("⏮", false) { replayCount = (replayCount - 10).coerceAtLeast(20) }
                    ToolChip(if (replayPlaying) "⏸" else "▶", replayPlaying) { replayPlaying = !replayPlaying }
                    ToolChip("⏭", false) { replayCount = (replayCount + 1).coerceAtMost(state.candles.size) }
                }
            }
        }

        // 4. Full-height Chart Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            CandlestickCanvas(
                chartKey = "${state.symbol}_${state.timeframe}",
                candles = displayedCandles,
                timeframe = state.timeframe,
                settings = settings,
                autoScale = autoScale,
                logScale = logScale,
                resetSignal = resetSignal,
                activeTool = activeTool,
                drawings = drawings,
                selectedDrawingId = selectedDrawingId,
                alerts = symbolAlerts,
                indicators = indicators,
                computePriceMarks = viewModel::computePriceMarks,
                onAddDrawing = { drawing ->
                    drawings.add(drawing)
                    if (activeTool != DrawingTool.HORIZONTAL_LINE) {
                        activeTool = DrawingTool.NONE
                    }
                },
                onUpdateDrawing = { updated ->
                    val idx = drawings.indexOfFirst { it.id == updated.id }
                    if (idx >= 0) drawings[idx] = updated
                },
                onSelectDrawing = { selectedDrawingId = it },
                onSelectCandle = { inspectedCandle = it },
                onDisableAutoScale = { autoScale = false },
                modifier = Modifier.fillMaxSize(),
            )

            if (selectedDrawingId != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DegenViewColors.Surface.copy(alpha = 0.92f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Glisser pour déplacer", color = DegenViewColors.TextSecondary, fontSize = 11.sp)
                    Text(
                        text = "🗑 Supprimer",
                        color = DegenViewColors.Bearish,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            drawings.removeAll { it.id == selectedDrawingId }
                            selectedDrawingId = null
                        },
                    )
                    Text(
                        text = "✓ OK",
                        color = DegenViewColors.Bullish,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { selectedDrawingId = null },
                    )
                }
            }

            if (state.isLoading && displayedCandles.isEmpty()) {
                CircularProgressIndicator(
                    color = DegenViewColors.Accent,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            state.error?.let { errorMsg ->
                Text(
                    text = errorMsg,
                    color = DegenViewColors.Bearish,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DegenViewColors.Surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        Spacer(Modifier.fillMaxWidth().height(1.dp).background(DegenViewColors.Border))

        // 5. TradingView-style Bottom Control Bar:
        //    Bottom-left: Pair + Timeframe | Bottom-right: Drawing Tools Sheet + Indicators Sheet
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DegenViewColors.Surface)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.symbol,
                    color = DegenViewColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(DegenViewColors.SurfaceVariant)
                        .clickable {
                            customSymbolInput = state.symbol
                            showSymbolDialog = true
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                Text(
                    text = "${state.timeframe.label} ▾",
                    color = DegenViewColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(DegenViewColors.SurfaceVariant)
                        .clickable { activeSheet = ActiveSheet.TIMEFRAME }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolChip(
                    label = if (activeTool == DrawingTool.NONE) "✎ Outils" else "${activeTool.icon} ${activeTool.label}",
                    active = activeTool != DrawingTool.NONE,
                    onClick = { activeSheet = ActiveSheet.TOOLS },
                )
                ToolChip(
                    label = "fx",
                    active = indicators.showEma20 || indicators.showEma50 || indicators.showBollinger || indicators.showRsi14,
                    onClick = { activeSheet = ActiveSheet.INDICATORS },
                )
            }
        }
    }
}

@Composable
private fun SheetChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = if (active) DegenViewColors.TextPrimary else DegenViewColors.TextSecondary,
        fontSize = 13.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun ToolChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = if (active) DegenViewColors.TextPrimary else DegenViewColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

@Composable
private fun OhlcTag(label: String, value: Double) {
    Row {
        Text(
            text = "$label ",
            color = DegenViewColors.TextSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            text = formatHeaderPrice(value),
            color = DegenViewColors.TextPrimary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
}

private fun formatHeaderPrice(price: Double): String {
    return when {
        price >= 1000.0 -> String.format("%.2f", price)
        price >= 1.0 -> String.format("%.4f", price)
        else -> String.format("%.6f", price)
    }
}
