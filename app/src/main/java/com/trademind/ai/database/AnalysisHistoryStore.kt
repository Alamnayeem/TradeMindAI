package com.trademind.ai.database

/**
 * Extension point (not implemented in Phase 1): local-only storage of past analysis summaries
 * (e.g. Room). Phase 1 stores nothing except three appearance settings in SharedPreferences.
 */
interface AnalysisHistoryStore {
    fun save(symbol: String, summary: String, createdAtMs: Long)
    fun recent(limit: Int): List<Pair<String, String>>
}
