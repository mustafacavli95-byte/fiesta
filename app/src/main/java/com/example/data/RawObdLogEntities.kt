package com.example.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "raw_obd_logs")
data class RawObdLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val command: String,
    val response: String,
    val errorType: String? = null,
    val isSimulated: Boolean = false
)

@Dao
interface RawObdLogDao {
    @Query("SELECT * FROM raw_obd_logs ORDER BY timestampMs DESC LIMIT 200")
    fun observeRecent(): Flow<List<RawObdLogEntity>>

    @Query("SELECT COUNT(*) FROM raw_obd_logs")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM raw_obd_logs ORDER BY timestampMs ASC")
    suspend fun getAllOnce(): List<RawObdLogEntity>

    @Insert
    suspend fun insert(log: RawObdLogEntity)

    @Query("DELETE FROM raw_obd_logs WHERE id NOT IN (SELECT id FROM raw_obd_logs ORDER BY timestampMs DESC LIMIT :keepLimit)")
    suspend fun trimToLimit(keepLimit: Int = 1000)

    @Query("DELETE FROM raw_obd_logs")
    suspend fun clearAll()
}
