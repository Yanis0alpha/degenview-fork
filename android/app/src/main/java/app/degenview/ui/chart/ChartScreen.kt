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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StackedLineChart
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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

private fun toolIcon(tool: DrawingTool): ImageVector = when (tool) {
    DrawingTool.NONE -> Icons.Rounded.PanTool
    DrawingTool.HORIZONTAL_LINE -> Icons.Rounded.HorizontalRule
    DrawingTool.VERTICAL_LINE -> Icons.Rounded.MoreVert
    DrawingTool.TREND_LINE -> Icons.Rounded.Timeline
    DrawingTool.RAY -> Icons.Rounded.TrendingUp
    DrawingTool.RECTANGLE -> Icons.Rounded.CropSquare
    DrawingTool.FIB_RETRACEMENT -> Icons.Rounded.StackedLineChart
    DrawingTool.LONG_POSITION -> Icons.Rounded.ArrowUpward
    DrawingTool.SHORT_POSITION -> Icons.Rounded.ArrowDownward
}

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

    if (activeSheet != ActiveSheet.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = ActiveSheet.NONE },
            containerColor = DegenViewColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp),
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
                                SheetIconChip(
                                    icon = toolIcon(tool),
                                    label = tool.label,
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
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DegenViewColors.SurfaceVariant)
                                    .clickable {
                                        drawings.clear()
                                        selectedDrawingId = null
                                        activeSheet = ActiveSheet.NONE
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = DegenViewColors.Bearish, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Supprimer tous les tracés (${drawings.size})",
                                    color = DegenViewColors.Bearish,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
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

    // Full-screen Chart Container with Floating Header & Floating Tools Bar
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
    ) {
        // 1. Full-screen Chart Canvas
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
                if (activeTool != DrawingTool.HORIZONTAL_LINE && activeTool != DrawingTool.VERTICAL_LINE) {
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

        // 2. Floating Top Header (Price + % + OHLC + AUTO + LOG + Reset, NO Replay)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = DegenViewColors.Surface.copy(alpha = 0.88f),
                shadowElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DegenViewColors.SurfaceVariant)
                                    .clickable { onToggleLive1s() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (settings.autoRefresh1s) DegenViewColors.Bullish else DegenViewColors.TextSecondary)
                                )
                                Text(
                                    text = if (settings.autoRefresh1s) "1s" else "PAUSE",
                                    color = DegenViewColors.TextPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            FloatingChip("AUTO", autoScale) { autoScale = !autoScale }
                            FloatingChip("LOG", logScale) { logScale = !logScale }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DegenViewColors.SurfaceVariant)
                                    .clickable {
                                        autoScale = true
                                        resetSignal++
                                    }
                                    .padding(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Réinitialiser",
                                    tint = DegenViewColors.TextPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(DegenViewColors.Bullish)
                                    .clickable { onQuickPaperOrder(true) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                            Text(
                                text = "SELL",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(DegenViewColors.Bearish)
                                    .clickable { onQuickPaperOrder(false) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            // Floating Selected Drawing Actions
            if (selectedDrawingId != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DegenViewColors.Surface.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Glisser pour déplacer", color = DegenViewColors.TextSecondary, fontSize = 11.sp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable {
                                drawings.removeAll { it.id == selectedDrawingId }
                                selectedDrawingId = null
                            },
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = DegenViewColors.Bearish, modifier = Modifier.size(15.dp))
                            Text("Supprimer", color = DegenViewColors.Bearish, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable { selectedDrawingId = null },
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = DegenViewColors.Bullish, modifier = Modifier.size(15.dp))
                            Text("OK", color = DegenViewColors.Bullish, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Loading & Error Overlays
        if (state.isLoading && displayedCandles.isEmpty()) {
            CircularProgressIndicator(
                color = DegenViewColors.Accent,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        state.error?.let { errorMsg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = DegenViewColors.Surface.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
            ) {
                Text(
                    text = errorMsg,
                    color = DegenViewColors.Bearish,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        // 3. Floating Bottom Tools Bar (sits right ABOVE the Material 3 Expressive Nav Bar)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Floating Bar Replay Controller (when Replay is active)
            if (replayMode) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DegenViewColors.Surface.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.FastRewind, contentDescription = null, tint = DegenViewColors.Warning, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Replay ${displayedCandles.size}/${state.candles.size}",
                                color = DegenViewColors.Warning,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconPillButton(Icons.Rounded.SkipPrevious, false) {
                                replayCount = (replayCount - 10).coerceAtLeast(20)
                            }
                            IconPillButton(if (replayPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, replayPlaying) {
                                replayPlaying = !replayPlaying
                            }
                            IconPillButton(Icons.Rounded.SkipNext, false) {
                                replayCount = (replayCount + 1).coerceAtMost(state.candles.size)
                            }
                        }
                    }
                }
            }

            // Main Floating Chart Tools Bar
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = DegenViewColors.Surface.copy(alpha = 0.92f),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Bottom-Left: Pair + Timeframe
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.symbol,
                            color = DegenViewColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(DegenViewColors.SurfaceVariant)
                                .clickable {
                                    customSymbolInput = state.symbol
                                    showSymbolDialog = true
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(DegenViewColors.SurfaceVariant)
                                .clickable { activeSheet = ActiveSheet.TIMEFRAME }
                                .padding(start = 9.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                        ) {
                            Text(
                                text = state.timeframe.label,
                                color = DegenViewColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Timeframe",
                                tint = DegenViewColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Bottom-Right: Drawing Tools + Indicators + Replay
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconPillButton(
                            icon = if (activeTool == DrawingTool.NONE) Icons.Rounded.Edit else toolIcon(activeTool),
                            active = activeTool != DrawingTool.NONE,
                            onClick = { activeSheet = ActiveSheet.TOOLS },
                        )
                        IconPillButton(
                            icon = Icons.Rounded.ShowChart,
                            active = indicators.showEma20 || indicators.showEma50 || indicators.showBollinger || indicators.showRsi14,
                            onClick = { activeSheet = ActiveSheet.INDICATORS },
                        )
                        IconPillButton(
                            icon = Icons.Rounded.History,
                            active = replayMode,
                            onClick = {
                                replayMode = !replayMode
                                replayPlaying = false
                                if (replayMode) replayCount = (state.candles.size / 2).coerceAtLeast(25)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IconPillButton(
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Color.White else DegenViewColors.TextPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun FloatingChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = if (active) Color.White else DegenViewColors.TextSecondary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
}

@Composable
private fun SheetChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = if (active) Color.White else DegenViewColors.TextSecondary,
        fontSize = 13.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun SheetIconChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Color.White else DegenViewColors.TextPrimary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            color = if (active) Color.White else DegenViewColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        )
    }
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
