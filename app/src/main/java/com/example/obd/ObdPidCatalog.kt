package com.example.obd

/**
 * Pure Kotlin SAE J1979 PID bitmask scanner and value decoders.
 * Only verified standard OBD-II formulas are included; no fabricated Mode 22 PIDs.
 */
object ObdPidCatalog {

    private val hexOnlyRegex = Regex("^[0-9A-F]+$")

    /**
     * Decodes a Mode 01 supported-PIDs bitmask response (0100, 0120, 0140, 0160).
     * Each 4-byte block lists 32 PIDs starting at (blockStart + 1).
     */
    fun parseSupportedPids(blockPid: String, response: ObdResponse): Set<String> {
        if (response !is ObdResponse.Success) return emptySet()
        val pidUpper = blockPid.uppercase().padStart(2, '0')
        val bytes = extractMode01Bytes(response.cleaned, pidUpper, requiredBytes = 4)
            ?: return emptySet()
        val base = pidUpper.toIntOrNull(16) ?: return emptySet()

        val result = linkedSetOf<String>()
        for (byteIdx in 0..3) {
            val value = bytes[byteIdx]
            for (bit in 7 downTo 0) {
                if ((value and (1 shl bit)) != 0) {
                    val offset = byteIdx * 8 + (7 - bit) + 1
                    result.add("%02X".format(base + offset))
                }
            }
        }
        return result
    }

    /** Mode 01 PID 04: Calculated engine load (%) = A * 100 / 255 */
    fun parseEngineLoadPct(response: ObdResponse): Float? =
        singleByte(response, "04")?.let { (it * 100f) / 255f }

    /** Mode 01 PID 05: Engine coolant temperature (°C) = A - 40 */
    fun parseCoolantTempC(response: ObdResponse): Int? =
        singleByte(response, "05")?.minus(40)

    /** Mode 01 PID 0B: Intake manifold absolute pressure (kPa) = A */
    fun parseMapKpa(response: ObdResponse): Int? =
        singleByte(response, "0B")

    /** Mode 01 PID 0F: Intake air temperature (°C) = A - 40 */
    fun parseIntakeAirTempC(response: ObdResponse): Int? =
        singleByte(response, "0F")?.minus(40)

    /** Mode 01 PID 10: MAF air flow rate (g/s) = (A*256 + B) / 100 */
    fun parseMafGps(response: ObdResponse): Float? =
        twoBytes(response, "10")?.let { (a, b) -> ((a * 256) + b) / 100f }

    /** Mode 01 PID 11: Throttle position (%) = A * 100 / 255 */
    fun parseThrottlePct(response: ObdResponse): Float? =
        singleByte(response, "11")?.let { (it * 100f) / 255f }

    /** Mode 01 PID 1F: Run time since engine start (seconds) = A*256 + B */
    fun parseRunTimeSec(response: ObdResponse): Int? =
        twoBytes(response, "1F")?.let { (a, b) -> (a * 256) + b }

    /** Mode 01 PID 21: Distance traveled with MIL on (km) = A*256 + B */
    fun parseDistanceWithMilKm(response: ObdResponse): Int? =
        twoBytes(response, "21")?.let { (a, b) -> (a * 256) + b }

    /** Mode 01 PID 22: Fuel rail pressure rel. to manifold vacuum (bar) = ((A*256+B)*0.079)/100 */
    fun parseFuelRailRelBar(response: ObdResponse): Float? =
        twoBytes(response, "22")?.let { (a, b) -> (((a * 256) + b) * 0.079f) / 100f }

    /** Mode 01 PID 23: Fuel rail gauge pressure diesel/direct (bar) = ((A*256+B)*10)/100 */
    fun parseFuelRailGaugeBar(response: ObdResponse): Float? =
        twoBytes(response, "23")?.let { (a, b) -> (((a * 256) + b) * 10f) / 100f }

    /** Mode 01 PID 2C: Commanded EGR (%) = A * 100 / 255 */
    fun parseEgrCommandedPct(response: ObdResponse): Float? =
        singleByte(response, "2C")?.let { (it * 100f) / 255f }

    /** Mode 01 PID 2D: EGR Error (%) = (A * 100 / 128) - 100 */
    fun parseEgrErrorPct(response: ObdResponse): Float? =
        singleByte(response, "2D")?.let { ((it * 100f) / 128f) - 100f }

    /** Mode 01 PID 2F: Fuel tank level (%) = A * 100 / 255 */
    fun parseFuelLevelPct(response: ObdResponse): Float? =
        singleByte(response, "2F")?.let { (it * 100f) / 255f }

    /** Mode 01 PID 33: Absolute barometric pressure (kPa) = A */
    fun parseBarometricKpa(response: ObdResponse): Int? =
        singleByte(response, "33")

    /** Mode 01 PID 46: Ambient air temperature (°C) = A - 40 */
    fun parseAmbientTempC(response: ObdResponse): Int? =
        singleByte(response, "46")?.minus(40)

    /** Mode 01 PID 49: Accelerator pedal position D (%) = A * 100 / 255 */
    fun parsePedalPct(response: ObdResponse): Float? =
        singleByte(response, "49")?.let { (it * 100f) / 255f }

    /** Mode 01 PID 5C: Engine oil temperature (°C) = A - 40 */
    fun parseOilTempC(response: ObdResponse): Int? =
        singleByte(response, "5C")?.minus(40)

    /** Mode 01 PID 5E: Engine fuel rate (L/h) = (A*256 + B) / 20 */
    fun parseFuelRateLph(response: ObdResponse): Float? =
        twoBytes(response, "5E")?.let { (a, b) -> ((a * 256) + b) / 20f }

    /** ATRV: Adapter battery voltage, e.g. "12.6V" or "14.2 V" */
    fun parseBatteryVoltage(response: ObdResponse): Float? {
        if (response !is ObdResponse.Success) return null
        val match = Regex("(\\d{1,2}[.,]\\d{1,2})").find(response.cleaned) ?: return null
        return match.groupValues[1].replace(',', '.').toFloatOrNull()?.takeIf { it in 5f..25f }
    }

    /**
     * Mode 09 PID 02: Decodes Vehicle Identification Number (VIN).
     * Handles both single-line compact ("490201...") and ISO-TP multi-frame ("0: 49 02 01 ... 1: ...") formats.
     */
    fun parseVin(response: ObdResponse): String? {
        if (response !is ObdResponse.Success) return null
        // Strip ISO-TP frame indexes like "0:", "1:", "2:" and optional length byte "014"
        val cleaned = response.cleaned
            .replace(Regex("\\b[0-9A-F]:"), " ")
            .replace(" ", "")
            .uppercase()

        val sigIdx = cleaned.indexOf("4902")
        if (sigIdx < 0) return null
        var payload = cleaned.substring(sigIdx + 4)
        // Skip frame message-count byte (usually "01") if present
        if (payload.startsWith("01") && payload.length >= 36) {
            payload = payload.substring(2)
        }
        if (payload.length % 2 != 0) return null
        val chars = StringBuilder()
        for (pair in payload.chunked(2)) {
            if (!hexOnlyRegex.matches(pair)) continue
            val code = pair.toInt(16)
            if (code in 0x30..0x39 || code in 0x41..0x5A) {
                chars.append(code.toChar())
            }
        }
        val vin = chars.toString().trim()
        return vin.takeIf { it.length == 17 } ?: vin.takeIf { it.length >= 10 }
    }

    private fun singleByte(response: ObdResponse, pid: String): Int? {
        if (response !is ObdResponse.Success) return null
        return extractMode01Bytes(response.cleaned, pid, 1)?.get(0)
    }

    private fun twoBytes(response: ObdResponse, pid: String): Pair<Int, Int>? {
        if (response !is ObdResponse.Success) return null
        val bytes = extractMode01Bytes(response.cleaned, pid, 2) ?: return null
        return bytes[0] to bytes[1]
    }

    private fun extractMode01Bytes(
        cleanedUpper: String,
        pid: String,
        requiredBytes: Int
    ): List<Int>? {
        val compact = cleanedUpper.replace(" ", "")
        val signature = "41${pid.uppercase()}"
        val idx = compact.indexOf(signature)
        if (idx < 0) return null
        val dataStart = idx + signature.length
        val needed = requiredBytes * 2
        if (compact.length < dataStart + needed) return null
        val hexSlice = compact.substring(dataStart, dataStart + needed)
        if (!hexOnlyRegex.matches(hexSlice)) return null
        return hexSlice.chunked(2).map { it.toInt(16) }
    }

    fun maskVin(vin: String): String {
        if (vin.length <= 6) return "****"
        return vin.take(3) + "*".repeat(vin.length - 6) + vin.takeLast(3)
    }

    fun formatDuration(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        val hours = mins / 60
        return if (hours > 0) {
            "%d sa %02d dk".format(hours, mins % 60)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }
}
