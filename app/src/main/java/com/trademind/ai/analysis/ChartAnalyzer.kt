package com.trademind.ai.analysis

import com.trademind.ai.market.Candle
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object Bias {
    const val BULLISH = "BULLISH"
    const val BEARISH = "BEARISH"
    const val NEUTRAL = "NEUTRAL"

    const val THRESHOLD = 25

    fun fromScore(score: Int): String = when {
        score >= THRESHOLD -> BULLISH
        score <= -THRESHOLD -> BEARISH
        else -> NEUTRAL
    }
}

/** Formats prices with a sensible number of decimals (always uses a dot as decimal separator). */
fun formatPrice(v: Double): String = when {
    v >= 1000 -> String.format(Locale.US, "%,.2f", v)
    v >= 1 -> String.format(Locale.US, "%.4f", v)
    else -> String.format(Locale.US, "%.6f", v)
}

/** Result of a technical analysis run on one symbol and timeframe. */
data class AnalysisResult(
    val symbol: String,
    val interval: String,
    val price: Double,
    val bias: String,
    val score: Int,
    val strength: Int,
    val rsi: Double?,
    val macdHistogram: Double?,
    val ema20: Double?,
    val ema50: Double?,
    val ema200: Double?,
    val atr: Double?,
    val supports: List<Double>,
    val resistances: List<Double>,
    val signals: List<String>,
    val invalidation: Double?,
    val targets: List<Double>,
    val candleCount: Int,
    val timeMs: Long
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("symbol", symbol)
        o.put("interval", interval)
        o.put("price", price)
        o.put("priceText", formatPrice(price))
        o.put("bias", bias)
        o.put("score", score)
        o.put("strength", strength)
        o.put("rsi", rsi ?: JSONObject.NULL)
        o.put("macdHistogram", macdHistogram ?: JSONObject.NULL)
        o.put("ema20", ema20 ?: JSONObject.NULL)
        o.put("ema50", ema50 ?: JSONObject.NULL)
        o.put("ema200", ema200 ?: JSONObject.NULL)
        o.put("atr", atr ?: JSONObject.NULL)
        o.put("supports", JSONArray(supports))
        o.put("resistances", JSONArray(resistances))
        o.put("signals", JSONArray(signals))
        o.put("invalidation", invalidation ?: JSONObject.NULL)
        o.put("targets", JSONArray(targets))
        o.put("candles", candleCount)
        o.put("time", timeMs)
        return o
    }

    /** Plain-text report used by the floating result card, the offline assistant and notifications. */
    fun summary(): String {
        val sb = StringBuilder()
        sb.append(symbol).append(" - ").append(interval).append('\n')
        sb.append("Price ").append(formatPrice(price)).append("  |  ").append(bias)
            .append(" (score ").append(if (score > 0) "+" else "").append(score)
            .append(", strength ").append(strength).append("%)\n")
        val parts = ArrayList<String>()
        rsi?.let { parts.add("RSI " + String.format(Locale.US, "%.1f", it)) }
        macdHistogram?.let { parts.add("MACD hist " + String.format(Locale.US, "%+.4f", it)) }
        atr?.let { parts.add("ATR " + formatPrice(it)) }
        if (parts.isNotEmpty()) sb.append(parts.joinToString("  |  ")).append('\n')
        if (supports.isNotEmpty()) sb.append("Support: ").append(supports.joinToString(" / ") { formatPrice(it) }).append('\n')
        if (resistances.isNotEmpty()) sb.append("Resistance: ").append(resistances.joinToString(" / ") { formatPrice(it) }).append('\n')
        if (signals.isNotEmpty()) {
            sb.append("Signals:\n")
            for (s in signals) sb.append("- ").append(s).append('\n')
        }
        if (invalidation != null && targets.isNotEmpty()) {
            sb.append("Reference levels (ATR based): invalidation ").append(formatPrice(invalidation))
                .append(", targets ").append(targets.joinToString(" / ") { formatPrice(it) }).append('\n')
        }
        return sb.toString().trimEnd()
    }
}

/** Turns candles into a technical analysis result. */
interface ChartAnalyzer {
    fun analyze(symbol: String, interval: String, candles: List<Candle>): AnalysisResult
}
