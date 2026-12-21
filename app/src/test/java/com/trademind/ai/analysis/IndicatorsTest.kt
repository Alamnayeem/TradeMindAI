package com.trademind.ai.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IndicatorsTest {

    @Test
    fun ema_ofConstantSeries_isConstant() {
        val out = Indicators.ema(DoubleArray(50) { 10.0 }, 20)
        assertTrue(out[18].isNaN())
        assertEquals(10.0, out[19], 1e-9)
        assertEquals(10.0, out[49], 1e-9)
    }

    @Test
    fun ema_followsRisingSeriesBelowPrice() {
        val values = DoubleArray(60) { it.toDouble() }
        val out = Indicators.ema(values, 10)
        assertTrue(out[59] < values[59])
        assertTrue(out[59] > out[58])
    }

    @Test
    fun rsi_ofRisingSeries_is100() {
        val out = Indicators.rsi(DoubleArray(40) { 100.0 + it }, 14)
        assertEquals(100.0, out[39], 1e-9)
    }

    @Test
    fun rsi_ofFallingSeries_is0() {
        val out = Indicators.rsi(DoubleArray(40) { 200.0 - it }, 14)
        assertEquals(0.0, out[39], 1e-9)
    }

    @Test
    fun rsi_ofAlternatingSeries_isNear50() {
        val out = Indicators.rsi(DoubleArray(80) { if (it % 2 == 0) 100.0 else 101.0 }, 14)
        assertTrue(out[79] > 40.0 && out[79] < 60.0)
    }

    @Test
    fun macd_hasSameLengthAndValidTail() {
        val m = Indicators.macd(DoubleArray(120) { 100.0 + it * 0.5 })
        assertEquals(120, m.hist.size)
        assertTrue(!m.hist[119].isNaN())
        assertTrue(m.macd[119] > 0.0)
    }

    @Test
    fun atr_ofConstantRange_equalsRange() {
        val n = 40
        val high = DoubleArray(n) { 102.0 }
        val low = DoubleArray(n) { 100.0 }
        val close = DoubleArray(n) { 101.0 }
        val out = Indicators.atr(high, low, close, 14)
        assertEquals(2.0, out[39], 1e-9)
    }

    @Test
    fun swingPoints_findThePeakAndTheValley() {
        val high = DoubleArray(21) { 10.0 }
        high[10] = 20.0
        val low = DoubleArray(21) { 10.0 }
        low[6] = 1.0
        assertTrue(Indicators.swingHighs(high).contains(20.0))
        assertTrue(Indicators.swingLows(low).contains(1.0))
    }
}
