package app.degenview.ui.chart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.degenview.data.ChartTimeframe
import app.degenview.data.ChartUiState
import app.degenview.data.DefaultRustEngineBridge
import app.degenview.data.PriceMark
import app.degenview.data.RustEngineBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ChartViewModel(
    private val engine: RustEngineBridge = DefaultRustEngineBridge(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ChartUiState(usingRustNativeLib = engine.isNativeLoaded)
    )
    val uiState: StateFlow<ChartUiState> = _uiState.asStateFlow()

    init {
        loadCandles()
    }

    fun selectSymbol(symbol: String) {
        _uiState.update { it.copy(symbol = symbol) }
        loadCandles()
    }

    fun selectTimeframe(timeframe: ChartTimeframe) {
        _uiState.update { it.copy(timeframe = timeframe) }
        loadCandles()
    }

    fun refresh() {
        loadCandles()
    }

    fun computePriceMarks(
        top: Double,
        bottom: Double,
        heightPx: Float,
        fontSizePx: Float,
        logarithmic: Boolean = false,
    ): List<PriceMark> {
        return engine.priceAxisMarks(
            top = top,
            bottom = bottom,
            heightPx = heightPx,
            fontSizePx = fontSizePx,
            logarithmic = logarithmic,
        )
    }

    private fun loadCandles() {
        val current = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                engine.fetchKlines(
                    sourceSlug = current.sourceSlug,
                    symbol = current.symbol,
                    interval = current.timeframe.binanceInterval,
                    limit = 200,
                )
            }.onSuccess { candles ->
                _uiState.update {
                    it.copy(
                        candles = candles,
                        isLoading = false,
                        error = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "Failed to load market data",
                    )
                }
            }
        }
    }
}
