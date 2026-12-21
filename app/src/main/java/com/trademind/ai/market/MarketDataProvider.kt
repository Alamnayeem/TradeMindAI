package com.trademind.ai.market

import java.util.Locale

/** One OHLCV candle. Shared by market data and analysis modules. */
data class Candle(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
)

/** 24 hour statistics for one trading pair. */
data class Ticker24h(
    val symbol: String,
    val price: Double,
    val changePercent: Double,
    val high: Double,
    val low: Double,
    val quoteVolume: Double
)

/** Thrown for market data problems with a message that is safe to show to the user. */
class MarketDataException(message: String, val httpCode: Int = 0) : Exception(message)

/**
 * A read-only source of market data (Binance public endpoints in [BinanceMarketData]).
 * Implementations never need an exchange login or trading permission. All calls are blocking:
 * run them off the main thread.
 */
interface MarketDataProvider {
    fun getCandles(symbol: String, interval: String, limit: Int): List<Candle>
    fun getPrice(symbol: String): Double
    fun getPrices(symbols: List<String>): Map<String, Double>
    fun getTicker24h(symbol: String): Ticker24h
    fun getTopGainers(limit: Int, minQuoteVolume: Double): List<Ticker24h>
}

/** Helpers that turn user input into a safe Binance spot USDT pair name. */
object Symbols {
    val INTERVALS: List<String> =
        listOf("1m", "3m", "5m", "15m", "30m", "1h", "2h", "4h", "6h", "8h", "12h", "1d", "3d", "1w")

    private val PAIR_REGEX = Regex("^[A-Z0-9]{2,15}$")

    /** "btc", "BTC/USDT", "eth-usdt" -> "BTCUSDT" / "ETHUSDT". Returns null for anything unsafe. */
    fun toPair(input: String?): String? {
        if (input == null) return null
        var s = input.trim().uppercase(Locale.US)
            .replace("/", "").replace("-", "").replace("_", "").replace(" ", "")
        if (s == "USDT" || !PAIR_REGEX.matches(s)) return null
        if (!s.endsWith("USDT")) s += "USDT"
        return s
    }

    fun base(pair: String): String = pair.removeSuffix("USDT")

    fun isInterval(value: String?): Boolean = value != null && value in INTERVALS
}
