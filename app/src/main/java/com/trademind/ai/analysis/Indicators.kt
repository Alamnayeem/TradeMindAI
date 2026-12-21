package com.trademind.ai.analysis

import kotlin.math.abs
import kotlin.math.max

/** Plain indicator maths. Arrays keep the input length; values that cannot be computed yet are NaN. */
object Indicators {

    class MacdResult(val macd: DoubleArray, val signal: DoubleArray, val hist: DoubleArray)

    fun ema(values: DoubleArray, period: Int): DoubleArray {
        val out = DoubleArray(values.size) { Double.NaN }
        if (period <= 0 || values.size < period) return out
        var sum = 0.0
        for (i in 0 until period) sum += values[i]
        var prev = sum / period
        out[period - 1] = prev
        val k = 2.0 / (period + 1)
        for (i in period until values.size) {
            prev = values[i] * k + prev * (1 - k)
            out[i] = prev
        }
        return out
    }

    /** Wilder RSI. */
    fun rsi(values: DoubleArray, period: Int = 14): DoubleArray {
        val out = DoubleArray(values.size) { Double.NaN }
        if (values.size <= period) return out
        var gain = 0.0
        var loss = 0.0
        for (i in 1..period) {
            val d = values[i] - values[i - 1]
            if (d >= 0) gain += d else loss -= d
        }
        var avgGain = gain / period
        var avgLoss = loss / period
        out[period] = rsiValue(avgGain, avgLoss)
        for (i in period + 1 until values.size) {
            val d = values[i] - values[i - 1]
            val g = if (d > 0) d else 0.0
            val l = if (d < 0) -d else 0.0
            avgGain = (avgGain * (period - 1) + g) / period
            avgLoss = (avgLoss * (period - 1) + l) / period
            out[i] = rsiValue(avgGain, avgLoss)
        }
        return out
    }

    private fun rsiValue(avgGain: Double, avgLoss: Double): Double =
        if (avgLoss == 0.0) {
            if (avgGain == 0.0) 50.0 else 100.0
        } else {
            100.0 - 100.0 / (1.0 + avgGain / avgLoss)
        }

    fun macd(values: DoubleArray, fast: Int = 12, slow: Int = 26, signalPeriod: Int = 9): MacdResult {
        val n = values.size
        val f = ema(values, fast)
        val s = ema(values, slow)
        val line = DoubleArray(n) { if (f[it].isNaN() || s[it].isNaN()) Double.NaN else f[it] - s[it] }
        val signal = DoubleArray(n) { Double.NaN }
        val hist = DoubleArray(n) { Double.NaN }
        val start = line.indexOfFirst { !it.isNaN() }
        if (start >= 0 && n - start >= signalPeriod) {
            val sub = line.copyOfRange(start, n)
            val subSignal = ema(sub, signalPeriod)
            for (i in sub.indices) {
                if (!subSignal[i].isNaN()) {
                    signal[start + i] = subSignal[i]
                    hist[start + i] = line[start + i] - subSignal[i]
                }
            }
        }
        return MacdResult(line, signal, hist)
    }

    /** Wilder average true range. */
    fun atr(high: DoubleArray, low: DoubleArray, close: DoubleArray, period: Int = 14): DoubleArray {
        val n = close.size
        val out = DoubleArray(n) { Double.NaN }
        if (n <= period) return out
        val tr = DoubleArray(n)
        for (i in 1 until n) {
            tr[i] = max(high[i] - low[i], max(abs(high[i] - close[i - 1]), abs(low[i] - close[i - 1])))
        }
        var a = 0.0
        for (i in 1..period) a += tr[i]
        a /= period
        out[period] = a
        for (i in period + 1 until n) {
            a = (a * (period - 1) + tr[i]) / period
            out[i] = a
        }
        return out
    }

    /** Prices of recent swing highs (oldest first). A swing high beats [wing] candles on each side. */
    fun swingHighs(high: DoubleArray, wing: Int = 3, lookback: Int = 120): List<Double> {
        val out = ArrayList<Double>()
        val n = high.size
        var i = max(wing, n - lookback)
        while (i < n - wing) {
            var ok = true
            for (j in i - wing..i + wing) {
                if (j != i && high[j] > high[i]) {
                    ok = false
                    break
                }
            }
            if (ok) out.add(high[i])
            i++
        }
        return out
    }

    /** Prices of recent swing lows (oldest first). */
    fun swingLows(low: DoubleArray, wing: Int = 3, lookback: Int = 120): List<Double> {
        val out = ArrayList<Double>()
        val n = low.size
        var i = max(wing, n - lookback)
        while (i < n - wing) {
            var ok = true
            for (j in i - wing..i + wing) {
                if (j != i && low[j] < low[i]) {
                    ok = false
                    break
                }
            }
            if (ok) out.add(low[i])
            i++
        }
        return out
    }

    fun lastValid(a: DoubleArray): Double? {
        if (a.isEmpty()) return null
        val v = a[a.size - 1]
        return if (v.isNaN()) null else v
    }

    fun valueAt(a: DoubleArray, index: Int): Double? {
        if (index < 0 || index >= a.size) return null
        val v = a[index]
        return if (v.isNaN()) null else v
    }
}
