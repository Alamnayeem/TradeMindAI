package com.trademind.ai.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChartTextParserTest {

    @Test
    fun binanceStyle() {
        val d = ChartTextParser.parse("BTC/USDT\n67,234.50\n15m\n1h 4h 1D")
        assertEquals("BTC", d.baseCandidates.first())
        assertEquals("15m", d.interval)
    }

    @Test
    fun tradingViewStyle() {
        val d = ChartTextParser.parse("Bitcoin / TetherUS  BINANCE:ETHUSDT  1h  O 3,200")
        assertEquals("ETH", d.baseCandidates.first())
        assertEquals("1h", d.interval)
    }

    @Test
    fun mostFrequentPairWins() {
        val d = ChartTextParser.parse("SOLUSDT 98.1\nBTCUSDT 67000\nBTCUSDT chart\nBTC/USDT")
        assertEquals("BTC", d.baseCandidates.first())
    }

    @Test
    fun noPair_returnsEmpty() {
        val d = ChartTextParser.parse("Settings  Profile  Notifications")
        assertEquals(0, d.baseCandidates.size)
        assertNull(d.interval)
    }
}
