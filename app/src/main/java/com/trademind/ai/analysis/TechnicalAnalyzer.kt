package com.trademind.ai.analysis

import com.trademind.ai.market.Candle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/**
 * Indicator based analysis: EMA 20/50/200 structure, RSI(14), MACD(12,26,9), ATR(14), volume
 * and swing support/resistance. Everything runs on the phone. The score is a simple additive
 * model (about -75 .. +75); it describes the chart, it does not predict the future.
 */
class TechnicalAnalyzer : ChartAnalyzer {

    override fun analyze(symbol: String, interval: String, candles: List<Candle>): AnalysisResult {
        require(candles.size >= MIN_CANDLES) { "Not enough candles (${candles.size}) to analyze $symbol $interval" }
        val n = candles.size
        val close = DoubleArray(n) { candles[it].close }
        val high = DoubleArray(n) { candles[it].high }
        val low = DoubleArray(n) { candles[it].low }
        val volume = DoubleArray(n) { candles[it].volume }
        val price = close[n - 1]

        val ema20 = Indicators.ema(close, 20)
        val ema50 = Indicators.ema(close, 50)
        val ema200 = Indicators.ema(close, 200)
        val rsi = Indicators.rsi(close, 14)
        val macd = Indicators.macd(close)
        val atr = Indicators.atr(high, low, close, 14)

        val e20 = Indicators.lastValid(ema20)
        val e50 = Indicators.lastValid(ema50)
        val e200 = Indicators.lastValid(ema200)
        val rsiNow = Indicators.lastValid(rsi)
        val histNow = Indicators.lastValid(macd.hist)
        val histPrev = Indicators.valueAt(macd.hist, n - 2)
        val atrNow = Indicators.lastValid(atr)

        var score = 0
        val signals = ArrayList<String>()

        // --- trend structure
        if (e20 != null) score += cmp(price, e20, 10)
        if (e20 != null && e50 != null) score += cmp(e20, e50, 10)
        if (e50 != null && e200 != null) score += cmp(e50, e200, 10)
        if (e20 != null && e50 != null && e200 != null) {
            if (price > e20 && e20 > e50 && e50 > e200) {
                signals.add("Strong uptrend structure: price > EMA20 > EMA50 > EMA200")
            } else if (price < e20 && e20 < e50 && e50 < e200) {
                signals.add("Strong downtrend structure: price < EMA20 < EMA50 < EMA200")
            } else {
                signals.add("Mixed EMA structure (trend not clean)")
            }
        } else if (e200 == null) {
            signals.add("Less than 200 candles of history, EMA200 not available")
        }
        crossSignal(ema20, ema50, "EMA20/EMA50")?.let { signals.add(it) }

        // --- momentum
        val macdNow = Indicators.lastValid(macd.macd)
        if (macdNow != null) score += cmp(macdNow, 0.0, 10)
        if (histNow != null) {
            // Tiny histogram values are noise: ignore anything under 0.05% of price.
            val dead = price * 0.0005
            if (abs(histNow) > dead) score += cmp(histNow, 0.0, 10)
            if (histPrev != null) {
                if (abs(histNow - histPrev) > price * 0.0002) score += cmp(histNow, histPrev, 5)
                if (histPrev <= 0 && histNow > 0) signals.add("MACD histogram just turned positive")
                if (histPrev >= 0 && histNow < 0) signals.add("MACD histogram just turned negative")
            }
        }
        if (rsiNow != null) {
            score += cmp(rsiNow, 50.0, 10)
            if (rsiNow >= 70) signals.add("RSI overbought (" + one(rsiNow) + "), pullback risk")
            else if (rsiNow <= 30) signals.add("RSI oversold (" + one(rsiNow) + "), bounce possible")
            else signals.add("RSI " + one(rsiNow) + " is in the normal range")
        }

        // --- volume
        if (n >= 21) {
            var sum = 0.0
            for (i in n - 21 until n - 1) sum += volume[i]
            val avg = sum / 20
            val last = candles[n - 1]
            if (avg > 0 && last.volume > 1.5 * avg) {
                val up = last.close >= last.open
                score += if (up) 5 else -5
                signals.add("Volume spike " + one(last.volume / avg) + "x average on a " + (if (up) "green" else "red") + " candle")
            }
        }

        // --- support / resistance
        val supports = nearestLevels(Indicators.swingLows(low), price, below = true)
        val resistances = nearestLevels(Indicators.swingHighs(high), price, below = false)
        val finalSupports = if (supports.isEmpty()) listOf(lowest(low, 50)).filter { it < price } else supports
        val finalResistances = if (resistances.isEmpty()) listOf(highest(high, 50)).filter { it > price } else resistances
        finalSupports.firstOrNull()?.let { signals.add("Nearest support " + formatPrice(it) + " (" + pct(price, it) + " below)") }
        finalResistances.firstOrNull()?.let { signals.add("Nearest resistance " + formatPrice(it) + " (" + pct(price, it) + " above)") }

        val bias = Bias.fromScore(score)
        val strength = min(100, abs(score) * 100 / 75)

        var invalidation: Double? = null
        var targets: List<Double> = emptyList()
        if (atrNow != null) {
            if (bias == Bias.BULLISH) {
                invalidation = price - 1.5 * atrNow
                targets = listOf(price + 1.5 * atrNow, price + 3.0 * atrNow)
            } else if (bias == Bias.BEARISH) {
                invalidation = price + 1.5 * atrNow
                targets = listOf(price - 1.5 * atrNow, price - 3.0 * atrNow)
            }
        }

        return AnalysisResult(
            symbol = symbol, interval = interval, price = price,
            bias = bias, score = score, strength = strength,
            rsi = rsiNow, macdHistogram = histNow, ema20 = e20, ema50 = e50, ema200 = e200, atr = atrNow,
            supports = finalSupports, resistances = finalResistances, signals = signals,
            invalidation = invalidation, targets = targets,
            candleCount = n, timeMs = System.currentTimeMillis()
        )
    }

    /** Reports an EMA cross that happened within the last 3 candles. */
    private fun crossSignal(fast: DoubleArray, slow: DoubleArray, label: String): String? {
        val n = fast.size
        val nowFast = Indicators.valueAt(fast, n - 1)
        val nowSlow = Indicators.valueAt(slow, n - 1)
        val oldFast = Indicators.valueAt(fast, n - 4)
        val oldSlow = Indicators.valueAt(slow, n - 4)
        if (nowFast == null || nowSlow == null || oldFast == null || oldSlow == null) return null
        if (oldFast <= oldSlow && nowFast > nowSlow) return "Bullish $label cross in the last 3 candles"
        if (oldFast >= oldSlow && nowFast < nowSlow) return "Bearish $label cross in the last 3 candles"
        return null
    }

    /** The two nearest swing levels on one side of the price, merged when closer than 0.3%. */
    private fun nearestLevels(levels: List<Double>, price: Double, below: Boolean): List<Double> {
        val side = if (below) levels.filter { it < price }.sortedDescending() else levels.filter { it > price }.sorted()
        val out = ArrayList<Double>()
        for (l in side) {
            if (out.isEmpty() || abs(l - out[out.size - 1]) / price > 0.003) out.add(l)
            if (out.size == 2) break
        }
        return out
    }

    private fun lowest(a: DoubleArray, last: Int): Double {
        var m = Double.MAX_VALUE
        for (i in maxOf(0, a.size - last) until a.size) if (a[i] < m) m = a[i]
        return m
    }

    private fun highest(a: DoubleArray, last: Int): Double {
        var m = -Double.MAX_VALUE
        for (i in maxOf(0, a.size - last) until a.size) if (a[i] > m) m = a[i]
        return m
    }

    /** +weight if a > b, -weight if a < b, 0 on a tie. */
    private fun cmp(a: Double, b: Double, weight: Int): Int = if (a > b) weight else if (a < b) -weight else 0

    private fun one(v: Double): String = String.format(Locale.US, "%.1f", v)

    private fun pct(price: Double, level: Double): String =
        String.format(Locale.US, "%.2f%%", abs(price - level) / price * 100.0)

    companion object {
        const val MIN_CANDLES = 35
    }
}
