package com.wanmonitor

import android.net.TrafficStats
import android.content.Context

data class NetworkCounters(
    val totalRxBytes: Long?,
    val totalTxBytes: Long?,
    val mobileRxBytes: Long?,
    val mobileTxBytes: Long?
) {
    val wifiRxBytes: Long? get() = subtractCounters(totalRxBytes, mobileRxBytes)
    val wifiTxBytes: Long? get() = subtractCounters(totalTxBytes, mobileTxBytes)
}

object NetworkStatsReader {
    private fun supported(value: Long): Long? =
        value.takeIf { it != TrafficStats.UNSUPPORTED && it >= 0L }

    fun read(): NetworkCounters {
        val totalRx = supported(TrafficStats.getTotalRxBytes())
        val totalTx = supported(TrafficStats.getTotalTxBytes())
        val mobileRx = supported(TrafficStats.getMobileRxBytes())
        val mobileTx = supported(TrafficStats.getMobileTxBytes())
        return NetworkCounters(totalRx, totalTx, mobileRx, mobileTx)
    }
}

private fun subtractCounters(total: Long?, mobile: Long?): Long? =
    if (total != null && mobile != null) (total - mobile).coerceAtLeast(0L) else null

fun formatNetworkBytes(bytes: Long?): String {
    if (bytes == null) return "Tidak tersedia"
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return if (unit == 0) "${value.toLong()} ${units[unit]}"
    else "%.2f %s".format(java.util.Locale.getDefault(), value, units[unit])
}
