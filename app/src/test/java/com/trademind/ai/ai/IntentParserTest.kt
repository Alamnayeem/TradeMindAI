package com.trademind.ai.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentParserTest {

    @Test
    fun analysis_withSymbol() {
        val q = IntentParser.parse("BTC analysis")
        assertEquals(Intents.ANALYSIS, q.intent)
        assertEquals(listOf("BTC"), q.candidates)
    }

    @Test
    fun price_question() {
        val q = IntentParser.parse("what is the price of ETH?")
        assertEquals(Intents.PRICE, q.intent)
        assertEquals("ETH", q.candidates.first())
    }

    @Test
    fun priceAlert_above() {
        val q = IntentParser.parse("alert BTC above 70000")
        assertEquals(Intents.ALERT, q.intent)
        assertEquals("above", q.direction)
        assertEquals(70000.0, q.number!!, 0.0)
        assertEquals(listOf("BTC"), q.candidates)
    }

    @Test
    fun rsiAlert_withInterval() {
        val q = IntentParser.parse("alert ETH RSI below 30 on 1h")
        assertEquals(Intents.ALERT, q.intent)
        assertEquals("below", q.direction)
        assertEquals(30.0, q.number!!, 0.0)
        assertEquals("1h", q.interval)
        assertEquals(listOf("ETH"), q.candidates)
    }

    @Test
    fun watch_and_gainers_and_help() {
        assertEquals(Intents.WATCH, IntentParser.parse("watch SOL").intent)
        assertEquals(Intents.GAINERS, IntentParser.parse("top gainers").intent)
        assertEquals(Intents.HELP, IntentParser.parse("help").intent)
    }

    @Test
    fun levels_and_indicator() {
        assertEquals(Intents.LEVELS, IntentParser.parse("BTC support and resistance").intent)
        assertEquals(Intents.INDICATOR, IntentParser.parse("BTC RSI").intent)
    }

    @Test
    fun banglish_price() {
        val q = IntentParser.parse("btc er dam koto")
        assertEquals(Intents.PRICE, q.intent)
        assertEquals("BTC", q.candidates.first())
    }

    @Test
    fun interval_parsing() {
        assertEquals("15m", IntentParser.parseInterval("BTC 15m analysis"))
        assertEquals("5m", IntentParser.parseInterval("5 min chart"))
        assertEquals("4h", IntentParser.parseInterval("eth 4h"))
        assertEquals("1d", IntentParser.parseInterval("btc daily"))
        assertNull(IntentParser.parseInterval("btc analysis"))
    }

    @Test
    fun numberInsideSymbol_isNotANumber() {
        val q = IntentParser.parse("1000pepe price")
        assertNull(q.number)
        assertTrue(q.candidates.contains("1000PEPE"))
    }

    @Test
    fun unknownText_isUnknown() {
        assertEquals(Intents.UNKNOWN, IntentParser.parse("hello there friend").intent)
    }
}
