package com.example.obd

import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Isolated ELM327 simulator representing a 2011 Ford Fiesta 1.4 TDCi (Euro 4) driving cycle.
 * Purposefully leaves Oil Temp (015C) and Fuel Rate (015E) unsupported in its bitmasks
 * so the UI clearly demonstrates "Desteklenmiyor" handling just like a real Euro 4 diesel ECU.
 */
class SimulatorObdTransport : ObdTransport {

    override val displayName: String = "ELM327 Deneme Modu"
    override val isSimulated: Boolean = true

    @Volatile
    override var isConnected: Boolean = false
        private set

    @Volatile
    private var ignitionOnlyMode: Boolean = false

    private val simStoredDtcs = mutableListOf("0401", "1234") // P0401 (known EGR) + P1234 (unknown)
    private val simPendingDtcs = mutableListOf("0299") // P0299 (known turbo underboost)

    private var startTimeMs: Long = 0L

    fun setIgnitionOnlyMode(enabled: Boolean) {
        ignitionOnlyMode = enabled
    }

    fun isIgnitionOnlyMode(): Boolean = ignitionOnlyMode

    override suspend fun connect(): Result<Unit> {
        delay(300L)
        startTimeMs = System.currentTimeMillis()
        isConnected = true
        return Result.success(Unit)
    }

    override suspend fun sendCommand(command: String, timeoutMs: Long): ObdResponse {
        if (!isConnected) {
            return ObdResponse.Failure(ObdErrorType.DISCONNECTED, "")
        }
        val cmd = command.trim().uppercase()
        delay(if (cmd == "ATZ") 180L else 38L)

        val elapsed = elapsedSeconds()
        val speed = if (ignitionOnlyMode) 0 else currentSimSpeed(elapsed)
        val rpm = if (ignitionOnlyMode) 0 else currentSimRpm(elapsed, speed)
        val load = if (ignitionOnlyMode) 0 else (18 + (speed * 0.55)).roundToInt().coerceIn(14, 92)
        val coolant = if (ignitionOnlyMode) 68 else (72 + min(elapsed * 0.45, 20.0)).roundToInt().coerceIn(72, 92)
        val intake = if (ignitionOnlyMode) 26 else (26 + (speed * 0.12)).roundToInt().coerceIn(24, 44)
        val baro = 100 // kPa
        val boostKpa = if (ignitionOnlyMode || speed < 5) 0 else (speed * 0.85).roundToInt().coerceIn(4, 108)
        val mapKpa = (baro + boostKpa).coerceIn(95, 240)
        val mafScaled = if (ignitionOnlyMode) 0 else ((4.5 + rpm * 0.0082) * 100.0).roundToInt().coerceIn(300, 6500)
        val railBar = if (ignitionOnlyMode) 0 else (260 + rpm * 0.24).roundToInt().coerceIn(250, 1450)
        val railRaw = railBar * 10 // PID 0123 is 10 kPa/bit -> 0.1 bar/bit
        val egrCmd = if (ignitionOnlyMode) 0 else (if (speed < 60) 42 else 18).coerceIn(0, 100)
        val egrErr = if (ignitionOnlyMode) 128 else 128 + ((sin(elapsed * 0.6) * 4).roundToInt())
        val pedal = if (ignitionOnlyMode || speed < 3) 0 else (speed * 0.45).roundToInt().coerceIn(0, 88)
        val voltage = if (rpm > 500) 14.2 else 12.4
        val runTime = if (ignitionOnlyMode) 0 else elapsed.roundToInt().coerceAtLeast(1)

        val raw = when (cmd) {
            "ATZ" -> "ELM327 v1.5 (Deneme Modu)"
            "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0" -> "OK"
            "ATDPN" -> "A6"
            "ATRV" -> "%.1fV".format(voltage).replace(',', '.')
            // Supported PID bitmasks matching typical Euro 4 diesel (015C oil temp & 015E fuel rate OFF)
            "0100" -> encodeMask("00", setOf("04", "05", "0B", "0C", "0D", "0F", "10", "1F", "20"))
            "0120" -> encodeMask("20", setOf("21", "23", "2C", "2D", "2F", "33", "40"))
            "0140" -> encodeMask("40", setOf("46", "49", "60"))
            "0160" -> encodeMask("60", emptySet())
            "0104" -> "4104%02X".format((load * 255) / 100)
            "0105" -> "4105%02X".format(coolant + 40)
            "010B" -> "410B%02X".format(mapKpa)
            "010C" -> encodeTwoByte("0C", rpm * 4)
            "010D" -> "410D%02X".format(speed)
            "010F" -> "410F%02X".format(intake + 40)
            "0110" -> encodeTwoByte("10", mafScaled)
            "011F" -> encodeTwoByte("1F", runTime)
            "0121" -> encodeTwoByte("21", if (simStoredDtcs.isNotEmpty()) 42 else 0)
            "0123" -> encodeTwoByte("23", railRaw)
            "012C" -> "412C%02X".format((egrCmd * 255) / 100)
            "012D" -> "412D%02X".format(egrErr.coerceIn(0, 255))
            "012F" -> "412F%02X".format((64 * 255) / 100) // ~64% tank
            "0133" -> "4133%02X".format(baro)
            "0146" -> "4146%02X".format(24 + 40) // 24°C ambient
            "0149" -> "4149%02X".format((pedal * 255) / 100)
            "0902" -> encodeVinResponse("WF0JXXGAJJBU00001")
            // Mode 03: Stored DTCs
            "03" -> if (simStoredDtcs.isEmpty()) "4300" else "43%02X".format(simStoredDtcs.size) + simStoredDtcs.joinToString("")
            // Mode 07: Pending DTCs
            "07" -> if (simPendingDtcs.isEmpty()) "4700" else "47%02X".format(simPendingDtcs.size) + simPendingDtcs.joinToString("")
            // Mode 0A: Permanent DTCs (usually unsupported on Euro 4 diesels)
            "0A" -> return ObdResponse.Failure(ObdErrorType.NO_DATA, "NO DATA")
            // Mode 02: Freeze-frame snapshot for stored fault
            "0204" -> if (simStoredDtcs.isNotEmpty()) "420400%02X".format((68 * 255) / 100) else return ObdResponse.Failure(ObdErrorType.NO_DATA, "NO DATA")
            "0205" -> if (simStoredDtcs.isNotEmpty()) "420500%02X".format(91 + 40) else return ObdResponse.Failure(ObdErrorType.NO_DATA, "NO DATA")
            "020B" -> if (simStoredDtcs.isNotEmpty()) "420B00%02X".format(138) else return ObdResponse.Failure(ObdErrorType.NO_DATA, "NO DATA")
            "020C" -> if (simStoredDtcs.isNotEmpty()) "420C00%04X".format(2450 * 4) else return ObdResponse.Failure(ObdErrorType.NO_DATA, "NO DATA")
            "020D" -> if (simStoredDtcs.isNotEmpty()) "420D00%02X".format(78) else return ObdResponse.Failure(ObdErrorType.NO_DATA, "NO DATA")
            "020F" -> if (simStoredDtcs.isNotEmpty()) "420F00%02X".format(39 + 40) else return ObdResponse.Failure(ObdErrorType.NO_DATA, "NO DATA")
            "0210" -> if (simStoredDtcs.isNotEmpty()) "421000%04X".format((24.8 * 100).roundToInt()) else return ObdResponse.Failure(ObdErrorType.NO_DATA, "NO DATA")
            // Mode 04: Clear stored & pending DTCs
            "04" -> {
                simStoredDtcs.clear()
                simPendingDtcs.clear()
                "44"
            }
            // Read-only standard SAE UDS Mode 22 F4xx DIDs (for testing Mode 22 parser in simulator)
            "22F405" -> "62F405%02X".format(coolant + 40)
            "22F40C" -> "62F40C%04X".format((rpm * 4).coerceIn(0, 65535))
            "22F40D" -> "62F40D%02X".format(speed.coerceIn(0, 255))
            "22F442" -> "62F442%04X".format((voltage * 1000.0).roundToInt().coerceIn(0, 65535))
            else -> {
                if (cmd.startsWith("22") && cmd.length == 6) {
                    "7F2231" // UDS Negative Response: Request Out Of Range
                } else {
                    return ObdResponse.Failure(ObdErrorType.NO_DATA, "NO DATA")
                }
            }
        }
        return ObdParser.classifyResponse(raw)
    }

    override suspend fun disconnect() {
        isConnected = false
        ignitionOnlyMode = false
    }

    private fun elapsedSeconds(): Double = (System.currentTimeMillis() - startTimeMs) / 1000.0

    private fun currentSimSpeed(elapsed: Double): Int {
        val phase = (elapsed % 36.0) / 36.0
        val wave = (sin(phase * 2.0 * PI - PI / 2.0) + 1.0) / 2.0
        return (wave * 118.0).roundToInt().coerceIn(0, 145)
    }

    private fun currentSimRpm(elapsed: Double, speed: Int): Int {
        if (speed < 3) {
            val ripple = (sin(elapsed * 3.1) * 18.0).roundToInt()
            return (820 + ripple).coerceIn(780, 880)
        }
        val ratioRpm = when {
            speed < 20 -> 1100 + speed * 85
            speed < 40 -> 1300 + (speed - 20) * 75
            speed < 65 -> 1500 + (speed - 40) * 65
            speed < 95 -> 1750 + (speed - 65) * 45
            else -> 2100 + (speed - 95) * 32
        }
        return ratioRpm.coerceIn(800, 4800)
    }

    private fun encodeTwoByte(pid: String, raw: Int): String {
        val clamped = raw.coerceIn(0, 65535)
        return "41$pid%02X%02X".format((clamped shr 8) and 0xFF, clamped and 0xFF)
    }

    private fun encodeMask(blockPid: String, pids: Set<String>): String {
        val base = blockPid.toInt(16)
        val bytes = IntArray(4)
        for (pid in pids) {
            val num = pid.toInt(16)
            val offset = num - base - 1
            if (offset in 0..31) {
                bytes[offset / 8] = bytes[offset / 8] or (1 shl (7 - (offset % 8)))
            }
        }
        return "41$blockPid%02X%02X%02X%02X".format(bytes[0], bytes[1], bytes[2], bytes[3])
    }

    private fun encodeVinResponse(vin: String): String {
        val hex = vin.uppercase().map { "%02X".format(it.code) }.joinToString("")
        return "490201$hex"
    }
}
