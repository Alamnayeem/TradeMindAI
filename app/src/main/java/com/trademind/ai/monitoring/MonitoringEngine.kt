package com.trademind.ai.monitoring

/**
 * Extension point (not implemented in Phase 1): a start/stoppable background watcher
 * (for example "Live Monitor"). It must run inside a user-visible foreground service.
 */
interface MonitoringEngine {
    val isRunning: Boolean
    fun start()
    fun stop()
}
