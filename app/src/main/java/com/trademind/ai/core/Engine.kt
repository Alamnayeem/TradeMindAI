package com.trademind.ai.core

import android.content.Context
import com.trademind.ai.ai.AssistantRouter
import com.trademind.ai.ai.GeminiProvider
import com.trademind.ai.ai.OfflineAssistant
import com.trademind.ai.analysis.ChartAnalyzer
import com.trademind.ai.analysis.MultiTimeframeEngine
import com.trademind.ai.analysis.TechnicalAnalyzer
import com.trademind.ai.database.AlertRepository
import com.trademind.ai.database.AnalysisHistory
import com.trademind.ai.database.WatchlistRepository
import com.trademind.ai.market.BinanceMarketData
import com.trademind.ai.market.MarketDataProvider
import com.trademind.ai.settings.SettingsRepository
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** One place that wires the modules together. All network work runs on [executor]. */
class Engine private constructor(context: Context) {

    val appContext: Context = context.applicationContext
    val settings = SettingsRepository(appContext)
    val market: MarketDataProvider = BinanceMarketData()
    val analyzer: ChartAnalyzer = TechnicalAnalyzer()
    val mtf = MultiTimeframeEngine(market, analyzer)
    val watchlist = WatchlistRepository(appContext)
    val alerts = AlertRepository(appContext)
    val history = AnalysisHistory(appContext)
    val gemini = GeminiProvider(settings)
    val executor: ExecutorService = Executors.newFixedThreadPool(4)

    val offline: OfflineAssistant by lazy { OfflineAssistant(this) }
    val assistant: AssistantRouter by lazy { AssistantRouter(this) }

    companion object {
        @Volatile
        private var instance: Engine? = null

        fun get(context: Context): Engine =
            instance ?: synchronized(this) {
                instance ?: Engine(context).also { instance = it }
            }
    }
}
