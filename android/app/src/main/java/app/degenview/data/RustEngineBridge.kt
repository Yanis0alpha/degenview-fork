package app.degenview.data

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

/**
 * Abstraction over the UniFFI-generated `DegenViewEngine` from `crates/android-ffi`.
 *
 * Once `./tools/build-android-ffi.sh` has generated `uniffi.degenview_android_ffi.DegenViewEngine`,
 * swap [DefaultRustEngineBridge] to call the generated UniFFI class directly.
 */
interface RustEngineBridge {
    val isNativeLoaded: Boolean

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
 * Reflection-backed bridge that automatically uses the UniFFI-generated Rust `DegenViewEngine`
 * when `libdegenview_android_ffi.so` and its bindings are present, and falls back to deterministic
 * preview data so Android Studio Compose previews and builds work immediately.
 */
class DefaultRustEngineBridge : RustEngineBridge {
    private val nativeEngine: Any? = runCatching {
        val clazz = Class.forName("uniffi.degenview_android_ffi.DegenViewEngine")
        clazz.getDeclaredConstructor().newInstance()
    }.getOrNull()

    override val isNativeLoaded: Boolean
        get() = nativeEngine != null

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
        return generatePreviewCandles(symbol, limit)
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

    private fun generatePreviewCandles(symbol: String, count: Int): List<Candle> {
        val basePrice = when (symbol.uppercase()) {
            "ETHUSDT" -> 3400.0
            "SOLUSDT" -> 185.0
            else -> 92000.0
        }
        val stepMs = 3_600_000L
        val now = System.currentTimeMillis()
        var lastClose = basePrice
        return List(count) { i ->
            val t = now - (count - i) * stepMs
            val wave = sin(i * 0.19) * basePrice * 0.008 + sin(i * 0.05) * basePrice * 0.012
            val open = lastClose
            val close = (basePrice + wave + (i - count / 2) * basePrice * 0.0004)
            val high = maxOf(open, close) + basePrice * 0.003 * (0.4 + abs(sin(i * 0.7)))
            val low = minOf(open, close) - basePrice * 0.003 * (0.4 + abs(sin(i * 1.1)))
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
