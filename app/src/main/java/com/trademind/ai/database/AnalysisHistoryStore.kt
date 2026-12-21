package com.trademind.ai.database

/** One saved analysis. */
data class HistoryEntry(
    val symbol: String,
    val interval: String,
    val bias: String,
    val summary: String,
    val createdAtMs: Long
)

/** Local-only storage of past analysis summaries. */
interface AnalysisHistoryStore {
    fun save(entry: HistoryEntry)

    /** Newest first. */
    fun recent(limit: Int): List<HistoryEntry>
}
