package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * User-created tripmeter or recorded trip stored permanently in Room.
 * [isSimulated] strictly isolates simulator test sessions from real vehicle data.
 */
@Entity(tableName = "trip_meters")
data class TripMeterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val isActive: Boolean = false,
    val isSimulated: Boolean = false,
    /** Approximate distance computed by integrating vehicle speed over time (km). */
    val distanceKm: Double = 0.0,
    val totalDurationSec: Long = 0,
    val movingDurationSec: Long = 0,
    val idleDurationSec: Long = 0,
    val maxSpeedKmh: Int = 0,
    val maxCoolantTempC: Int? = null,
    /** Total consumed fuel (liters) accumulated during this tripmeter. */
    val fuelUsedLiters: Double = 0.0,
    /** Fuel calculation method used: "015E", "Tahmini", or "Veri yok". */
    val fuelMethod: String = "Veri yok",
    val calibrationFactor: Double = 1.0,
    val sampleCount: Long = 0
) {
    val avgSpeedTotalKmh: Double
        get() = if (totalDurationSec > 0) distanceKm / (totalDurationSec / 3600.0) else 0.0

    val avgSpeedMovingKmh: Double
        get() = if (movingDurationSec > 0) distanceKm / (movingDurationSec / 3600.0) else 0.0

    val avgConsumptionL100: Double?
        get() = if (distanceKm >= 0.05 && fuelUsedLiters > 0.0) {
            (fuelUsedLiters / distanceKm) * 100.0
        } else {
            null
        }
}

/**
 * Long-term timestamped telemetry measurement linked to a tripmeter.
 */
@Entity(
    tableName = "telemetry_samples",
    foreignKeys = [
        ForeignKey(
            entity = TripMeterEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("tripId"), Index("timestampMs")]
)
data class TelemetrySampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val timestampMs: Long,
    val isSimulated: Boolean,
    val rpm: Float? = null,
    val speedKmh: Int? = null,
    val coolantTempC: Int? = null,
    val intakeAirTempC: Int? = null,
    val mapKpa: Int? = null,
    val barometricKpa: Int? = null,
    val turboBoostBar: Float? = null,
    val engineLoadPct: Float? = null,
    val mafGps: Float? = null,
    val fuelRailBar: Float? = null,
    val fuelRateLph: Float? = null,
    val fuelMethod: String? = null,
    val batteryVoltageV: Float? = null
)

/**
 * Separate daily summary table so midnight-crossing drives split cleanly across dates.
 * Keyed by [dateKey] ("yyyy-MM-dd") + [isSimulated].
 */
@Entity(
    tableName = "daily_summaries",
    primaryKeys = ["dateKey", "isSimulated"]
)
data class DailySummaryEntity(
    val dateKey: String,
    val isSimulated: Boolean,
    val distanceKm: Double = 0.0,
    val totalDurationSec: Long = 0,
    val movingDurationSec: Long = 0,
    val idleDurationSec: Long = 0,
    val fuelUsedLiters: Double = 0.0,
    val maxSpeedKmh: Int = 0,
    val maxCoolantTempC: Int? = null
) {
    val avgConsumptionL100: Double?
        get() = if (distanceKm >= 0.05 && fuelUsedLiters > 0.0) {
            (fuelUsedLiters / distanceKm) * 100.0
        } else {
            null
        }
}
