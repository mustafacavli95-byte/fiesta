package com.example.settings

import com.example.obd.LiveTelemetry
import kotlin.math.roundToInt

enum class DashboardPage(val labelTr: String, val key: String) {
    CITY("Şehir", "city"),
    HIGHWAY("Uzun Yol", "highway"),
    TECHNICAL("Teknik", "tech");

    companion object {
        fun fromKey(key: String?): DashboardPage =
            entries.firstOrNull { it.key == key } ?: CITY
    }
}

enum class PodStyle(val labelTr: String, val key: String) {
    BAR("Çubuklu", "bar"),
    BIG_NUMBER("Büyük Sayı", "num"),
    MINI_GAUGE("Küçük İbre", "gauge"),
    SPARKLINE("Çizgi Grafik", "spark");

    companion object {
        fun fromKey(key: String?): PodStyle =
            entries.firstOrNull { it.key == key } ?: BAR
    }
}

enum class PodAccentColor(val labelTr: String, val key: String) {
    CYAN("Buz Mavisi", "cyan"),
    BLUE("Parlak Mavi", "blue"),
    GREEN("Yeşil", "green"),
    AMBER("Kehribar", "amber"),
    RED("Kırmızı", "red");

    companion object {
        fun fromKey(key: String?): PodAccentColor =
            entries.firstOrNull { it.key == key } ?: CYAN
    }
}

enum class DashboardMetricKey(
    val key: String,
    val labelTr: String,
    val unit: String,
    val minValue: Float,
    val maxValue: Float,
    val requiredPids: List<String>
) {
    COOLANT("coolant", "Soğutma Suyu", "°C", 20f, 120f, listOf("05")),
    INTAKE_TEMP("intake", "Emme Havası", "°C", -10f, 70f, listOf("0F")),
    TURBO_BOOST("turbo", "Turbo Doldurma", "bar", 0f, 1.5f, listOf("0B", "33")),
    FUEL_CONSUMPTION("fuel", "Anlık Tüketim", "L/100km", 0f, 15f, listOf("5E")),
    MAP_PRESSURE("map", "Emme Manifoldu", "bar", 0.8f, 2.5f, listOf("0B")),
    OIL_TEMP("oil", "Motor Yağı", "°C", 40f, 130f, listOf("5C")),
    BATTERY_VOLTAGE("volt", "Akü Gerilimi", "V", 10.5f, 15.0f, emptyList()),
    ENGINE_LOAD("load", "Motor Yükü", "%", 0f, 100f, listOf("04")),
    MAF("maf", "Hava Akışmetre", "g/sn", 0f, 120f, listOf("10")),
    FUEL_RAIL("rail", "Ortak Yakıt Hattı", "bar", 200f, 1600f, listOf("23", "22")),
    EGR_CMD("egr", "EGR Valfi Komutu", "%", 0f, 100f, listOf("2C")),
    PEDAL("pedal", "Gaz Pedalı", "%", 0f, 100f, listOf("49")),
    AMBIENT_TEMP("ambient", "Dış Sıcaklık", "°C", -10f, 50f, listOf("46")),
    TANK_LEVEL("tank", "Depo Seviyesi", "%", 0f, 100f, listOf("2F")),
    RUN_TIME("runtime", "Çalışma Süresi", "dk", 0f, 120f, listOf("1F"));

    companion object {
        fun fromKey(key: String?): DashboardMetricKey =
            entries.firstOrNull { it.key == key } ?: COOLANT
    }
}

data class DashboardSlotConfig(
    val metric: DashboardMetricKey,
    val style: PodStyle = PodStyle.BAR,
    val accent: PodAccentColor = PodAccentColor.CYAN
)

data class AlertSettings(
    val coolantMaxC: Int = 100,
    val voltageMinV: Float = 11.8f,
    val rpmMax: Int = 4200,
    val visualAlertsEnabled: Boolean = true,
    val soundAlertsEnabled: Boolean = true
)

data class ActiveAlert(
    val id: String,
    val titleTr: String,
    val detailTr: String,
    val isCritical: Boolean
)

data class DashboardConfig(
    val activePage: DashboardPage = DashboardPage.CITY,
    val portraitSlots: Map<DashboardPage, List<DashboardSlotConfig>> = defaultTemplates(),
    val landscapeSlots: Map<DashboardPage, List<DashboardSlotConfig>> = defaultTemplates(),
    val alerts: AlertSettings = AlertSettings()
) {
    fun slotsFor(page: DashboardPage, isLandscape: Boolean): List<DashboardSlotConfig> {
        val map = if (isLandscape) landscapeSlots else portraitSlots
        return map[page]?.takeIf { it.size == SLOT_COUNT } ?: defaultSlotsFor(page)
    }

    companion object {
        const val SLOT_COUNT = 6

        fun defaultSlotsFor(page: DashboardPage): List<DashboardSlotConfig> = when (page) {
            DashboardPage.CITY -> listOf(
                DashboardSlotConfig(DashboardMetricKey.COOLANT, PodStyle.BAR, PodAccentColor.CYAN),
                DashboardSlotConfig(DashboardMetricKey.INTAKE_TEMP, PodStyle.BAR, PodAccentColor.CYAN),
                DashboardSlotConfig(DashboardMetricKey.TURBO_BOOST, PodStyle.BAR, PodAccentColor.BLUE),
                DashboardSlotConfig(DashboardMetricKey.FUEL_CONSUMPTION, PodStyle.BAR, PodAccentColor.CYAN),
                DashboardSlotConfig(DashboardMetricKey.MAP_PRESSURE, PodStyle.BAR, PodAccentColor.CYAN),
                DashboardSlotConfig(DashboardMetricKey.OIL_TEMP, PodStyle.BAR, PodAccentColor.AMBER)
            )
            DashboardPage.HIGHWAY -> listOf(
                DashboardSlotConfig(DashboardMetricKey.COOLANT, PodStyle.MINI_GAUGE, PodAccentColor.GREEN),
                DashboardSlotConfig(DashboardMetricKey.TURBO_BOOST, PodStyle.MINI_GAUGE, PodAccentColor.CYAN),
                DashboardSlotConfig(DashboardMetricKey.AMBIENT_TEMP, PodStyle.BIG_NUMBER, PodAccentColor.BLUE),
                DashboardSlotConfig(DashboardMetricKey.FUEL_CONSUMPTION, PodStyle.SPARKLINE, PodAccentColor.GREEN),
                DashboardSlotConfig(DashboardMetricKey.TANK_LEVEL, PodStyle.BAR, PodAccentColor.CYAN),
                DashboardSlotConfig(DashboardMetricKey.BATTERY_VOLTAGE, PodStyle.BIG_NUMBER, PodAccentColor.GREEN)
            )
            DashboardPage.TECHNICAL -> listOf(
                DashboardSlotConfig(DashboardMetricKey.FUEL_RAIL, PodStyle.SPARKLINE, PodAccentColor.CYAN),
                DashboardSlotConfig(DashboardMetricKey.MAF, PodStyle.SPARKLINE, PodAccentColor.BLUE),
                DashboardSlotConfig(DashboardMetricKey.EGR_CMD, PodStyle.BAR, PodAccentColor.AMBER),
                DashboardSlotConfig(DashboardMetricKey.ENGINE_LOAD, PodStyle.MINI_GAUGE, PodAccentColor.BLUE),
                DashboardSlotConfig(DashboardMetricKey.PEDAL, PodStyle.BAR, PodAccentColor.GREEN),
                DashboardSlotConfig(DashboardMetricKey.BATTERY_VOLTAGE, PodStyle.BIG_NUMBER, PodAccentColor.CYAN)
            )
        }

        fun defaultTemplates(): Map<DashboardPage, List<DashboardSlotConfig>> = mapOf(
            DashboardPage.CITY to defaultSlotsFor(DashboardPage.CITY),
            DashboardPage.HIGHWAY to defaultSlotsFor(DashboardPage.HIGHWAY),
            DashboardPage.TECHNICAL to defaultSlotsFor(DashboardPage.TECHNICAL)
        )

        fun encodeSlots(slots: List<DashboardSlotConfig>): String =
            slots.joinToString(";") { "${it.metric.key},${it.style.key},${it.accent.key}" }

        fun decodeSlots(raw: String?, fallbackPage: DashboardPage): List<DashboardSlotConfig> {
            if (raw.isNullOrBlank()) return defaultSlotsFor(fallbackPage)
            val parsed = raw.split(";").mapNotNull { token ->
                val parts = token.split(",")
                if (parts.size != 3) return@mapNotNull null
                DashboardSlotConfig(
                    metric = DashboardMetricKey.fromKey(parts[0]),
                    style = PodStyle.fromKey(parts[1]),
                    accent = PodAccentColor.fromKey(parts[2])
                )
            }
            return if (parsed.size == SLOT_COUNT) parsed else defaultSlotsFor(fallbackPage)
        }

        fun evaluateAlerts(telemetry: LiveTelemetry, settings: AlertSettings): List<ActiveAlert> {
            val alerts = mutableListOf<ActiveAlert>()
            telemetry.coolantTempC?.let { temp ->
                if (temp >= settings.coolantMaxC) {
                    alerts.add(
                        ActiveAlert(
                            id = "coolant_high",
                            titleTr = "Yüksek Hararet",
                            detailTr = "Soğutma suyu ${temp}°C (eşik: ${settings.coolantMaxC}°C)",
                            isCritical = temp >= settings.coolantMaxC + 5
                        )
                    )
                }
            }
            telemetry.batteryVoltageV?.let { volt ->
                if (volt <= settings.voltageMinV) {
                    alerts.add(
                        ActiveAlert(
                            id = "voltage_low",
                            titleTr = "Düşük Akü Gerilimi",
                            detailTr = "Akü %.1f V (eşik: %.1f V)".format(volt, settings.voltageMinV),
                            isCritical = volt <= 11.4f
                        )
                    )
                }
            }
            telemetry.rpm?.let { rpm ->
                if (rpm >= settings.rpmMax) {
                    alerts.add(
                        ActiveAlert(
                            id = "rpm_high",
                            titleTr = "Yüksek Devir",
                            detailTr = "${rpm.roundToInt()} dev/dk (eşik: ${settings.rpmMax})",
                            isCritical = rpm >= 4500f
                        )
                    )
                }
            }
            return alerts
        }
    }
}

data class MetricReadout(
    val valueText: String,
    val unitText: String,
    val rawNumeric: Float?,
    val progress: Float,
    val isSupported: Boolean
)

/**
 * Resolves a [DashboardMetricKey] against [LiveTelemetry].
 * Strictly reports unsupported PIDs as "Yok" (never 0).
 */
fun resolveMetricReadout(
    metric: DashboardMetricKey,
    telemetry: LiveTelemetry,
    waitingText: String,
    unsupportedShort: String
): MetricReadout {
    val scanDone = telemetry.pidScanCompleted
    val supported = when {
        metric.requiredPids.isEmpty() -> true
        metric == DashboardMetricKey.TURBO_BOOST ->
            telemetry.isPidSupported("0B") && telemetry.isPidSupported("33")
        metric == DashboardMetricKey.FUEL_RAIL ->
            telemetry.isPidSupported("23") || telemetry.isPidSupported("22")
        else -> metric.requiredPids.all { telemetry.isPidSupported(it) }
    }

    val raw: Float? = when (metric) {
        DashboardMetricKey.COOLANT -> telemetry.coolantTempC?.toFloat()
        DashboardMetricKey.INTAKE_TEMP -> telemetry.intakeAirTempC?.toFloat()
        DashboardMetricKey.TURBO_BOOST -> telemetry.turboBoostBar
        DashboardMetricKey.FUEL_CONSUMPTION -> telemetry.fuelConsumptionDisplay?.first
            ?.replace(',', '.')?.toFloatOrNull()
        DashboardMetricKey.MAP_PRESSURE -> telemetry.mapBar
        DashboardMetricKey.OIL_TEMP -> telemetry.oilTempC?.toFloat()
        DashboardMetricKey.BATTERY_VOLTAGE -> telemetry.batteryVoltageV
        DashboardMetricKey.ENGINE_LOAD -> telemetry.engineLoadPct
        DashboardMetricKey.MAF -> telemetry.mafGps
        DashboardMetricKey.FUEL_RAIL -> telemetry.fuelRailBar
        DashboardMetricKey.EGR_CMD -> telemetry.egrCommandedPct
        DashboardMetricKey.PEDAL -> telemetry.pedalPct
        DashboardMetricKey.AMBIENT_TEMP -> telemetry.ambientTempC?.toFloat()
        DashboardMetricKey.TANK_LEVEL -> telemetry.fuelLevelPct
        DashboardMetricKey.RUN_TIME -> telemetry.engineRunTimeSec?.div(60f)
    }

    val text = when {
        raw != null -> when (metric) {
            DashboardMetricKey.COOLANT,
            DashboardMetricKey.INTAKE_TEMP,
            DashboardMetricKey.OIL_TEMP,
            DashboardMetricKey.AMBIENT_TEMP,
            DashboardMetricKey.ENGINE_LOAD,
            DashboardMetricKey.EGR_CMD,
            DashboardMetricKey.PEDAL,
            DashboardMetricKey.TANK_LEVEL,
            DashboardMetricKey.FUEL_RAIL -> raw.roundToInt().toString()
            DashboardMetricKey.TURBO_BOOST,
            DashboardMetricKey.MAP_PRESSURE -> "%.2f".format(raw)
            DashboardMetricKey.BATTERY_VOLTAGE,
            DashboardMetricKey.MAF,
            DashboardMetricKey.RUN_TIME -> "%.1f".format(raw)
            DashboardMetricKey.FUEL_CONSUMPTION -> telemetry.fuelConsumptionDisplay?.first ?: waitingText
        }
        scanDone && !supported -> unsupportedShort
        else -> waitingText
    }

    val unit = if (metric == DashboardMetricKey.FUEL_CONSUMPTION) {
        telemetry.fuelConsumptionDisplay?.second ?: metric.unit
    } else {
        metric.unit
    }

    val progress = raw?.let {
        ((it - metric.minValue) / (metric.maxValue - metric.minValue)).coerceIn(0f, 1f)
    } ?: 0f

    return MetricReadout(
        valueText = text,
        unitText = unit,
        rawNumeric = raw,
        progress = progress,
        isSupported = supported || !scanDone
    )
}
