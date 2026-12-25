package com.example.obd

enum class ObdErrorType(val labelTr: String) {
    TIMEOUT("Zaman aşımı (adaptör yanıt vermedi)"),
    NO_DATA("Veri alınamadı"),
    SEARCHING("İletişim protokolü aranıyor"),
    STOPPED("İşlem durduruldu"),
    UNABLE_TO_CONNECT("Araca bağlanılamadı"),
    CAN_ERROR("Araç veri yolu iletişim hatası"),
    UNSUPPORTED_COMMAND("Desteklenmeyen komut"),
    MALFORMED("Bozuk veya eksik yanıt"),
    DISCONNECTED("Bağlantı kesildi")
}

sealed interface ObdResponse {
    data class Success(val raw: String, val cleaned: String) : ObdResponse
    data class Failure(val type: ObdErrorType, val raw: String) : ObdResponse
}

data class PairedDeviceInfo(
    val name: String,
    val address: String
)

data class ObdProtocolInfo(
    val code: String,
    val description: String
)

enum class SensorPriority(val labelTr: String) {
    FAST("Hızlı Yenilenen"),
    MEDIUM("Orta Hızda Yenilenen"),
    SLOW("Seyrek Yenilenen"),
    CALCULATED("Hesaplanan Değerler"),
    ADAPTER("Adaptör / Araç")
}

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val targetName: String, val isSimulated: Boolean) : ConnectionState
    data class Initializing(val stepLabel: String, val isSimulated: Boolean) : ConnectionState
    data class Connected(
        val deviceName: String,
        val isSimulated: Boolean,
        val adapterVersion: String?,
        val protocol: ObdProtocolInfo?
    ) : ConnectionState
    data class Reconnecting(val attempt: Int, val nextRetrySeconds: Int, val reason: String) : ConnectionState
    data class Error(val message: String, val errorType: ObdErrorType? = null) : ConnectionState
}

/**
 * Full Stage 3 live telemetry state.
 * A null field means either not scanned yet or unsupported — check [supportedPids]
 * to distinguish "Desteklenmiyor" from "bekleniyor".
 */
data class LiveTelemetry(
    val isSimulated: Boolean = false,
    val pidScanCompleted: Boolean = false,
    val supportedPids: Set<String> = emptySet(),
    val rpm: Float? = null,
    val speedKmh: Int? = null,
    val coolantTempC: Int? = null,
    val engineLoadPct: Float? = null,
    val intakeAirTempC: Int? = null,
    val mapKpa: Int? = null,
    val barometricKpa: Int? = null,
    val mafGps: Float? = null,
    val throttlePct: Float? = null,
    val pedalPct: Float? = null,
    val fuelRailBar: Float? = null,
    val fuelRailSourcePid: String? = null,
    val egrCommandedPct: Float? = null,
    val egrErrorPct: Float? = null,
    val ambientTempC: Int? = null,
    val engineRunTimeSec: Int? = null,
    val distanceWithMilKm: Int? = null,
    val fuelLevelPct: Float? = null,
    val oilTempC: Int? = null,
    val fuelRateLph: Float? = null,
    val batteryVoltageV: Float? = null,
    val vin: String? = null,
    val lastError: ObdErrorType? = null,
    val lastCommandLatencyMs: Long? = null
) {
    /** Turbo boost = MAP - Barometric pressure (in bar), only when both are supported and read. */
    val turboBoostBar: Float?
        get() = if (mapKpa != null && barometricKpa != null) {
            (mapKpa - barometricKpa) / 100f
        } else {
            null
        }

    val mapBar: Float?
        get() = mapKpa?.let { it / 100f }

    /**
     * When PID 015E (Fuel Rate) is supported:
     * returns L/h while stationary (< 3 km/h) or L/100km while moving.
     */
    val fuelConsumptionDisplay: Pair<String, String>?
        get() {
            val rate = fuelRateLph ?: return null
            val spd = speedKmh ?: 0
            return if (spd < 3) {
                "%.1f".format(rate) to "L/saat"
            } else {
                val l100 = (rate / spd) * 100f
                "%.1f".format(l100.coerceIn(0f, 99.9f)) to "L/100km"
            }
        }

    fun isPidSupported(pid: String): Boolean =
        supportedPids.contains(pid.uppercase())
}

data class SavedConnectionSettings(
    val deviceAddress: String? = null,
    val deviceName: String? = null,
    val autoConnect: Boolean = true,
    val lastProtocolCode: String? = null,
    val lastProtocolName: String? = null
)
