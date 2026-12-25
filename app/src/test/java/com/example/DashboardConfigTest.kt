package com.example

import com.example.obd.LiveTelemetry
import com.example.settings.AlertSettings
import com.example.settings.DashboardConfig
import com.example.settings.DashboardMetricKey
import com.example.settings.DashboardPage
import com.example.settings.DashboardSlotConfig
import com.example.settings.PodAccentColor
import com.example.settings.PodStyle
import com.example.settings.resolveMetricReadout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardConfigTest {

    @Test
    fun encodeDecodeSlots_roundTripsAllSixSlots() {
        val original = listOf(
            DashboardSlotConfig(DashboardMetricKey.COOLANT, PodStyle.MINI_GAUGE, PodAccentColor.GREEN),
            DashboardSlotConfig(DashboardMetricKey.TURBO_BOOST, PodStyle.SPARKLINE, PodAccentColor.CYAN),
            DashboardSlotConfig(DashboardMetricKey.FUEL_RAIL, PodStyle.BIG_NUMBER, PodAccentColor.AMBER),
            DashboardSlotConfig(DashboardMetricKey.BATTERY_VOLTAGE, PodStyle.BAR, PodAccentColor.BLUE),
            DashboardSlotConfig(DashboardMetricKey.EGR_CMD, PodStyle.BAR, PodAccentColor.RED),
            DashboardSlotConfig(DashboardMetricKey.MAF, PodStyle.SPARKLINE, PodAccentColor.GREEN)
        )
        val encoded = DashboardConfig.encodeSlots(original)
        val decoded = DashboardConfig.decodeSlots(encoded, DashboardPage.CITY)
        assertEquals(original, decoded)
    }

    @Test
    fun decodeSlots_fallsBackToTemplateOnCorruptOrIncompleteData() {
        val fallback = DashboardConfig.decodeSlots("bad,data", DashboardPage.HIGHWAY)
        assertEquals(DashboardConfig.defaultSlotsFor(DashboardPage.HIGHWAY), fallback)
    }

    @Test
    fun evaluateAlerts_detectsHighCoolantLowVoltageAndHighRpm() {
        val telemetry = LiveTelemetry(
            coolantTempC = 104,
            batteryVoltageV = 11.5f,
            rpm = 4600f
        )
        val alerts = DashboardConfig.evaluateAlerts(
            telemetry = telemetry,
            settings = AlertSettings(coolantMaxC = 100, voltageMinV = 11.8f, rpmMax = 4200)
        )
        val ids = alerts.map { it.id }.toSet()
        assertEquals(setOf("coolant_high", "voltage_low", "rpm_high"), ids)
    }

    @Test
    fun resolveMetricReadout_reportsUnsupportedAsShortLabelNotZero() {
        val telemetry = LiveTelemetry(
            pidScanCompleted = true,
            supportedPids = setOf("05", "0C", "0D")
        )
        val oil = resolveMetricReadout(DashboardMetricKey.OIL_TEMP, telemetry, "—", "Yok")
        assertEquals("Yok", oil.valueText)
        assertFalse(oil.isSupported)

        val turbo = resolveMetricReadout(DashboardMetricKey.TURBO_BOOST, telemetry, "—", "Yok")
        assertEquals("Yok", turbo.valueText)
        assertFalse(turbo.isSupported)
    }

    @Test
    fun resolveMetricReadout_computesSupportedCoolantProgress() {
        val telemetry = LiveTelemetry(
            pidScanCompleted = true,
            supportedPids = setOf("05"),
            coolantTempC = 70
        )
        val readout = resolveMetricReadout(DashboardMetricKey.COOLANT, telemetry, "—", "Yok")
        assertEquals("70", readout.valueText)
        assertTrue(readout.isSupported)
        assertEquals(0.5f, readout.progress, 0.01f)
    }
}
