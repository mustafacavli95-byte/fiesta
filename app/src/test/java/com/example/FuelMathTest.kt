package com.example

import com.example.data.DataExporter
import com.example.data.FuelFillUpEntity
import com.example.data.FuelMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelMathTest {

    @Test
    fun injectionMgPerStrokeToLph_matches4CylinderDieselFormula() {
        // 10 mg/stroke at 2000 rpm -> 10 * 2000 * 2 * 60 / 835000 = 2.874 L/h
        val lph = FuelMath.injectionMgPerStrokeToLph(mgPerStroke = 10.0, rpm = 2000.0)
        assertEquals(2.874, lph, 0.005)
        assertEquals(0.0, FuelMath.injectionMgPerStrokeToLph(0.0, 2000.0), 0.0001)
    }

    @Test
    fun computeFillUpStats_handlesPartialFillUpBetweenTwoFullTanks() {
        val fills = listOf(
            FuelFillUpEntity(id = 1, timestampMs = 1000L, odometerKm = 100_000.0, liters = 35.0, totalCostTl = 1600.0, isFullTank = true, isSimulated = false),
            // Partial top-up mid-interval (should accumulate into the next full tank)
            FuelFillUpEntity(id = 2, timestampMs = 2000L, odometerKm = 100_400.0, liters = 10.0, totalCostTl = 460.0, isFullTank = false, isSimulated = false),
            FuelFillUpEntity(id = 3, timestampMs = 3000L, odometerKm = 100_800.0, liters = 30.0, totalCostTl = 1380.0, isFullTank = true, isSimulated = false)
        )
        // Total dist = 800 km, liters after initial full = 10 + 30 = 40 L -> 5.00 L/100km
        val stats = FuelMath.computeFillUpStats(fills, obdAverageL100 = 4.0)
        assertNotNull(stats.overallRealL100)
        assertEquals(5.0, stats.overallRealL100!!, 0.01)
        // Total cost = 460 + 1380 = 1840 TL over 800 km -> 2.30 TL/km
        assertEquals(2.30, stats.overallCostPerKmTl!!, 0.01)
        // Suggested factor = 5.0 / 4.0 = 1.25
        assertEquals(1.25, stats.suggestedCalibrationFactor!!, 0.01)
        assertTrue(stats.intervalsByFillUpId.containsKey(3L))
    }

    @Test
    fun computeFillUpStats_singleFullTank_returnsNullAverage() {
        val fills = listOf(
            FuelFillUpEntity(id = 1, timestampMs = 1000L, odometerKm = 100_000.0, liters = 35.0, totalCostTl = 1600.0, isFullTank = true, isSimulated = false)
        )
        val stats = FuelMath.computeFillUpStats(fills, obdAverageL100 = 5.2)
        assertNull(stats.overallRealL100)
        assertNull(stats.suggestedCalibrationFactor)
    }

    @Test
    fun buildFillUpsCsv_usesTurkishExcelFormat() {
        val fills = listOf(
            FuelFillUpEntity(id = 7, timestampMs = 1_700_000_000_000L, odometerKm = 142500.5, liters = 38.4, totalCostTl = 1785.6, isFullTank = true, isSimulated = false, note = "Shell")
        )
        val csv = DataExporter.buildFillUpsCsv(fills)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("142500,5;38,40;1785,60;46,50;EVET;Shell"))
    }
}
