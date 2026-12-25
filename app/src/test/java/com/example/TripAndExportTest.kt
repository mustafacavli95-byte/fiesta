package com.example

import com.example.data.DataExporter
import com.example.data.TripMath
import com.example.data.TripMeterEntity
import com.example.obd.LiveTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TripAndExportTest {

    @Test
    fun tripMeter_averagesComputedCorrectly() {
        val trip = TripMeterEntity(
            name = "Trip A",
            createdAtMs = 0L,
            startedAtMs = 0L,
            distanceKm = 50.0,
            totalDurationSec = 3600L, // 1 hour total -> 50 km/h
            movingDurationSec = 1800L, // 30 min moving -> 100 km/h
            fuelUsedLiters = 2.5,
            fuelMethod = "Tahmini"
        )
        assertEquals(50.0, trip.avgSpeedTotalKmh, 0.01)
        assertEquals(100.0, trip.avgSpeedMovingKmh, 0.01)
        assertEquals(5.0, trip.avgConsumptionL100!!, 0.01)
    }

    @Test
    fun estimateDieselFuel_prefers015eElseMarksEstimated() {
        val withReal = LiveTelemetry(rpm = 2000f, fuelRateLph = 4.2f)
        val withoutReal = LiveTelemetry(rpm = 2000f, engineLoadPct = 40f, fuelRateLph = null)

        val (lph1, method1) = TripMath.estimateDieselFuelLph(withReal)
        val (lph2, method2) = TripMath.estimateDieselFuelLph(withoutReal)
        assertEquals("015E", method1)
        assertEquals(4.2, lph1, 0.01)
        assertEquals("Tahmini", method2)
        assertTrue(lph2 > 0.5 && lph2 < 10.0)
    }

    @Test
    fun splitAcrossMidnight_splitsTwoDays() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 23, 50, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val prevMs = cal.timeInMillis
        val nowMs = prevMs + 20 * 60_000L // 20 minutes -> 10m day1, 10m day2
        val slices = TripMath.splitAcrossMidnight(prevMs, nowMs)
        assertEquals(2, slices.size)
        assertEquals("2026-05-10", slices[0].first)
        assertEquals("2026-05-11", slices[1].first)
        assertEquals(0.5, slices[0].second, 0.01)
        assertEquals(0.5, slices[1].second, 0.01)
    }

    @Test
    fun turkishExcelCsv_hasBomSemicolonAndCommaDecimal() {
        val trip = TripMeterEntity(
            id = 1,
            name = "Şehir içi",
            createdAtMs = 1_700_000_000_000L,
            startedAtMs = 1_700_000_000_000L,
            distanceKm = 12.34,
            fuelUsedLiters = 0.75,
            totalDurationSec = 600,
            movingDurationSec = 500,
            maxSpeedKmh = 82,
            fuelMethod = "Tahmini"
        )
        val csv = DataExporter.buildTripMetersCsv(listOf(trip))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains(";"))
        assertTrue(csv.contains("12,34"))
        assertTrue(csv.contains("0,75"))
        assertTrue(csv.contains("Şehir içi"))
    }
}
