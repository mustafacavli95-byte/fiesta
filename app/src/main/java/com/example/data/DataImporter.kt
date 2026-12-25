package com.example.data

import com.example.obd.ObdPidCatalog
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ParsedBackupData(
    val format: String,
    val trips: List<TripMeterEntity>,
    val days: List<DailySummaryEntity>,
    val samples: List<TelemetrySampleEntity>,
    val fillUps: List<FuelFillUpEntity>
)

/**
 * Pure-Kotlin JSON backup importer (compatible with v1 and v2 backups)
 * and VIN-masking text log formatter.
 */
object DataImporter {

    private val vinCandidateRegex = Regex("\\b[A-HJ-NPR-Z0-9]{17}\\b")
    private val logDateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun parseJsonBackup(jsonText: String): Result<ParsedBackupData> = runCatching {
        val root = JSONObject(jsonText)
        val format = root.optString("format", "")
        require(format == "fiesta_obd_backup_v1" || format == "fiesta_obd_backup_v2") {
            "Geçersiz yedek biçimi: $format"
        }

        val trips = mutableListOf<TripMeterEntity>()
        val tripsArr = root.optJSONArray("tripMeters")
        if (tripsArr != null) {
            for (i in 0 until tripsArr.length()) {
                val obj = tripsArr.getJSONObject(i)
                trips.add(
                    TripMeterEntity(
                        id = obj.getLong("id"),
                        name = obj.optString("name", "Yolculuk sayacı"),
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                        startedAtMs = obj.optLong("startedAtMs", System.currentTimeMillis()),
                        endedAtMs = if (obj.isNull("endedAtMs")) null else obj.optLong("endedAtMs"),
                        isActive = false, // Restored trips start paused to avoid accidental overwrites
                        isSimulated = obj.optBoolean("isSimulated", false),
                        distanceKm = obj.optDouble("distanceKm", 0.0),
                        totalDurationSec = obj.optLong("totalDurationSec", 0L),
                        movingDurationSec = obj.optLong("movingDurationSec", 0L),
                        idleDurationSec = obj.optLong("idleDurationSec", 0L),
                        maxSpeedKmh = obj.optInt("maxSpeedKmh", 0),
                        maxCoolantTempC = if (obj.isNull("maxCoolantTempC")) null else obj.optInt("maxCoolantTempC"),
                        fuelUsedLiters = obj.optDouble("fuelUsedLiters", 0.0),
                        fuelMethod = obj.optString("fuelMethod", "Tahmini"),
                        calibrationFactor = obj.optDouble("calibrationFactor", 1.0),
                        sampleCount = obj.optLong("sampleCount", 0L)
                    )
                )
            }
        }

        val days = mutableListOf<DailySummaryEntity>()
        val daysArr = root.optJSONArray("dailySummaries")
        if (daysArr != null) {
            for (i in 0 until daysArr.length()) {
                val obj = daysArr.getJSONObject(i)
                days.add(
                    DailySummaryEntity(
                        dateKey = obj.getString("dateKey"),
                        isSimulated = obj.optBoolean("isSimulated", false),
                        distanceKm = obj.optDouble("distanceKm", 0.0),
                        totalDurationSec = obj.optLong("totalDurationSec", 0L),
                        movingDurationSec = obj.optLong("movingDurationSec", 0L),
                        idleDurationSec = obj.optLong("idleDurationSec", 0L),
                        fuelUsedLiters = obj.optDouble("fuelUsedLiters", 0.0),
                        maxSpeedKmh = obj.optInt("maxSpeedKmh", 0),
                        maxCoolantTempC = if (obj.isNull("maxCoolantTempC")) null else obj.optInt("maxCoolantTempC")
                    )
                )
            }
        }

        val samples = mutableListOf<TelemetrySampleEntity>()
        val samplesArr = root.optJSONArray("samples")
        if (samplesArr != null) {
            for (i in 0 until samplesArr.length()) {
                val obj = samplesArr.getJSONObject(i)
                samples.add(
                    TelemetrySampleEntity(
                        id = 0, // Let Room auto-assign ID cleanly if re-importing
                        tripId = obj.getLong("tripId"),
                        timestampMs = obj.optLong("timestampMs", System.currentTimeMillis()),
                        isSimulated = obj.optBoolean("isSimulated", false),
                        rpm = if (obj.isNull("rpm")) null else obj.optDouble("rpm").toFloat(),
                        speedKmh = if (obj.isNull("speedKmh")) null else obj.optInt("speedKmh"),
                        coolantTempC = if (obj.isNull("coolantTempC")) null else obj.optInt("coolantTempC"),
                        intakeAirTempC = if (obj.isNull("intakeAirTempC")) null else obj.optInt("intakeAirTempC"),
                        mapKpa = if (obj.isNull("mapKpa")) null else obj.optInt("mapKpa"),
                        barometricKpa = if (obj.isNull("barometricKpa")) null else obj.optInt("barometricKpa"),
                        turboBoostBar = if (obj.isNull("turboBoostBar")) null else obj.optDouble("turboBoostBar").toFloat(),
                        engineLoadPct = if (obj.isNull("engineLoadPct")) null else obj.optDouble("engineLoadPct").toFloat(),
                        mafGps = if (obj.isNull("mafGps")) null else obj.optDouble("mafGps").toFloat(),
                        fuelRailBar = if (obj.isNull("fuelRailBar")) null else obj.optDouble("fuelRailBar").toFloat(),
                        fuelRateLph = if (obj.isNull("fuelRateLph")) null else obj.optDouble("fuelRateLph").toFloat(),
                        fuelMethod = if (obj.isNull("fuelMethod")) null else obj.optString("fuelMethod"),
                        batteryVoltageV = if (obj.isNull("batteryVoltageV")) null else obj.optDouble("batteryVoltageV").toFloat()
                    )
                )
            }
        }

        val fillUps = mutableListOf<FuelFillUpEntity>()
        val fillArr = root.optJSONArray("fuelFillUps")
        if (fillArr != null) {
            for (i in 0 until fillArr.length()) {
                val obj = fillArr.getJSONObject(i)
                fillUps.add(
                    FuelFillUpEntity(
                        id = obj.optLong("id", 0L),
                        timestampMs = obj.optLong("timestampMs", System.currentTimeMillis()),
                        odometerKm = obj.optDouble("odometerKm", 0.0),
                        liters = obj.optDouble("liters", 0.0),
                        totalCostTl = obj.optDouble("totalCostTl", 0.0),
                        isFullTank = obj.optBoolean("isFullTank", false),
                        isSimulated = obj.optBoolean("isSimulated", false),
                        note = if (obj.isNull("note")) null else obj.optString("note")
                    )
                )
            }
        }

        ParsedBackupData(
            format = format,
            trips = trips,
            days = days,
            samples = samples,
            fillUps = fillUps
        )
    }

    /**
     * Masks any 17-character VIN inside log text when privacy toggle is enabled.
     */
    fun maskVinsInText(text: String, knownVin: String? = null): String {
        var result = text
        if (!knownVin.isNullOrBlank() && knownVin.length >= 10) {
            result = result.replace(knownVin, ObdPidCatalog.maskVin(knownVin), ignoreCase = true)
        }
        return vinCandidateRegex.replace(result) { match ->
            ObdPidCatalog.maskVin(match.value)
        }
    }

    fun formatErrorLogExport(
        logs: List<RawObdLogEntity>,
        maskVin: Boolean,
        knownVin: String? = null
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Fiesta OBD — Hata ve İletişim Günlüğü")
        sb.appendLine("Kayıt sayısı: ${logs.size} | Şasi numarası gizleme: ${if (maskVin) "AÇIK" else "KAPALI"}")
        sb.appendLine("--------------------------------------------------")
        for (log in logs) {
            val tag = if (log.isSimulated) "[DENEME]" else "[ARAÇ]"
            val err = log.errorType?.let { " | HATA=$it" } ?: ""
            val rawResp = if (maskVin) maskVinsInText(log.response, knownVin) else log.response
            sb.appendLine("${logDateFmt.format(Date(log.timestampMs))} $tag GÖNDERİLEN=${log.command} -> YANIT=${rawResp}$err")
        }
        return sb.toString()
    }
}
