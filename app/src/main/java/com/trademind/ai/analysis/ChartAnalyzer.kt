package com.trademind.ai.analysis

import com.trademind.ai.market.Candle

/** Result of a technical analysis run. */
data class AnalysisResult(val summary: String)

/**
 * Extension point (not implemented in Phase 1): turns candles into a technical analysis result.
 * Multi-timeframe analysis would call this once per timeframe.
 */
interface ChartAnalyzer {
    fun analyze(symbol: String, interval: String, candles: List<Candle>): AnalysisResult
}
