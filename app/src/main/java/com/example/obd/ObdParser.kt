package com.example.obd

/**
 * Stateless ELM327 / OBD-II response parser with explicit error classification.
 * Pure Kotlin so it is easy to verify with local JVM unit tests.
 */
object ObdParser {

    private val whitespaceRegex = Regex("\\s+")
    private val hexTokenRegex = Regex("^[0-9A-F]+$")

    /**
     * Normalizes a raw ELM327 response (strips trailing prompt '>', CR/LF, echoes).
     */
    fun classifyResponse(rawInput: String): ObdResponse {
        val raw = rawInput.trim()
        val upper = raw
            .replace(">", "")
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(whitespaceRegex, " ")
            .trim()
            .uppercase()

        if (upper.isEmpty()) {
            return ObdResponse.Failure(ObdErrorType.MALFORMED, raw)
        }

        // Order matters: check explicit ELM327 error/status phrases first
        return when {
            upper.contains("UNABLE TO CONNECT") ->
                ObdResponse.Failure(ObdErrorType.UNABLE_TO_CONNECT, raw)
            upper.contains("CAN ERROR") ->
                ObdResponse.Failure(ObdErrorType.CAN_ERROR, raw)
            upper.contains("NO DATA") ->
                ObdResponse.Failure(ObdErrorType.NO_DATA, raw)
            upper.contains("STOPPED") ->
                ObdResponse.Failure(ObdErrorType.STOPPED, raw)
            upper.contains("BUS INIT") && upper.contains("ERROR") ->
                ObdResponse.Failure(ObdErrorType.UNABLE_TO_CONNECT, raw)
            upper == "?" || upper.endsWith(" ?") ->
                ObdResponse.Failure(ObdErrorType.UNSUPPORTED_COMMAND, raw)
            upper.contains("SEARCHING") && extractHexBytes(upper, expectedHeader = "41") == null ->
                ObdResponse.Failure(ObdErrorType.SEARCHING, raw)
            else -> {
                val cleaned = upper.removePrefix("SEARCHING...").removePrefix("SEARCHING").trim()
                ObdResponse.Success(raw = raw, cleaned = cleaned)
            }
        }
    }

    /**
     * Parses PID 010C (Engine RPM). Formula: ((A * 256) + B) / 4.
     * Supports spaced ("41 0C 1A F8") and compact ("410C1AF8", ATS0) responses.
     */
    fun parseRpm(response: ObdResponse): Float? {
        if (response !is ObdResponse.Success) return null
        val bytes = extractPidDataBytes(response.cleaned, modeEcho = "41", pid = "0C", requiredBytes = 2)
            ?: return null
        val a = bytes[0]
        val b = bytes[1]
        return ((a * 256) + b) / 4f
    }

    /**
     * Parses PID 010D (Vehicle Speed in km/h). Formula: A.
     * Supports spaced ("41 0D 50") and compact ("410D50", ATS0) responses.
     */
    fun parseSpeedKmh(response: ObdResponse): Int? {
        if (response !is ObdResponse.Success) return null
        val bytes = extractPidDataBytes(response.cleaned, modeEcho = "41", pid = "0D", requiredBytes = 1)
            ?: return null
        return bytes[0]
    }

    /**
     * Maps ATDPN response code (e.g. "6", "A6") to a readable protocol description.
     */
    fun parseProtocol(response: ObdResponse): ObdProtocolInfo? {
        if (response !is ObdResponse.Success) return null
        val compact = response.cleaned.replace(" ", "").uppercase()
        val code = if (compact.startsWith("A") && compact.length == 2) {
            compact.substring(1)
        } else {
            compact.takeLast(1)
        }
        val description = when (code) {
            "0" -> "Otomatik"
            "1" -> "SAE J1850 PWM (41.6 kbaud)"
            "2" -> "SAE J1850 VPW (10.4 kbaud)"
            "3" -> "ISO 9141-2 (5 baud)"
            "4" -> "ISO 14230-4 KWP (5 baud)"
            "5" -> "ISO 14230-4 KWP (hızlı)"
            "6" -> "ISO 15765-4 CAN (11 bit, 500 kbaud)"
            "7" -> "ISO 15765-4 CAN (29 bit, 500 kbaud)"
            "8" -> "ISO 15765-4 CAN (11 bit, 250 kbaud)"
            "9" -> "ISO 15765-4 CAN (29 bit, 250 kbaud)"
            "A" -> "SAE J1939 CAN (29 bit, 250 kbaud)"
            "B" -> "Kullanıcı1 CAN (11 bit, 125 kbaud)"
            "C" -> "Kullanıcı2 CAN (11 bit, 50 kbaud)"
            else -> return null
        }
        return ObdProtocolInfo(code = compact, description = description)
    }

    private fun extractHexBytes(cleanedUpper: String, expectedHeader: String): List<Int>? {
        val compact = cleanedUpper.replace(" ", "")
        val idx = compact.indexOf(expectedHeader)
        if (idx < 0) return null
        val tail = compact.substring(idx)
        if (!hexTokenRegex.matches(tail) || tail.length < 4 || tail.length % 2 != 0) return null
        return tail.chunked(2).map { it.toInt(16) }
    }

    private fun extractPidDataBytes(
        cleanedUpper: String,
        modeEcho: String,
        pid: String,
        requiredBytes: Int
    ): List<Int>? {
        // Strip non-hex noise such as command echo (e.g., "010C") before response header
        val compact = cleanedUpper.replace(" ", "")
        val signature = modeEcho + pid
        val startIdx = compact.indexOf(signature)
        if (startIdx < 0) return null
        val dataStart = startIdx + signature.length
        val neededChars = requiredBytes * 2
        if (compact.length < dataStart + neededChars) return null
        val dataHex = compact.substring(dataStart, dataStart + neededChars)
        if (!hexTokenRegex.matches(dataHex)) return null
        return dataHex.chunked(2).map { it.toInt(16) }
    }
}
