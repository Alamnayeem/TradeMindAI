package com.trademind.ai.market

/** One OHLCV candle. Shared by market data and analysis modules. */
data class Candle(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
)

/**
 * Extension point (not implemented in Phase 1): a read-only source of market data,
 * e.g. Binance public endpoints. Implementations must never require exchange login
 * or trading permissions.
 */
interface MarketDataProvider {
    /** Blocking call; run it off the main thread. */
    fun getCandles(symbol: String, interval: String, limit: Int): List<Candle>
}
