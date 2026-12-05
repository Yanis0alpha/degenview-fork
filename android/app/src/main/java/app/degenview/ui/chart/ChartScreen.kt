package app.degenview.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.viewmodel.compose.viewModel
import app.degenview.data.Candle
import app.degenview.data.ChartDrawing
import app.degenview.data.ChartTimeframe
import app.degenview.data.DrawingTool
import app.degenview.data.IndicatorSettings
import app.degenview.ui.theme.DegenViewColors

private val QUICK_SYMBOLS = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT", "DOGEUSDT")

@Composable
fun ChartScreen(
    viewModel: ChartViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var inspectedCandle by remember(state.symbol, state.timeframe) { mutableStateOf<Candle?>(null) }
    var showSymbolDialog by remember { mutableStateOf(false) }
    var customSymbolInput by remember { mutableStateOf(state.symbol) }

    // Chart navigation & trading tool states
    var autoScale by remember { mutableStateOf(true) }
    var logScale by remember { mutableStateOf(false) }
    var resetSignal by remember { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf(DrawingTool.NONE) }
    var indicators by remember { mutableStateOf(IndicatorSettings()) }
    val drawings = remember(state.symbol) { mutableStateListOf<ChartDrawing>() }

    val activeCandle = inspectedCandle ?: state.candles.lastOrNull()

    if (showSymbolDialog) {
        AlertDialog(
            onDismissRequest = { showSymbolDialog = false },
            title = { Text("Symbole Binance") },
            text = {
                OutlinedTextField(
                    value = customSymbolInput,
                    onValueChange = { customSymbolInput = it.uppercase() },
                    singleLine = true,
                    placeholder = { Text("ex: PEPEUSDT") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = customSymbolInput.trim().uppercase()
                        if (cleaned.isNotEmpty()) {
                            viewModel.selectSymbol(cleaned)
                        }
                        showSymbolDialog = false
                    }
                ) { Text("Charger") }
            },
            dismissButton = {
                TextButton(onClick = { showSymbolDialog = false }) { Text("Annuler") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
            .safeDrawingPadding()
    ) {
        // 1. Top Header: Symbol + Price + Refresh + Engine Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DegenViewColors.Surface)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.clickable {
                    customSymbolInput = state.symbol
                    showSymbolDialog = true
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = state.symbol,
                        color = DegenViewColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = state.sourceSlug,
                        color = DegenViewColors.TextSecondary,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(DegenViewColors.SurfaceVariant)
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
                if (activeCandle != null) {
                    val priceColor = if (activeCandle.isUp) DegenViewColors.Bullish else DegenViewColors.Bearish
                    val pct = if (activeCandle.open != 0.0) {
                        ((activeCandle.close - activeCandle.open) / activeCandle.open) * 100.0
                    } else 0.0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatHeaderPrice(activeCandle.close),
                            color = priceColor,
                            fontSize = 14.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = String.format("%+.2f%%", pct),
                            color = priceColor,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ToolChip(
                    label = "AUTO",
                    active = autoScale,
                    onClick = { autoScale = !autoScale },
                )
                ToolChip(
                    label = "LOG",
                    active = logScale,
                    onClick = { logScale = !logScale },
                )
                ToolChip(
                    label = "⟲",
                    active = false,
                    onClick = {
                        autoScale = true
                        resetSignal++
                    },
                )
                ToolChip(
                    label = "↻",
                    active = false,
                    onClick = { viewModel.refresh() },
                )
                Text(
                    text = if (state.usingRustNativeLib) "Rust" else "Prev",
                    color = if (state.usingRustNativeLib) DegenViewColors.Bullish else DegenViewColors.Bearish,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(DegenViewColors.SurfaceVariant)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        // 2. OHLC Strip
        if (activeCandle != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DegenViewColors.Background)
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OhlcTag("O", activeCandle.open)
                OhlcTag("H", activeCandle.high)
                OhlcTag("L", activeCandle.low)
                OhlcTag("C", activeCandle.close)
            }
        }

        // 3. Symbols + Timeframes + Indicators strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(DegenViewColors.Surface)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(QUICK_SYMBOLS) { symbol ->
                ToolChip(
                    label = symbol.removeSuffix("USDT"),
                    active = symbol == state.symbol,
                    onClick = { viewModel.selectSymbol(symbol) },
                )
            }
            item { Spacer(Modifier.width(4.dp)) }
            items(ChartTimeframe.entries) { tf ->
                ToolChip(
                    label = tf.label,
                    active = tf == state.timeframe,
                    onClick = { viewModel.selectTimeframe(tf) },
                )
            }
            item { Spacer(Modifier.width(4.dp)) }
            item {
                ToolChip(
                    label = "EMA20",
                    active = indicators.showEma20,
                    onClick = { indicators = indicators.copy(showEma20 = !indicators.showEma20) },
                )
            }
            item {
                ToolChip(
                    label = "EMA50",
                    active = indicators.showEma50,
                    onClick = { indicators = indicators.copy(showEma50 = !indicators.showEma50) },
                )
            }
            item {
                ToolChip(
                    label = "RSI",
                    active = indicators.showRsi14,
                    onClick = { indicators = indicators.copy(showRsi14 = !indicators.showRsi14) },
                )
            }
        }

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DegenViewColors.Border)
        )

        // 4. Main Chart Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            CandlestickCanvas(
                candles = state.candles,
                timeframe = state.timeframe,
                autoScale = autoScale,
                logScale = logScale,
                resetSignal = resetSignal,
                activeTool = activeTool,
                drawings = drawings,
                indicators = indicators,
                computePriceMarks = viewModel::computePriceMarks,
                onAddDrawing = { drawing ->
                    drawings.add(drawing)
                    if (activeTool != DrawingTool.HORIZONTAL_LINE) {
                        activeTool = DrawingTool.NONE
                    }
                },
                onSelectCandle = { inspectedCandle = it },
                modifier = Modifier.fillMaxSize(),
            )

            if (state.isLoading) {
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

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DegenViewColors.Border)
        )

        // 5. Bottom Trading Tools Bar
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(DegenViewColors.Surface)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(DrawingTool.entries) { tool ->
                ToolChip(
                    label = "${tool.icon} ${tool.label}",
                    active = activeTool == tool,
                    onClick = { activeTool = tool },
                )
            }
            if (drawings.isNotEmpty()) {
                item {
                    ToolChip(
                        label = "🗑 Effacer (${drawings.size})",
                        active = false,
                        onClick = { drawings.clear() },
                    )
                }
            }
        }
    }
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
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            text = formatHeaderPrice(value),
            color = DegenViewColors.TextPrimary,
            fontSize = 11.sp,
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
