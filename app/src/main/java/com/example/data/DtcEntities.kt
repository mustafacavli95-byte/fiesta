package com.example.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Persistent DTC history record stored across app updates and Mode 04 clears.
 * Status values: "aktif", "bekleyen", "kalici", "silinmis", "tekrar_etmis".
 */
@Entity(
    tableName = "dtc_records",
    primaryKeys = ["code", "isSimulated"]
)
data class DtcRecordEntity(
    val code: String,
    val isSimulated: Boolean,
    val kind: String, // "kayitli" (03), "bekleyen" (07), "kalici" (0A)
    val descriptionTr: String,
    val isKnownDescription: Boolean,
    val status: String,
    val firstSeenMs: Long,
    val lastSeenMs: Long,
    val clearedAtMs: Long? = null,
    val estimatedKm: Double? = null,
    val freezeFrameSummary: String? = null
)

@Dao
interface DtcDao {
    @Query("SELECT * FROM dtc_records WHERE isSimulated = :simulated ORDER BY lastSeenMs DESC")
    fun observeAll(simulated: Boolean): Flow<List<DtcRecordEntity>>

    @Query("SELECT * FROM dtc_records WHERE isSimulated = :simulated")
    suspend fun getAllOnce(simulated: Boolean): List<DtcRecordEntity>

    @Query("SELECT * FROM dtc_records WHERE code = :code AND isSimulated = :simulated LIMIT 1")
    suspend fun find(code: String, simulated: Boolean): DtcRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: DtcRecordEntity)

    @Update
    suspend fun update(record: DtcRecordEntity)
}
