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
import app.degenview.data.ChartTimeframe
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
                ) {
                    Text("Charger")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSymbolDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DegenViewColors.Background)
            .safeDrawingPadding()
    ) {
        // Top Header: Symbol + Last Price + Refresh + Engine Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DegenViewColors.Surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = state.sourceSlug,
                        color = DegenViewColors.TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(DegenViewColors.SurfaceVariant)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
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
                            fontSize = 15.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = String.format("%+.2f%%", pct),
                            color = priceColor,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "↻",
                    color = DegenViewColors.TextPrimary,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(DegenViewColors.SurfaceVariant)
                        .clickable { viewModel.refresh() }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Text(
                    text = if (state.usingRustNativeLib) "Rust FFI" else "Preview",
                    color = if (state.usingRustNativeLib) DegenViewColors.Bullish else DegenViewColors.Bearish,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(DegenViewColors.SurfaceVariant)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // OHLCV Strip
        if (activeCandle != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DegenViewColors.Background)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OhlcTag("O", activeCandle.open)
                OhlcTag("H", activeCandle.high)
                OhlcTag("L", activeCandle.low)
                OhlcTag("C", activeCandle.close)
            }
        }

        // Quick Symbol Selector
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(DegenViewColors.Surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(QUICK_SYMBOLS) { symbol ->
                val selected = symbol == state.symbol
                Text(
                    text = symbol,
                    color = if (selected) DegenViewColors.TextPrimary else DegenViewColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
                        .clickable { viewModel.selectSymbol(symbol) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // Timeframe Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DegenViewColors.Surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ChartTimeframe.entries.forEach { tf ->
                val selected = tf == state.timeframe
                Text(
                    text = tf.label,
                    color = if (selected) DegenViewColors.TextPrimary else DegenViewColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (selected) DegenViewColors.Accent else DegenViewColors.SurfaceVariant)
                        .clickable { viewModel.selectTimeframe(tf) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DegenViewColors.Border)
        )

        // Chart Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            CandlestickCanvas(
                candles = state.candles,
                timeframe = state.timeframe,
                computePriceMarks = viewModel::computePriceMarks,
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
    }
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
