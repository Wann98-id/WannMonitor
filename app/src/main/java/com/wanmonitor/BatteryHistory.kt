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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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

@Entity(tableName = "cpu_samples")
data class CpuSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordedAt: Long,
    val usagePercent: Float
)

@Entity(tableName = "network_samples")
data class NetworkSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordedAt: Long,
    val totalRxBytes: Long?,
    val totalTxBytes: Long?,
    val mobileRxBytes: Long?,
    val mobileTxBytes: Long?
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

    @Insert
    suspend fun insertCpuSample(sample: CpuSampleEntity)

    @Query("SELECT * FROM cpu_samples ORDER BY recordedAt DESC LIMIT 120")
    suspend fun getRecentCpuSamples(): List<CpuSampleEntity>

    @Insert
    suspend fun insertNetworkSample(sample: NetworkSampleEntity)

    @Query("SELECT * FROM network_samples ORDER BY recordedAt DESC LIMIT 2")
    suspend fun getLatestNetworkSamples(): List<NetworkSampleEntity>

    @Query("SELECT * FROM network_samples ORDER BY recordedAt DESC LIMIT 60")
    suspend fun getRecentNetworkSamples(): List<NetworkSampleEntity>
}

@Database(
    entities = [BatterySampleEntity::class, ChargingSessionEntity::class, NetworkSampleEntity::class, CpuSampleEntity::class],
    version = 3,
    exportSchema = false
)
abstract class WannMonitorDatabase : RoomDatabase() {
    abstract fun batteryHistoryDao(): BatteryHistoryDao

    companion object {
        @Volatile private var INSTANCE: WannMonitorDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS network_samples (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "recordedAt INTEGER NOT NULL, " +
                        "totalRxBytes INTEGER, totalTxBytes INTEGER, " +
                        "mobileRxBytes INTEGER, mobileTxBytes INTEGER)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS cpu_samples (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "recordedAt INTEGER NOT NULL, usagePercent REAL NOT NULL)"
                )
            }
        }

        fun getInstance(context: Context): WannMonitorDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WannMonitorDatabase::class.java,
                    "wann_monitor.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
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

    suspend fun recordCpuUsage(usagePercent: Float, recordedAt: Long = System.currentTimeMillis()) {
        if (!usagePercent.isFinite() || usagePercent !in 0f..100f) return
        dao.insertCpuSample(CpuSampleEntity(recordedAt = recordedAt, usagePercent = usagePercent))
    }

    suspend fun recentCpuSamples(): List<CpuSampleEntity> = dao.getRecentCpuSamples()

    suspend fun recordNetwork(counters: NetworkCounters, recordedAt: Long = System.currentTimeMillis()) {
        dao.insertNetworkSample(
            NetworkSampleEntity(
                recordedAt = recordedAt,
                totalRxBytes = counters.totalRxBytes,
                totalTxBytes = counters.totalTxBytes,
                mobileRxBytes = counters.mobileRxBytes,
                mobileTxBytes = counters.mobileTxBytes
            )
        )
    }

    suspend fun recentSamples(): List<BatterySampleEntity> = dao.getRecentSamples()

    suspend fun recentSessions(): List<ChargingSessionEntity> = dao.getRecentSessions()

    suspend fun latestNetworkSamples(): List<NetworkSampleEntity> = dao.getLatestNetworkSamples()

    suspend fun recentNetworkSamples(): List<NetworkSampleEntity> = dao.getRecentNetworkSamples()
}
