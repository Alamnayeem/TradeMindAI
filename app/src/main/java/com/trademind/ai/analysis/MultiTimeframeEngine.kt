package com.trademind.ai.analysis

import com.trademind.ai.market.MarketDataProvider
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Combined view of one symbol across several timeframes. */
data class MtfResult(
    val symbol: String,
    val results: List<AnalysisResult>,
    val failed: List<String>,
    val bias: String,
    val score: Int,
    val alignment: Int
) {
    fun result(interval: String): AnalysisResult? = results.firstOrNull { it.interval == interval }

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("symbol", symbol)
        o.put("bias", bias)
        o.put("score", score)
        o.put("alignment", alignment)
        val arr = JSONArray()
        for (r in results) arr.put(r.toJson())
        o.put("timeframes", arr)
        o.put("failed", JSONArray(failed))
        o.put("summary", summary())
        return o
    }

    fun summary(): String {
        val sb = StringBuilder()
        sb.append(symbol).append(" - multi-timeframe\n")
        val price = results.lastOrNull()?.price
        if (price != null) sb.append("Price ").append(formatPrice(price)).append('\n')
        for (r in results) {
            sb.append(r.interval.padEnd(4)).append(r.bias.padEnd(9))
                .append((if (r.score > 0) "+" else "") + r.score).append("  RSI ")
                .append(r.rsi?.let { String.format(Locale.US, "%.0f", it) } ?: "-").append('\n')
        }
        sb.append("Overall: ").append(bias).append(" (score ").append(if (score > 0) "+" else "").append(score)
            .append(", ").append(alignment).append("% of timeframes agree)\n")
        val ref = result("1h") ?: result("15m") ?: results.firstOrNull()
        if (ref != null) {
            if (ref.supports.isNotEmpty()) sb.append("Support (").append(ref.interval).append("): ")
                .append(ref.supports.joinToString(" / ") { formatPrice(it) }).append('\n')
            if (ref.resistances.isNotEmpty()) sb.append("Resistance (").append(ref.interval).append("): ")
                .append(ref.resistances.joinToString(" / ") { formatPrice(it) }).append('\n')
        }
        if (failed.isNotEmpty()) sb.append("Could not load: ").append(failed.joinToString(", ")).append('\n')
        sb.append("Information only, not financial advice.")
        return sb.toString()
    }
}

/** Runs [ChartAnalyzer] on several timeframes and weighs them (higher timeframes count more). */
class MultiTimeframeEngine(
    private val provider: MarketDataProvider,
    private val analyzer: ChartAnalyzer
) {

    fun run(symbol: String, intervals: List<String> = DEFAULT_INTERVALS, limit: Int = 250): MtfResult {
        val results = ArrayList<AnalysisResult>()
        val failed = ArrayList<String>()
        var lastError: Exception? = null
        for (interval in intervals) {
            try {
                results.add(analyzer.analyze(symbol, interval, provider.getCandles(symbol, interval, limit)))
            } catch (e: Exception) {
                failed.add(interval)
                lastError = e
            }
        }
        if (results.isEmpty()) throw lastError ?: IllegalStateException("No timeframe could be analyzed")
        return combine(symbol, results, failed)
    }

    companion object {
        val DEFAULT_INTERVALS: List<String> = listOf("5m", "15m", "1h", "4h", "1d")

        private fun weight(interval: String): Double = when (interval) {
            "1m", "3m" -> 0.5
            "5m" -> 1.0
            "15m" -> 1.5
            "30m" -> 1.75
            "1h" -> 2.0
            "2h" -> 2.25
            "4h" -> 2.5
            "6h", "8h", "12h" -> 2.75
            else -> 3.0
        }

        fun combine(symbol: String, results: List<AnalysisResult>, failed: List<String>): MtfResult {
            var weighted = 0.0
            var total = 0.0
            for (r in results) {
                weighted += r.score * weight(r.interval)
                total += weight(r.interval)
            }
            val score = Math.round(weighted / total).toInt()
            val bias = Bias.fromScore(score)
            val agree = results.count { it.bias == bias }
            return MtfResult(symbol, results, failed, bias, score, agree * 100 / results.size)
        }
    }
}
