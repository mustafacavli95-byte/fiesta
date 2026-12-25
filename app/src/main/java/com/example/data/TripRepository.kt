package com.example.data

import android.content.Context
import com.example.obd.LiveTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class StorageStats(
    val tripCount: Int = 0,
    val sampleCount: Long = 0,
    val dailyCount: Int = 0,
    val dbSizeBytes: Long = 0
)

/**
 * Pure Kotlin trip math helper (easy to unit test without Android).
 */
object TripMath {
    const val DIESEL_IDLE_LPH_ESTIMATE = 0.55 // 1.4 TDCi typical idle estimate (explicitly tagged "Tahmini")

    /**
     * Estimates fuel flow in L/h when PID 015E is NOT supported.
     * Transparently tagged as "Tahmini" everywhere in UI and exports.
     */
    fun estimateDieselFuelLph(telemetry: LiveTelemetry): Pair<Double, String> {
        // Tier 1: Real OBD PID 015E
        telemetry.fuelRateLph?.takeIf { it >= 0f }?.let {
            return it.toDouble() to "015E"
        }

        // Tier 3: Conservative 1.4 TDCi estimated model (Tier 2 Mode 22 comes in Stage 9)
        val rpm = telemetry.rpm ?: return 0.0 to "Veri yok"
        if (rpm < 250f) return 0.0 to "015E"
        val load = (telemetry.engineLoadPct ?: 22f).coerceIn(5f, 100f)
        val estimatedLph = (DIESEL_IDLE_LPH_ESTIMATE + (rpm / 1000.0) * (load / 100.0) * 1.95)
            .coerceIn(0.35, 16.0)
        return estimatedLph to "Tahmini"
    }

    /**
     * Splits a duration delta [prevMs..nowMs] across calendar days so midnight-crossing
     * trips attribute distance, duration, and fuel to the exact days they occurred on.
     */
    fun splitAcrossMidnight(prevMs: Long, nowMs: Long): List<Pair<String, Double>> {
        if (nowMs <= prevMs) return emptyList()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val total = (nowMs - prevMs).toDouble()
        val results = mutableListOf<Pair<String, Double>>()

        var cursor = prevMs
        val cal = Calendar.getInstance()
        while (cursor < nowMs) {
            cal.timeInMillis = cursor
            val dateKey = fmt.format(Date(cursor))
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.DAY_OF_MONTH, 1)
            val nextMidnight = cal.timeInMillis
            val segmentEnd = minOf(nowMs, nextMidnight)
            val fraction = (segmentEnd - cursor).toDouble() / total
            results.add(dateKey to fraction)
            cursor = segmentEnd
        }
        return results
    }
}

class TripRepository(
    private val context: Context,
    private val dao: TripDao
) {
    fun observeTripMeters(simulated: Boolean): Flow<List<TripMeterEntity>> =
        dao.observeTripMeters(simulated)

    fun observeDailySummaries(simulated: Boolean): Flow<List<DailySummaryEntity>> =
        dao.observeDailySummaries(simulated)

    fun observeSampleCount(): Flow<Long> = dao.observeSampleCount()

    suspend fun createAndStartTripMeter(name: String, simulated: Boolean): Long {
        val now = System.currentTimeMillis()
        dao.deactivateAll(simulated = simulated, nowMs = now)
        val entity = TripMeterEntity(
            name = name.trim().ifEmpty { "Tripmetre" },
            createdAtMs = now,
            startedAtMs = now,
            isActive = true,
            isSimulated = simulated
        )
        return dao.insertTripMeter(entity)
    }

    suspend fun stopTripMeter(id: Long) {
        val trip = dao.getTripMeterById(id) ?: return
        dao.updateTripMeter(
            trip.copy(isActive = false, endedAtMs = System.currentTimeMillis())
        )
    }

    suspend fun activateTripMeter(id: Long, simulated: Boolean) {
        val now = System.currentTimeMillis()
        dao.deactivateAll(simulated = simulated, nowMs = now)
        val trip = dao.getTripMeterById(id) ?: return
        dao.updateTripMeter(trip.copy(isActive = true, endedAtMs = null))
    }

    suspend fun resetTripMeter(id: Long) {
        val trip = dao.getTripMeterById(id) ?: return
        val now = System.currentTimeMillis()
        dao.updateTripMeter(
            trip.copy(
                startedAtMs = now,
                endedAtMs = if (trip.isActive) null else now,
                distanceKm = 0.0,
                totalDurationSec = 0,
                movingDurationSec = 0,
                idleDurationSec = 0,
                maxSpeedKmh = 0,
                maxCoolantTempC = null,
                fuelUsedLiters = 0.0,
                fuelMethod = "Veri yok",
                sampleCount = 0
            )
        )
    }

    suspend fun deleteTripMeter(id: Long) {
        dao.deleteTripMeterById(id)
    }

    suspend fun recordTelemetryTick(
        prevMs: Long,
        nowMs: Long,
        telemetry: LiveTelemetry,
        simulated: Boolean,
        saveRawSample: Boolean,
        calibrationFactor: Double = 1.0
    ) {
        val active = dao.getActiveTripMeter(simulated) ?: return
        val deltaSec = ((nowMs - prevMs) / 1000.0).coerceIn(0.0, 5.0)
        if (deltaSec <= 0.0) return

        val safeFactor = calibrationFactor.coerceIn(0.5, 2.0)
        val speed = telemetry.speedKmh ?: 0
        val isMoving = speed >= 3
        val rpmRunning = (telemetry.rpm ?: 0f) > 250f
        val deltaKm = (speed * deltaSec) / 3600.0
        val (rawLph, method) = TripMath.estimateDieselFuelLph(telemetry)
        val lph = rawLph * safeFactor
        val deltaFuelL = (lph * deltaSec) / 3600.0

        val deltaTotalSec = deltaSec.toLong().coerceAtLeast(1L)
        val deltaMovingSec = if (isMoving) deltaTotalSec else 0L
        val deltaIdleSec = if (!isMoving && rpmRunning) deltaTotalSec else 0L

        val updatedMaxCoolant = when {
            telemetry.coolantTempC == null -> active.maxCoolantTempC
            active.maxCoolantTempC == null -> telemetry.coolantTempC
            else -> maxOf(active.maxCoolantTempC, telemetry.coolantTempC)
        }

        val updatedTrip = active.copy(
            distanceKm = active.distanceKm + deltaKm,
            totalDurationSec = active.totalDurationSec + deltaTotalSec,
            movingDurationSec = active.movingDurationSec + deltaMovingSec,
            idleDurationSec = active.idleDurationSec + deltaIdleSec,
            maxSpeedKmh = maxOf(active.maxSpeedKmh, speed),
            maxCoolantTempC = updatedMaxCoolant,
            fuelUsedLiters = active.fuelUsedLiters + deltaFuelL,
            fuelMethod = if (method == "015E" || active.fuelMethod == "Veri yok") method else active.fuelMethod,
            calibrationFactor = safeFactor,
            sampleCount = if (saveRawSample) active.sampleCount + 1 else active.sampleCount
        )
        dao.updateTripMeter(updatedTrip)

        // Update midnight-split daily summary
        val daySlices = TripMath.splitAcrossMidnight(prevMs, nowMs)
        for ((dateKey, fraction) in daySlices) {
            val existing = dao.getDailySummary(dateKey, simulated)
            val updatedDayMaxCoolant = when {
                telemetry.coolantTempC == null -> existing?.maxCoolantTempC
                existing?.maxCoolantTempC == null -> telemetry.coolantTempC
                else -> maxOf(existing.maxCoolantTempC, telemetry.coolantTempC)
            }
            val next = if (existing == null) {
                DailySummaryEntity(
                    dateKey = dateKey,
                    isSimulated = simulated,
                    distanceKm = deltaKm * fraction,
                    totalDurationSec = (deltaTotalSec * fraction).toLong(),
                    movingDurationSec = (deltaMovingSec * fraction).toLong(),
                    idleDurationSec = (deltaIdleSec * fraction).toLong(),
                    fuelUsedLiters = deltaFuelL * fraction,
                    maxSpeedKmh = speed,
                    maxCoolantTempC = telemetry.coolantTempC
                )
            } else {
                existing.copy(
                    distanceKm = existing.distanceKm + deltaKm * fraction,
                    totalDurationSec = existing.totalDurationSec + (deltaTotalSec * fraction).toLong(),
                    movingDurationSec = existing.movingDurationSec + (deltaMovingSec * fraction).toLong(),
                    idleDurationSec = existing.idleDurationSec + (deltaIdleSec * fraction).toLong(),
                    fuelUsedLiters = existing.fuelUsedLiters + deltaFuelL * fraction,
                    maxSpeedKmh = maxOf(existing.maxSpeedKmh, speed),
                    maxCoolantTempC = updatedDayMaxCoolant
                )
            }
            dao.upsertDailySummary(next)
        }

        if (saveRawSample) {
            dao.insertSample(
                TelemetrySampleEntity(
                    tripId = active.id,
                    timestampMs = nowMs,
                    isSimulated = simulated,
                    rpm = telemetry.rpm,
                    speedKmh = telemetry.speedKmh,
                    coolantTempC = telemetry.coolantTempC,
                    intakeAirTempC = telemetry.intakeAirTempC,
                    mapKpa = telemetry.mapKpa,
                    barometricKpa = telemetry.barometricKpa,
                    turboBoostBar = telemetry.turboBoostBar,
                    engineLoadPct = telemetry.engineLoadPct,
                    mafGps = telemetry.mafGps,
                    fuelRailBar = telemetry.fuelRailBar,
                    fuelRateLph = telemetry.fuelRateLph,
                    fuelMethod = method,
                    batteryVoltageV = telemetry.batteryVoltageV
                )
            )
        }
    }

    suspend fun getAllTripsForExport(): List<TripMeterEntity> = dao.getAllTripMetersOnce()
    suspend fun getAllDailyForExport(): List<DailySummaryEntity> = dao.getAllDailySummariesOnce()
    suspend fun getAllSamplesForExport(): List<TelemetrySampleEntity> = dao.getAllSamplesOnce()

    suspend fun cleanupOldSamples(daysToKeep: Int): Int = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - (daysToKeep.toLong() * 86_400_000L)
        dao.deleteSamplesOlderThan(cutoff)
    }

    suspend fun restoreFromBackup(
        backup: ParsedBackupData,
        fuelDao: FuelFillUpDao
    ) = withContext(Dispatchers.IO) {
        backup.trips.forEach { dao.insertTripMeter(it) }
        backup.days.forEach { dao.upsertDailySummary(it) }
        backup.fillUps.forEach { fuelDao.insert(it) }
        backup.samples.forEach { sample ->
            runCatching { dao.insertSample(sample) }
        }
    }

    suspend fun getStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val trips = dao.getAllTripMetersOnce()
        val days = dao.getAllDailySummariesOnce()
        val samples = dao.countSamples(false) + dao.countSamples(true)
        val dbFile = context.getDatabasePath(FiestaDatabase.DB_NAME)
        val walFile = File(dbFile.absolutePath + "-wal")
        val shmFile = File(dbFile.absolutePath + "-shm")
        val size = (if (dbFile.exists()) dbFile.length() else 0L) +
            (if (walFile.exists()) walFile.length() else 0L) +
            (if (shmFile.exists()) shmFile.length() else 0L)
        StorageStats(
            tripCount = trips.size,
            sampleCount = samples,
            dailyCount = days.size,
            dbSizeBytes = size
        )
    }
}
