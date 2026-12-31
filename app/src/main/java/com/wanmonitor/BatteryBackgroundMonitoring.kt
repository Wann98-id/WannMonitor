package com.wanmonitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Periodic fallback sampler. Android WorkManager enforces a minimum interval
 * of 15 minutes for periodic work, and may defer execution under system limits.
 */
class BatterySnapshotWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val repository = BatteryHistoryRepository(applicationContext)
            repository.record(DeviceStatsReader.read(applicationContext))
            repository.recordNetwork(NetworkStatsReader.read())
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object BatteryMonitoringScheduler {
    private const val UNIQUE_WORK_NAME = "wann_monitor_battery_history"

    fun ensureScheduled(context: Context) {
        val request = PeriodicWorkRequestBuilder<BatterySnapshotWorker>(
            15, TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}

/**
 * Captures plug/unplug transitions even when the activity is not visible.
 * The receiver does only a short asynchronous Room write.
 */
class PowerConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val charging = when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> true
            Intent.ACTION_POWER_DISCONNECTED -> false
            else -> return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val stats = DeviceStatsReader.read(appContext).copy(isCharging = charging)
                BatteryHistoryRepository(appContext).record(stats)
            } catch (_: Exception) {
                // The next periodic sample or app refresh can recover the state.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
