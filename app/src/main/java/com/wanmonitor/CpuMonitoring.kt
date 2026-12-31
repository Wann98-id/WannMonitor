package com.wanmonitor

import java.io.File

/**
 * Reads aggregate CPU counters from /proc/stat. This is a device-wide estimate,
 * not per-process CPU attribution.
 */
object CpuStatsReader {
    private data class Counters(
        val total: Long,
        val idle: Long
    )

    @Volatile private var previous: Counters? = null

    @Synchronized
    fun readUsagePercent(): Float? {
        return try {
            val line = File("/proc/stat").useLines { lines ->
                lines.firstOrNull { it.startsWith("cpu ") }
            } ?: return null

            val values = line.trim().split(Regex("\\s+")).drop(1)
                .mapNotNull { it.toLongOrNull() }
            if (values.size < 4) return null

            val idle = values[3] + (values.getOrNull(4) ?: 0L)
            val total = values.take(8).sum()
            val current = Counters(total = total, idle = idle)
            val old = previous
            previous = current

            if (old == null) return null
            val totalDelta = current.total - old.total
            val idleDelta = current.idle - old.idle
            if (totalDelta <= 0L || idleDelta < 0L || idleDelta > totalDelta) return null

            ((totalDelta - idleDelta).toDouble() * 100.0 / totalDelta.toDouble())
                .toFloat().coerceIn(0f, 100f)
        } catch (_: Exception) {
            null
        }
    }
}
