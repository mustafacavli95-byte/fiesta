package com.example

import com.example.data.DailySummaryEntity
import com.example.data.DataExporter
import com.example.data.DataImporter
import com.example.data.FuelFillUpEntity
import com.example.data.RawObdLogEntity
import com.example.data.TelemetrySampleEntity
import com.example.data.TripMeterEntity
import com.example.ui.screens.AnalyticsPeriod
import com.example.ui.screens.filterSummariesByPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage8ArchiveTest {

    @Test
    fun jsonBackup_v2RoundTrip_restoresAllSections() {
        val trips = listOf(
            TripMeterEntity(
                id = 7L,
                name = "Uzun Yol",
                createdAtMs = 1_700_000_000_000L,
                startedAtMs = 1_700_000_000_000L,
                endedAtMs = 1_700_003_600_000L,
                isActive = true,
                isSimulated = false,
                distanceKm = 84.5,
                totalDurationSec = 3600L,
                movingDurationSec = 3300L,
                idleDurationSec = 300L,
                maxSpeedKmh = 122,
                maxCoolantTempC = 91,
                fuelUsedLiters = 4.1,
                fuelMethod = "Tahmini",
                calibrationFactor = 1.04,
                sampleCount = 1L
            )
        )
        val days = listOf(
            DailySummaryEntity(
                dateKey = "2026-12-20",
                isSimulated = false,
                distanceKm = 84.5,
                totalDurationSec = 3600L,
                movingDurationSec = 3300L,
                idleDurationSec = 300L,
                fuelUsedLiters = 4.1,
                maxSpeedKmh = 122,
                maxCoolantTempC = 91
            )
        )
        val samples = listOf(
            TelemetrySampleEntity(
                id = 42L,
                tripId = 7L,
                timestampMs = 1_700_000_100_000L,
                isSimulated = false,
                rpm = 2150f,
                speedKmh = 88,
                coolantTempC = 89,
                intakeAirTempC = 32,
                mapKpa = 140,
                barometricKpa = 100,
                turboBoostBar = 0.40f,
                engineLoadPct = 55f,
                mafGps = 22.3f,
                fuelRailBar = 980f,
                fuelRateLph = 4.2f,
                fuelMethod = "Tahmini",
                batteryVoltageV = 14.1f
            )
        )
        val fillUps = listOf(
            FuelFillUpEntity(
                id = 3L,
                timestampMs = 1_700_004_000_000L,
                odometerKm = 185420.0,
                liters = 34.5,
                totalCostTl = 1450.0,
                isFullTank = true,
                isSimulated = false,
                note = "Shell Dizel"
            )
        )

        val json = DataExporter.buildJsonBackup(trips, days, samples, fillUps)
        val parsedResult = DataImporter.parseJsonBackup(json)

        assertTrue(parsedResult.isSuccess)
        val parsed = parsedResult.getOrThrow()
        assertEquals("fiesta_obd_backup_v2", parsed.format)
        assertEquals(1, parsed.trips.size)
        assertEquals("Uzun Yol", parsed.trips[0].name)
        assertFalse(parsed.trips[0].isActive)
        assertEquals(84.5, parsed.trips[0].distanceKm, 0.01)
        assertEquals(1.04, parsed.trips[0].calibrationFactor, 0.001)
        assertEquals(1, parsed.days.size)
        assertEquals("2026-12-20", parsed.days[0].dateKey)
        assertEquals(1, parsed.samples.size)
        assertEquals(0L, parsed.samples[0].id)
        assertEquals(7L, parsed.samples[0].tripId)
        assertEquals(1, parsed.fillUps.size)
        assertEquals("Shell Dizel", parsed.fillUps[0].note)
        assertTrue(parsed.fillUps[0].isFullTank)
    }

    @Test
    fun parseJsonBackup_rejectsUnsupportedFormat() {
        val result = DataImporter.parseJsonBackup("""{"format":"unknown_v99"}""")
        assertTrue(result.isFailure)
    }

    @Test
    fun maskVinsInText_masksKnownAndGeneric17CharVins() {
        val sampleVin = "WF0JXXGAJJBE12345"
        val customVin = "SHORTVIN123456"
        val raw = "0902 yanıt: $sampleVin ve özel $customVin tamam"
        val masked = DataImporter.maskVinsInText(raw, knownVin = customVin)

        assertFalse(masked.contains(sampleVin))
        assertFalse(masked.contains(customVin))
        assertTrue(masked.contains("*"))
    }

    @Test
    fun formatErrorLogExport_respectsMaskVinToggle() {
        val vin = "WF0JXXGAJJBE54321"
        val logs = listOf(
            RawObdLogEntity(
                id = 1L,
                timestampMs = 1_700_000_000_000L,
                command = "0902",
                response = "49 02 01 $vin",
                errorType = null,
                isSimulated = false
            )
        )

        val maskedOut = DataImporter.formatErrorLogExport(logs, maskVin = true, knownVin = vin)
        val unmaskedOut = DataImporter.formatErrorLogExport(logs, maskVin = false, knownVin = vin)

        assertTrue(maskedOut.contains("Şasi numarası gizleme: AÇIK"))
        assertFalse(maskedOut.contains(vin))
        assertTrue(unmaskedOut.contains("Şasi numarası gizleme: KAPALI"))
        assertTrue(unmaskedOut.contains(vin))
    }

    @Test
    fun filterSummariesByPeriod_filtersWeekMonthAndAll() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 25, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = cal.timeInMillis

        val summaries = listOf(
            DailySummaryEntity("2026-12-24", false, 10.0, 600, 500, 100, 0.5, 70, 88),
            DailySummaryEntity("2026-12-10", false, 20.0, 1200, 1000, 200, 1.0, 90, 90),
            DailySummaryEntity("2026-10-01", false, 50.0, 3000, 2800, 200, 2.5, 110, 92)
        )

        val week = filterSummariesByPeriod(summaries, AnalyticsPeriod.WEEK, nowMs)
        val month = filterSummariesByPeriod(summaries, AnalyticsPeriod.MONTH, nowMs)
        val all = filterSummariesByPeriod(summaries, AnalyticsPeriod.ALL, nowMs)

        assertEquals(listOf("2026-12-24"), week.map { it.dateKey })
        assertEquals(listOf("2026-12-10", "2026-12-24"), month.map { it.dateKey })
        assertEquals(listOf("2026-10-01", "2026-12-10", "2026-12-24"), all.map { it.dateKey })
    }
}
