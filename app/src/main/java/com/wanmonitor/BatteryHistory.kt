package com.wanmonitor

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "battery_samples")
data class BatterySampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordedAt: Long,
    val batteryPercent: Int,
    val temperatureC: Float?,
    val isCharging: Boolean
)

@Entity(tableName = "charging_sessions")
data class ChargingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long?,
    val startBatteryPercent: Int?,
    val endBatteryPercent: Int?
)

@Dao
interface BatteryHistoryDao {
    @Insert
    suspend fun insertSample(sample: BatterySampleEntity)

    @Insert
    suspend fun insertSession(session: ChargingSessionEntity)

    @Query("SELECT * FROM charging_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getOpenSession(): ChargingSessionEntity?

    @Query("UPDATE charging_sessions SET endedAt = :endedAt, endBatteryPercent = :endPercent WHERE id = :sessionId")
    suspend fun closeSession(sessionId: Long, endedAt: Long, endPercent: Int?)

    @Query("SELECT * FROM battery_samples ORDER BY recordedAt DESC LIMIT 120")
    suspend fun getRecentSamples(): List<BatterySampleEntity>

    @Query("SELECT * FROM charging_sessions ORDER BY startedAt DESC LIMIT 30")
    suspend fun getRecentSessions(): List<ChargingSessionEntity>
}

@Database(
    entities = [BatterySampleEntity::class, ChargingSessionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class WannMonitorDatabase : RoomDatabase() {
    abstract fun batteryHistoryDao(): BatteryHistoryDao

    companion object {
        @Volatile private var INSTANCE: WannMonitorDatabase? = null

        fun getInstance(context: Context): WannMonitorDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WannMonitorDatabase::class.java,
                    "wann_monitor.db"
                ).build().also { INSTANCE = it }
            }
    }
}

class BatteryHistoryRepository(context: Context) {
    private val dao = WannMonitorDatabase.getInstance(context).batteryHistoryDao()

    suspend fun record(stats: DeviceStats, recordedAt: Long = System.currentTimeMillis()) {
        val percent = stats.batteryPercent ?: return
        val charging = stats.isCharging ?: return

        dao.insertSample(
            BatterySampleEntity(
                recordedAt = recordedAt,
                batteryPercent = percent,
                temperatureC = stats.batteryTemperatureC,
                isCharging = charging
            )
        )

        val openSession = dao.getOpenSession()
        if (charging && openSession == null) {
            dao.insertSession(
                ChargingSessionEntity(
                    startedAt = recordedAt,
                    endedAt = null,
                    startBatteryPercent = percent,
                    endBatteryPercent = null
                )
            )
        } else if (!charging && openSession != null) {
            dao.closeSession(openSession.id, recordedAt, percent)
        }
    }

    suspend fun recentSamples(): List<BatterySampleEntity> = dao.getRecentSamples()

    suspend fun recentSessions(): List<ChargingSessionEntity> = dao.getRecentSessions()
}
