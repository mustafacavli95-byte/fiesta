package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports Room archive records in two formats:
 * 1) ZIP of Turkish-Excel-friendly CSVs (UTF-8 BOM, ';' delimiter, ',' decimal separator)
 * 2) Full JSON backup for long-term archiving
 */
object DataExporter {

    private const val UTF8_BOM = "\uFEFF"
    private val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun formatDecimalTr(value: Double?, decimals: Int = 2): String {
        if (value == null) return ""
        return "%.${decimals}f".format(Locale.US, value).replace('.', ',')
    }

    fun formatDecimalTr(value: Float?, decimals: Int = 2): String {
        if (value == null) return ""
        return "%.${decimals}f".format(Locale.US, value).replace('.', ',')
    }

    private fun escapeCsv(text: String?): String {
        if (text == null) return ""
        val sanitized = text.replace("\"", "\"\"")
        return if (sanitized.contains(';') || sanitized.contains('\n') || sanitized.contains('"')) {
            "\"$sanitized\""
        } else {
            sanitized
        }
    }

    fun buildTripMetersCsv(trips: List<TripMeterEntity>): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine(
            "ID;Ad;Tur;Durum;Baslangic;Bitis;Mesafe_km_Yaklasik;Toplam_Sure_sn;Hareket_Sure_sn;Rolanti_Sure_sn;Ort_Hiz_Toplam_kmh;Ort_Hiz_Hareket_kmh;Maks_Hiz_kmh;Maks_Hararet_C;Yakit_L;Ort_Tuketim_L100;Yakit_Yontemi;Katsayi;Ornek_Sayisi"
        )
        trips.forEach { t ->
            val type = if (t.isSimulated) "SIMULATOR" else "GERCEK"
            val state = if (t.isActive) "AKTIF" else "TAMAMLANDI"
            val start = dateTimeFmt.format(Date(t.startedAtMs))
            val end = t.endedAtMs?.let { dateTimeFmt.format(Date(it)) } ?: ""
            sb.appendLine(
                listOf(
                    t.id.toString(),
                    escapeCsv(t.name),
                    type,
                    state,
                    start,
                    end,
                    formatDecimalTr(t.distanceKm, 2),
                    t.totalDurationSec.toString(),
                    t.movingDurationSec.toString(),
                    t.idleDurationSec.toString(),
                    formatDecimalTr(t.avgSpeedTotalKmh, 1),
                    formatDecimalTr(t.avgSpeedMovingKmh, 1),
                    t.maxSpeedKmh.toString(),
                    t.maxCoolantTempC?.toString() ?: "",
                    formatDecimalTr(t.fuelUsedLiters, 2),
                    formatDecimalTr(t.avgConsumptionL100, 2),
                    escapeCsv(t.fuelMethod),
                    formatDecimalTr(t.calibrationFactor, 3),
                    t.sampleCount.toString()
                ).joinToString(";")
            )
        }
        return sb.toString()
    }

    fun buildDailySummariesCsv(days: List<DailySummaryEntity>): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine(
            "Tarih;Tur;Mesafe_km_Yaklasik;Toplam_Sure_sn;Hareket_Sure_sn;Rolanti_Sure_sn;Yakit_L;Ort_Tuketim_L100;Maks_Hiz_kmh;Maks_Hararet_C"
        )
        days.forEach { d ->
            val type = if (d.isSimulated) "SIMULATOR" else "GERCEK"
            sb.appendLine(
                listOf(
                    d.dateKey,
                    type,
                    formatDecimalTr(d.distanceKm, 2),
                    d.totalDurationSec.toString(),
                    d.movingDurationSec.toString(),
                    d.idleDurationSec.toString(),
                    formatDecimalTr(d.fuelUsedLiters, 2),
                    formatDecimalTr(d.avgConsumptionL100, 2),
                    d.maxSpeedKmh.toString(),
                    d.maxCoolantTempC?.toString() ?: ""
                ).joinToString(";")
            )
        }
        return sb.toString()
    }

    fun buildSamplesCsv(samples: List<TelemetrySampleEntity>): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine(
            "ID;Trip_ID;Zaman;Tur;Devir_rpm;Hiz_kmh;Hararet_C;Emme_C;MAP_kPa;Baro_kPa;Turbo_bar;Yuk_yuzde;MAF_gs;Ray_bar;Yakit_Debi_Lh;Yakit_Yontemi;Volt"
        )
        samples.forEach { s ->
            val type = if (s.isSimulated) "SIMULATOR" else "GERCEK"
            sb.appendLine(
                listOf(
                    s.id.toString(),
                    s.tripId.toString(),
                    dateTimeFmt.format(Date(s.timestampMs)),
                    type,
                    formatDecimalTr(s.rpm, 0),
                    s.speedKmh?.toString() ?: "",
                    s.coolantTempC?.toString() ?: "",
                    s.intakeAirTempC?.toString() ?: "",
                    s.mapKpa?.toString() ?: "",
                    s.barometricKpa?.toString() ?: "",
                    formatDecimalTr(s.turboBoostBar, 2),
                    formatDecimalTr(s.engineLoadPct, 1),
                    formatDecimalTr(s.mafGps, 2),
                    formatDecimalTr(s.fuelRailBar, 1),
                    formatDecimalTr(s.fuelRateLph, 2),
                    escapeCsv(s.fuelMethod),
                    formatDecimalTr(s.batteryVoltageV, 1)
                ).joinToString(";")
            )
        }
        return sb.toString()
    }

    fun buildFillUpsCsv(fillUps: List<FuelFillUpEntity>): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine("ID;Tarih;Tur;Km_Sayaci;Litre;Tutar_TL;Birim_Fiyat_TL;Depo_Tam;Not")
        fillUps.forEach { f ->
            val type = if (f.isSimulated) "SIMULATOR" else "GERCEK"
            sb.appendLine(
                listOf(
                    f.id.toString(),
                    dateTimeFmt.format(Date(f.timestampMs)),
                    type,
                    formatDecimalTr(f.odometerKm, 1),
                    formatDecimalTr(f.liters, 2),
                    formatDecimalTr(f.totalCostTl, 2),
                    formatDecimalTr(f.pricePerLiterTl, 2),
                    if (f.isFullTank) "EVET" else "HAYIR",
                    escapeCsv(f.note)
                ).joinToString(";")
            )
        }
        return sb.toString()
    }

    fun writeZipExport(
        outputStream: OutputStream,
        trips: List<TripMeterEntity>,
        days: List<DailySummaryEntity>,
        samples: List<TelemetrySampleEntity>,
        fillUps: List<FuelFillUpEntity> = emptyList()
    ) {
        ZipOutputStream(outputStream).use { zip ->
            addZipEntry(zip, "tripmetreler.csv", buildTripMetersCsv(trips))
            addZipEntry(zip, "gunluk_ozetler.csv", buildDailySummariesCsv(days))
            addZipEntry(zip, "olcumler.csv", buildSamplesCsv(samples))
            if (fillUps.isNotEmpty()) {
                addZipEntry(zip, "yakit_dolumlari.csv", buildFillUpsCsv(fillUps))
            }
        }
    }

    private fun addZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    fun buildJsonBackup(
        trips: List<TripMeterEntity>,
        days: List<DailySummaryEntity>,
        samples: List<TelemetrySampleEntity>,
        fillUps: List<FuelFillUpEntity> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("format", "fiesta_obd_backup_v2")
        root.put("exportedAt", dateTimeFmt.format(Date()))

        val tripsArr = JSONArray()
        trips.forEach { t ->
            tripsArr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("createdAtMs", t.createdAtMs)
                put("startedAtMs", t.startedAtMs)
                put("endedAtMs", t.endedAtMs ?: JSONObject.NULL)
                put("isActive", t.isActive)
                put("isSimulated", t.isSimulated)
                put("distanceKm", t.distanceKm)
                put("totalDurationSec", t.totalDurationSec)
                put("movingDurationSec", t.movingDurationSec)
                put("idleDurationSec", t.idleDurationSec)
                put("maxSpeedKmh", t.maxSpeedKmh)
                put("maxCoolantTempC", t.maxCoolantTempC ?: JSONObject.NULL)
                put("fuelUsedLiters", t.fuelUsedLiters)
                put("fuelMethod", t.fuelMethod)
                put("calibrationFactor", t.calibrationFactor)
                put("sampleCount", t.sampleCount)
            })
        }
        root.put("tripMeters", tripsArr)

        val daysArr = JSONArray()
        days.forEach { d ->
            daysArr.put(JSONObject().apply {
                put("dateKey", d.dateKey)
                put("isSimulated", d.isSimulated)
                put("distanceKm", d.distanceKm)
                put("totalDurationSec", d.totalDurationSec)
                put("movingDurationSec", d.movingDurationSec)
                put("idleDurationSec", d.idleDurationSec)
                put("fuelUsedLiters", d.fuelUsedLiters)
                put("maxSpeedKmh", d.maxSpeedKmh)
                put("maxCoolantTempC", d.maxCoolantTempC ?: JSONObject.NULL)
            })
        }
        root.put("dailySummaries", daysArr)

        val samplesArr = JSONArray()
        samples.forEach { s ->
            samplesArr.put(JSONObject().apply {
                put("id", s.id)
                put("tripId", s.tripId)
                put("timestampMs", s.timestampMs)
                put("isSimulated", s.isSimulated)
                put("rpm", s.rpm ?: JSONObject.NULL)
                put("speedKmh", s.speedKmh ?: JSONObject.NULL)
                put("coolantTempC", s.coolantTempC ?: JSONObject.NULL)
                put("intakeAirTempC", s.intakeAirTempC ?: JSONObject.NULL)
                put("mapKpa", s.mapKpa ?: JSONObject.NULL)
                put("barometricKpa", s.barometricKpa ?: JSONObject.NULL)
                put("turboBoostBar", s.turboBoostBar ?: JSONObject.NULL)
                put("engineLoadPct", s.engineLoadPct ?: JSONObject.NULL)
                put("mafGps", s.mafGps ?: JSONObject.NULL)
                put("fuelRailBar", s.fuelRailBar ?: JSONObject.NULL)
                put("fuelRateLph", s.fuelRateLph ?: JSONObject.NULL)
                put("fuelMethod", s.fuelMethod ?: JSONObject.NULL)
                put("batteryVoltageV", s.batteryVoltageV ?: JSONObject.NULL)
            })
        }
        root.put("samples", samplesArr)

        val fillUpsArr = JSONArray()
        fillUps.forEach { f ->
            fillUpsArr.put(JSONObject().apply {
                put("id", f.id)
                put("timestampMs", f.timestampMs)
                put("odometerKm", f.odometerKm)
                put("liters", f.liters)
                put("totalCostTl", f.totalCostTl)
                put("isFullTank", f.isFullTank)
                put("isSimulated", f.isSimulated)
                put("note", f.note ?: JSONObject.NULL)
            })
        }
        root.put("fuelFillUps", fillUpsArr)
        return root.toString(2)
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
        else -> "%.2f MB".format(bytes / (1024.0 * 1024.0))
    }

    fun exportTimestampTag(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
}
