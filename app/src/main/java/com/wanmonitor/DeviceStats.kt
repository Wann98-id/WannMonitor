package com.wanmonitor

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.app.ActivityManager
import android.os.StatFs

data class DeviceStats(
    val batteryPercent: Int?,
    val batteryTemperatureC: Float?,
    val isCharging: Boolean?,
    val ramUsedBytes: Long?,
    val ramTotalBytes: Long?,
    val storageUsedBytes: Long?,
    val storageTotalBytes: Long?
)

object DeviceStatsReader {
    fun read(context: Context): DeviceStats {
        val batteryIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPercent = if (level >= 0 && scale > 0) {
            (level * 100f / scale).toInt().coerceIn(0, 100)
        } else null

        val rawTemperature = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val batteryTemperature = if (rawTemperature > 0) rawTemperature / 10f else null

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING,
            BatteryManager.BATTERY_STATUS_FULL -> true
            BatteryManager.BATTERY_STATUS_DISCHARGING,
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> false
            else -> null
        }

        val memoryManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        memoryManager.getMemoryInfo(memoryInfo)
        val ramTotal = memoryInfo.totalMem.takeIf { it > 0L }
        val ramUsed = ramTotal?.let { (it - memoryInfo.availMem).coerceAtLeast(0L) }

        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        val storageTotal = stat.totalBytes.takeIf { it > 0L }
        val storageUsed = storageTotal?.let { (it - stat.availableBytes).coerceAtLeast(0L) }

        return DeviceStats(
            batteryPercent = batteryPercent,
            batteryTemperatureC = batteryTemperature,
            isCharging = charging,
            ramUsedBytes = ramUsed,
            ramTotalBytes = ramTotal,
            storageUsedBytes = storageUsed,
            storageTotalBytes = storageTotal
        )
    }
}
