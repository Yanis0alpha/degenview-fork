package app.degenview.data

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

interface RustEngineBridge {
    val isNativeLoaded: Boolean
    val nativeDiagnostic: String?

    fun fetchKlines(
        sourceSlug: String,
        symbol: String,
        interval: String,
        limit: Int = 200,
    ): List<Candle>

    fun priceAxisMarks(
        top: Double,
        bottom: Double,
        heightPx: Float,
        fontSizePx: Float,
        decimals: Int? = null,
        logarithmic: Boolean = false,
    ): List<PriceMark>
}

/**
 * Connects to the UniFFI-generated Rust `DegenViewEngine` when `libdegenview_android_ffi.so`
 * and its generated Kotlin bindings are bundled, and falls back to deterministic preview data
 * otherwise.
 */
class DefaultRustEngineBridge : RustEngineBridge {
    private val nativeLoadResult: Result<Any> = runCatching {
        val clazz = Class.forName("uniffi.degenview_android_ffi.DegenViewEngine")
        clazz.getDeclaredConstructor().newInstance()
    }

    private val nativeEngine: Any? = nativeLoadResult.getOrNull()

    override val isNativeLoaded: Boolean
        get() = nativeEngine != null

    override val nativeDiagnostic: String?
        get() = nativeLoadResult.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" }

    override fun fetchKlines(
        sourceSlug: String,
        symbol: String,
        interval: String,
        limit: Int,
    ): List<Candle> {
        val engine = nativeEngine
        if (engine != null) {
            val method = engine.javaClass.getMethod(
                "fetchKlines",
                String::class.java,
                String::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
            )
            val rows = method.invoke(engine, sourceSlug, symbol, interval, limit) as List<*>
            return rows.mapNotNull { row ->
                row ?: return@mapNotNull null
                val cls = row.javaClass
                Candle(
                    openTime = cls.getMethod("getOpenTime").invoke(row) as Long,
                    closeTime = cls.getMethod("getCloseTime").invoke(row) as Long,
                    open = cls.getMethod("getOpen").invoke(row) as Double,
                    high = cls.getMethod("getHigh").invoke(row) as Double,
                    low = cls.getMethod("getLow").invoke(row) as Double,
                    close = cls.getMethod("getClose").invoke(row) as Double,
                    volume = cls.getMethod("getVolume").invoke(row) as Double,
                )
            }
        }
        return generatePreviewCandles(symbol, interval, limit)
    }

    override fun priceAxisMarks(
        top: Double,
        bottom: Double,
        heightPx: Float,
        fontSizePx: Float,
        decimals: Int?,
        logarithmic: Boolean,
    ): List<PriceMark> {
        val engine = nativeEngine
        if (engine != null) {
            val method = engine.javaClass.getMethod(
                "priceAxisMarks",
                Double::class.javaPrimitiveType,
                Double::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Integer::class.java,
                Boolean::class.javaPrimitiveType,
            )
            val marks = method.invoke(
                engine,
                top,
                bottom,
                heightPx,
                fontSizePx,
                decimals,
                logarithmic,
            ) as List<*>
            return marks.mapNotNull { mark ->
                mark ?: return@mapNotNull null
                val cls = mark.javaClass
                PriceMark(
                    value = cls.getMethod("getValue").invoke(mark) as Double,
                    bold = cls.getMethod("getBold").invoke(mark) as Boolean,
                )
            }
        }
        return fallbackPriceMarks(top, bottom, heightPx, fontSizePx)
    }

    private fun fallbackPriceMarks(
        top: Double,
        bottom: Double,
        heightPx: Float,
        fontSizePx: Float,
    ): List<PriceMark> {
        val range = abs(top - bottom)
        if (range <= 0.0 || heightPx <= 0f) return emptyList()
        val maxLabels = (heightPx / (fontSizePx * 2.8f)).toInt().coerceIn(3, 12)
        val rawStep = range / maxLabels
        val mag = 10.0.pow(floor(log10(rawStep)))
        val step = when {
            rawStep / mag <= 1.0 -> mag
            rawStep / mag <= 2.0 -> 2.0 * mag
            rawStep / mag <= 5.0 -> 5.0 * mag
            else -> 10.0 * mag
        }
        val start = ceil(minOf(top, bottom) / step) * step
        val marks = mutableListOf<PriceMark>()
        var price = start
        while (price <= maxOf(top, bottom)) {
            marks += PriceMark(value = price, bold = false)
            price += step
        }
        return marks
    }

    private fun generatePreviewCandles(symbol: String, interval: String, count: Int): List<Candle> {
        val basePrice = when (symbol.uppercase()) {
            "ETHUSDT" -> 3400.0
            "SOLUSDT" -> 185.0
            "BNBUSDT" -> 640.0
            "XRPUSDT" -> 2.35
            else -> 92000.0
        }
        val (stepMs, volScale, phase) = when (interval) {
            "1m" -> Triple(60_000L, 0.0015, 0.45)
            "5m" -> Triple(300_000L, 0.003, 0.32)
            "15m" -> Triple(900_000L, 0.005, 0.25)
            "1h" -> Triple(3_600_000L, 0.008, 0.19)
            "4h" -> Triple(14_400_000L, 0.015, 0.13)
            "1d" -> Triple(86_400_000L, 0.028, 0.09)
            else -> Triple(3_600_000L, 0.008, 0.19)
        }
        val now = System.currentTimeMillis()
        var lastClose = basePrice
        return List(count) { i ->
            val t = now - (count - i) * stepMs
            val wave = sin(i * phase) * basePrice * volScale +
                sin(i * phase * 0.27) * basePrice * volScale * 1.4
            val open = lastClose
            val close = (basePrice + wave + (i - count / 2) * basePrice * volScale * 0.05)
            val high = maxOf(open, close) + basePrice * volScale * 0.4 * (0.4 + abs(sin(i * 0.7)))
            val low = minOf(open, close) - basePrice * volScale * 0.4 * (0.4 + abs(sin(i * 1.1)))
            lastClose = close
            Candle(
                openTime = t,
                closeTime = t + stepMs,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 120.0 + abs(sin(i * 0.37)) * 450.0,
            )
        }
    }
}
