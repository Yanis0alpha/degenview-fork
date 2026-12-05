package app.degenview.data

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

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
 * and its generated Kotlin bindings are bundled. If the native bridge is unavailable, fetches
 * real live klines from Binance over HTTPS so charts always show real market data.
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
            val nativeAttempt = runCatching {
                val method = engine.javaClass.getMethod(
                    "fetchKlines",
                    String::class.java,
                    String::class.java,
                    String::class.java,
                    Int::class.javaPrimitiveType,
                )
                val rows = method.invoke(engine, sourceSlug, symbol, interval, limit) as List<*>
                rows.mapNotNull { row ->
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
            if (nativeAttempt.isSuccess && nativeAttempt.getOrThrow().isNotEmpty()) {
                return nativeAttempt.getOrThrow()
            }
        }
        return fetchBinanceKlinesHttp(symbol, interval, limit)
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
            val nativeAttempt = runCatching {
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
                marks.mapNotNull { mark ->
                    mark ?: return@mapNotNull null
                    val cls = mark.javaClass
                    PriceMark(
                        value = cls.getMethod("getValue").invoke(mark) as Double,
                        bold = cls.getMethod("getBold").invoke(mark) as Boolean,
                    )
                }
            }
            if (nativeAttempt.isSuccess && nativeAttempt.getOrThrow().isNotEmpty()) {
                return nativeAttempt.getOrThrow()
            }
        }
        return fallbackPriceMarks(top, bottom, heightPx, fontSizePx)
    }

    private fun fetchBinanceKlinesHttp(symbol: String, interval: String, limit: Int): List<Candle> {
        val endpoints = listOf(
            "https://data-api.binance.vision/api/v3/klines?symbol=${symbol.uppercase()}&interval=$interval&limit=${limit.coerceIn(1, 1000)}",
            "https://api.binance.com/api/v3/klines?symbol=${symbol.uppercase()}&interval=$interval&limit=${limit.coerceIn(1, 1000)}",
        )
        var lastError: Throwable? = null
        for (urlStr in endpoints) {
            try {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/json")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IllegalStateException("HTTP $code")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val arr = JSONArray(body)
                val out = ArrayList<Candle>(arr.length())
                for (i in 0 until arr.length()) {
                    val row = arr.getJSONArray(i)
                    out.add(
                        Candle(
                            openTime = row.getLong(0),
                            open = row.getString(1).toDouble(),
                            high = row.getString(2).toDouble(),
                            low = row.getString(3).toDouble(),
                            close = row.getString(4).toDouble(),
                            volume = row.getString(5).toDouble(),
                            closeTime = row.getLong(6),
                        )
                    )
                }
                return out
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw IllegalStateException("Binance indisponible: ${lastError?.message}")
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
}
