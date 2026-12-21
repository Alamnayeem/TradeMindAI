package com.trademind.ai.monitoring

/** A start/stoppable background watcher. The default implementation is [LiveMonitor]. */
interface MonitoringEngine {
    val isRunning: Boolean
    fun start()
    fun stop()
}
