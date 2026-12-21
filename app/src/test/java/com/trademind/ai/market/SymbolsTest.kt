package com.trademind.ai.market

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SymbolsTest {

    @Test
    fun toPair_normalizesCommonInput() {
        assertEquals("BTCUSDT", Symbols.toPair("btc"))
        assertEquals("BTCUSDT", Symbols.toPair("BTC/USDT"))
        assertEquals("ETHUSDT", Symbols.toPair(" eth-usdt "))
        assertEquals("1000PEPEUSDT", Symbols.toPair("1000pepe"))
    }

    @Test
    fun toPair_rejectsUnsafeInput() {
        assertNull(Symbols.toPair(null))
        assertNull(Symbols.toPair(""))
        assertNull(Symbols.toPair("USDT"))
        assertNull(Symbols.toPair("BTC&limit=1"))
        assertNull(Symbols.toPair("../etc"))
        assertNull(Symbols.toPair("A"))
    }

    @Test
    fun interval_validation() {
        assertTrue(Symbols.isInterval("15m"))
        assertFalse(Symbols.isInterval("7m"))
        assertFalse(Symbols.isInterval(null))
    }
}
