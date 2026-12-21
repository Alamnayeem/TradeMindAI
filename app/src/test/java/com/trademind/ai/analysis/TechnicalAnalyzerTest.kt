package com.trademind.ai.analysis

import com.trademind.ai.market.Candle
import com.trademind.ai.market.MarketDataProvider
import com.trademind.ai.market.Ticker24h
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

internal fun syntheticCandles(n: Int, start: Double, step: Double, wobble: Double = 0.0): List<Candle> =
    (0 until n).map { i ->
        val c = start + i * step + sin(i * 0.7) * wobble
        Candle(i * 60_000L, c - step / 2, c + abs(step) * 0.5 + 0.2, c - abs(step) * 0.5 - 0.2, c, 100.0)
    }

class TechnicalAnalyzerTest {

    private val analyzer = TechnicalAnalyzer()

    @Test
    fun uptrend_isBullish() {
        val r = analyzer.analyze("BTCUSDT", "1h", syntheticCandles(250, 100.0, 1.0, 0.3))
        assertEquals(Bias.BULLISH, r.bias)
        assertTrue(r.score >= Bias.THRESHOLD)
        assertTrue(r.rsi != null && r.rsi!! > 60.0)
        assertTrue(r.invalidation != null && r.invalidation!! < r.price)
        assertTrue(r.targets.size == 2 && r.targets[0] > r.price)
    }

    @Test
    fun downtrend_isBearish() {
        val r = analyzer.analyze("BTCUSDT", "1h", syntheticCandles(250, 500.0, -1.0, 0.3))
        assertEquals(Bias.BEARISH, r.bias)
        assertTrue(r.invalidation != null && r.invalidation!! > r.price)
        assertTrue(r.targets[0] < r.price)
    }

    @Test
    fun flatMarket_isNeutral() {
        val r = analyzer.analyze("BTCUSDT", "1h", syntheticCandles(250, 100.0, 0.0, 0.0))
        assertEquals(Bias.NEUTRAL, r.bias)
        assertTrue(r.targets.isEmpty())
    }

    @Test
    fun tooFewCandles_throws() {
        var threw = false
        try {
            analyzer.analyze("BTCUSDT", "1h", syntheticCandles(10, 100.0, 1.0))
        } catch (e: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun summary_containsKeyFacts() {
        val r = analyzer.analyze("ETHUSDT", "15m", syntheticCandles(250, 100.0, 1.0, 0.3))
        val text = r.summary()
        assertTrue(text.contains("ETHUSDT"))
        assertTrue(text.contains("15m"))
        assertTrue(text.contains("BULLISH"))
    }

    @Test
    fun formatPrice_usesSensibleDecimals() {
        assertEquals("67,234.50", formatPrice(67234.5))
        assertEquals("1.2346", formatPrice(1.23456))
        assertEquals("0.000123", formatPrice(0.000123))
    }
}

private class FakeProvider(private val up: Boolean) : MarketDataProvider {
    override fun getCandles(symbol: String, interval: String, limit: Int): List<Candle> =
        if (interval == "5m") throw IllegalStateException("boom")
        else if (up) syntheticCandles(250, 100.0, 1.0, 0.3) else syntheticCandles(250, 500.0, -1.0, 0.3)
    override fun getPrice(symbol: String): Double = 1.0
    override fun getPrices(symbols: List<String>): Map<String, Double> = emptyMap()
    override fun getTicker24h(symbol: String): Ticker24h = Ticker24h(symbol, 1.0, 0.0, 1.0, 1.0, 1.0)
    override fun getTopGainers(limit: Int, minQuoteVolume: Double): List<Ticker24h> = emptyList()
}

class MultiTimeframeEngineTest {

    @Test
    fun allUp_isBullishWithFullAlignment_andReportsFailedFrame() {
        val engine = MultiTimeframeEngine(FakeProvider(true), TechnicalAnalyzer())
        val r = engine.run("BTCUSDT")
        assertEquals(Bias.BULLISH, r.bias)
        assertEquals(100, r.alignment)
        assertEquals(listOf("5m"), r.failed)
        assertEquals(4, r.results.size)
        assertTrue(r.summary().contains("Could not load: 5m"))
    }

    @Test
    fun allDown_isBearish() {
        val r = MultiTimeframeEngine(FakeProvider(false), TechnicalAnalyzer()).run("BTCUSDT")
        assertEquals(Bias.BEARISH, r.bias)
    }
}
