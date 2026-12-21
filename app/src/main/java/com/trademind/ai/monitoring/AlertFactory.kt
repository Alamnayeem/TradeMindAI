package com.trademind.ai.monitoring

import com.trademind.ai.analysis.formatPrice
import com.trademind.ai.core.Engine
import com.trademind.ai.market.Symbols
import java.util.UUID

/** Validates user input and builds an [AlertRule]. Throws IllegalArgumentException with a readable message. */
object AlertFactory {

    fun create(engine: Engine, symbolInput: String?, type: String?, value: Double?, interval: String?): AlertRule {
        val symbol = Symbols.toPair(symbolInput) ?: throw IllegalArgumentException("Enter a coin symbol like BTC")
        if (type == null || type !in AlertTypes.ALL) throw IllegalArgumentException("Choose an alert type")
        val tf = if (Symbols.isInterval(interval)) interval!! else "15m"

        var v = 0.0
        if (type != AlertTypes.SIGNAL_FLIP) {
            if (value == null || value.isNaN() || value <= 0.0) throw IllegalArgumentException("Enter a number above 0")
            v = value
        }
        if (AlertTypes.isRsi(type) && v > 100.0) throw IllegalArgumentException("RSI must be between 0 and 100")

        if (AlertTypes.isPrice(type)) {
            val price = try {
                engine.market.getPrice(symbol)
            } catch (e: com.trademind.ai.market.MarketDataException) {
                throw IllegalArgumentException("$symbol was not found on Binance spot")
            }
            if (type == AlertTypes.PRICE_ABOVE && price >= v) {
                throw IllegalArgumentException("$symbol is already at ${formatPrice(price)}, above ${formatPrice(v)}")
            }
            if (type == AlertTypes.PRICE_BELOW && price <= v) {
                throw IllegalArgumentException("$symbol is already at ${formatPrice(price)}, below ${formatPrice(v)}")
            }
        }
        return AlertRule(UUID.randomUUID().toString().take(8), symbol, type, v, tf, true, 0L, "")
    }
}
