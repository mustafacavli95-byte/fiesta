package com.example.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "fuel_fillups")
data class FuelFillUpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val odometerKm: Double,
    val liters: Double,
    val totalCostTl: Double,
    val isFullTank: Boolean,
    val isSimulated: Boolean,
    val note: String? = null
) {
    val pricePerLiterTl: Double
        get() = if (liters > 0.0) totalCostTl / liters else 0.0
}

@Dao
interface FuelFillUpDao {
    @Query("SELECT * FROM fuel_fillups WHERE isSimulated = :simulated ORDER BY odometerKm DESC, timestampMs DESC")
    fun observeAll(simulated: Boolean): Flow<List<FuelFillUpEntity>>

    @Query("SELECT * FROM fuel_fillups ORDER BY timestampMs ASC")
    suspend fun getAllOnce(): List<FuelFillUpEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FuelFillUpEntity): Long

    @Query("DELETE FROM fuel_fillups WHERE id = :id")
    suspend fun deleteById(id: Long)
}

data class FillUpInterval(
    val fillUpId: Long,
    val distanceKm: Double,
    val litersUsed: Double,
    val totalCostTl: Double,
    val realConsumptionL100: Double,
    val costPerKmTl: Double
)

data class FuelRealStats(
    val intervalsByFillUpId: Map<Long, FillUpInterval> = emptyMap(),
    val overallRealL100: Double? = null,
    val overallCostPerKmTl: Double? = null,
    val totalDistanceKm: Double = 0.0,
    val totalLiters: Double = 0.0,
    val totalCostTl: Double = 0.0,
    val suggestedCalibrationFactor: Double? = null
)

/**
 * Pure Kotlin diesel fuel math helpers (easily unit tested without Android).
 */
object FuelMath {
    /** Typical European EN590 diesel density in g/L used for mg/stroke injection formula. */
    const val DIESEL_DENSITY_G_PER_L = 835.0
    const val FIESTA_14_TDCI_CYLINDERS = 4

    /**
     * Tier 2 formula for a verified Ford Mode 22 fuel injection quantity PID (mg/stroke per cylinder):
     * L/h = (mgPerStroke * rpm * (cylinders / 2) * 60) / (density_g_per_L * 1000)
     * For 4 cylinders, 835 g/L: mg * rpm * 2 * 60 / 835000.
     */
    fun injectionMgPerStrokeToLph(
        mgPerStroke: Double,
        rpm: Double,
        cylinders: Int = FIESTA_14_TDCI_CYLINDERS,
        densityGPerL: Double = DIESEL_DENSITY_G_PER_L
    ): Double {
        if (mgPerStroke <= 0.0 || rpm <= 0.0) return 0.0
        val injectionsPerRev = cylinders / 2.0
        return (mgPerStroke * rpm * injectionsPerRev * 60.0) / (densityGPerL * 1000.0)
    }

    /**
     * Computes true full-tank-to-full-tank consumption intervals (including any partial fill-ups
     * logged in between two full fills) and proposes a calibration multiplier against OBD average.
     */
    fun computeFillUpStats(
        fillUps: List<FuelFillUpEntity>,
        obdAverageL100: Double? = null
    ): FuelRealStats {
        if (fillUps.isEmpty()) return FuelRealStats()
        val sorted = fillUps.sortedWith(compareBy<FuelFillUpEntity> { it.odometerKm }.thenBy { it.timestampMs })

        val intervals = mutableMapOf<Long, FillUpInterval>()
        var lastFullOdo: Double? = null
        var pendingLiters = 0.0
        var pendingCost = 0.0
        var totalIntervalDist = 0.0
        var totalIntervalLiters = 0.0
        var totalIntervalCost = 0.0

        for (item in sorted) {
            if (lastFullOdo == null) {
                if (item.isFullTank) {
                    lastFullOdo = item.odometerKm
                    pendingLiters = 0.0
                    pendingCost = 0.0
                }
                continue
            }

            pendingLiters += item.liters
            pendingCost += item.totalCostTl

            if (item.isFullTank) {
                val dist = item.odometerKm - lastFullOdo
                if (dist > 1.0 && pendingLiters > 0.0) {
                    val l100 = (pendingLiters / dist) * 100.0
                    val cpk = pendingCost / dist
                    intervals[item.id] = FillUpInterval(
                        fillUpId = item.id,
                        distanceKm = dist,
                        litersUsed = pendingLiters,
                        totalCostTl = pendingCost,
                        realConsumptionL100 = l100,
                        costPerKmTl = cpk
                    )
                    totalIntervalDist += dist
                    totalIntervalLiters += pendingLiters
                    totalIntervalCost += pendingCost
                }
                lastFullOdo = item.odometerKm
                pendingLiters = 0.0
                pendingCost = 0.0
            }
        }

        val overallL100 = if (totalIntervalDist > 1.0 && totalIntervalLiters > 0.0) {
            (totalIntervalLiters / totalIntervalDist) * 100.0
        } else {
            null
        }
        val overallCpk = if (totalIntervalDist > 1.0 && totalIntervalCost > 0.0) {
            totalIntervalCost / totalIntervalDist
        } else {
            null
        }

        val suggested = if (overallL100 != null && obdAverageL100 != null && obdAverageL100 > 1.0) {
            (overallL100 / obdAverageL100).coerceIn(0.5, 2.0)
        } else {
            null
        }

        return FuelRealStats(
            intervalsByFillUpId = intervals,
            overallRealL100 = overallL100,
            overallCostPerKmTl = overallCpk,
            totalDistanceKm = totalIntervalDist,
            totalLiters = totalIntervalLiters,
            totalCostTl = totalIntervalCost,
            suggestedCalibrationFactor = suggested
        )
    }
}
