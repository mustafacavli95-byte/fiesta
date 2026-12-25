package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {

    @Query("SELECT * FROM trip_meters WHERE isSimulated = :simulated ORDER BY isActive DESC, createdAtMs DESC")
    fun observeTripMeters(simulated: Boolean): Flow<List<TripMeterEntity>>

    @Query("SELECT * FROM trip_meters ORDER BY createdAtMs DESC")
    suspend fun getAllTripMetersOnce(): List<TripMeterEntity>

    @Query("SELECT * FROM trip_meters WHERE isActive = 1 AND isSimulated = :simulated LIMIT 1")
    suspend fun getActiveTripMeter(simulated: Boolean): TripMeterEntity?

    @Query("SELECT * FROM trip_meters WHERE id = :id LIMIT 1")
    suspend fun getTripMeterById(id: Long): TripMeterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTripMeter(trip: TripMeterEntity): Long

    @Update
    suspend fun updateTripMeter(trip: TripMeterEntity)

    @Query("UPDATE trip_meters SET isActive = 0, endedAtMs = COALESCE(endedAtMs, :nowMs) WHERE isActive = 1 AND isSimulated = :simulated")
    suspend fun deactivateAll(simulated: Boolean, nowMs: Long)

    @Query("DELETE FROM trip_meters WHERE id = :id")
    suspend fun deleteTripMeterById(id: Long)

    @Insert
    suspend fun insertSample(sample: TelemetrySampleEntity)

    @Query("SELECT COUNT(*) FROM telemetry_samples")
    fun observeSampleCount(): Flow<Long>

    @Query("SELECT * FROM telemetry_samples ORDER BY timestampMs ASC")
    suspend fun getAllSamplesOnce(): List<TelemetrySampleEntity>

    @Query("SELECT COUNT(*) FROM telemetry_samples WHERE isSimulated = :simulated")
    suspend fun countSamples(simulated: Boolean): Long

    @Query("DELETE FROM telemetry_samples WHERE timestampMs < :olderThanMs")
    suspend fun deleteSamplesOlderThan(olderThanMs: Long): Int

    @Query("SELECT * FROM daily_summaries WHERE isSimulated = :simulated ORDER BY dateKey DESC")
    fun observeDailySummaries(simulated: Boolean): Flow<List<DailySummaryEntity>>

    @Query("SELECT * FROM daily_summaries ORDER BY dateKey DESC")
    suspend fun getAllDailySummariesOnce(): List<DailySummaryEntity>

    @Query("SELECT * FROM daily_summaries WHERE dateKey = :dateKey AND isSimulated = :simulated LIMIT 1")
    suspend fun getDailySummary(dateKey: String, simulated: Boolean): DailySummaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailySummary(summary: DailySummaryEntity)
}
