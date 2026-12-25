package com.example.obd

import kotlin.math.abs

data class CustomPidDefinition(
    val id: String,
    val name: String,
    val command: String,
    val unit: String,
    val formula: String,
    val isEnabled: Boolean = true,
    val isExperimental: Boolean = true,
    val note: String? = null
)

data class ExperimentalPidReadout(
    val definitionId: String,
    val command: String,
    val rawHex: String,
    val dataBytes: List<Int>,
    val computedValue: Double?,
    val statusText: String,
    val isError: Boolean,
    val isSimulated: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

data class QuickProbeResult(
    val command: String,
    val rawHex: String,
    val dataBytes: List<Int>,
    val statusText: String,
    val isError: Boolean,
    val isSimulated: Boolean
)

sealed class CommandValidationResult {
    data class Valid(val normalizedCommand: String, val modeHex: String, val pidHex: String) : CommandValidationResult()
    data class Invalid(val reasonTr: String) : CommandValidationResult()
}

/**
 * Pure-Kotlin strict read-only validator for Mode 01 / 09 / 22 queries.
 * Blocks all diagnostic control, write, clear, security, routine, and AT commands.
 */
object CustomPidValidator {

    private val allowedModes = setOf("01", "09", "22")
    private val hexOnlyRegex = Regex("^[0-9A-F]+$")

    fun validateReadOnlyCommand(input: String): CommandValidationResult {
        val compact = input.trim().replace(" ", "").uppercase()
        if (compact.isEmpty()) {
            return CommandValidationResult.Invalid("Komut boş olamaz.")
        }
        if (compact.startsWith("AT") || compact.startsWith("ST")) {
            return CommandValidationResult.Invalid("Adaptör (AT/ST) komutlarına burada izin verilmez.")
        }
        if (!hexOnlyRegex.matches(compact)) {
            return CommandValidationResult.Invalid("Yalnızca onaltılık (0–9, A–F) karakterler kullanılabilir.")
        }
        if (compact.length < 4 || compact.length % 2 != 0) {
            return CommandValidationResult.Invalid("Geçersiz komut uzunluğu (örn. 0105 veya 22F405).")
        }
        val mode = compact.substring(0, 2)
        val pid = compact.substring(2)

        if (mode !in allowedModes) {
            return CommandValidationResult.Invalid(
                "Güvenlik engeli: Yalnızca salt okunur Mod 01, 09 ve 22 sorgularına izin verilir (girilen: Mod $mode)."
            )
        }
        when (mode) {
            "01", "09" -> if (pid.length != 2) {
                return CommandValidationResult.Invalid("Mod $mode için 2 haneli ölçüm kodu girilmelidir (örn. ${mode}05).")
            }
            "22" -> if (pid.length != 4) {
                return CommandValidationResult.Invalid("Mod 22 için 4 haneli sorgu kodu girilmelidir (örn. 22F405).")
            }
        }
        return CommandValidationResult.Valid(compact, mode, pid)
    }

    /**
     * Standard ISO 15031-5 / SAE J1979-DA UDS Mode 22 F4xx read-only reference examples.
     * These are NOT invented Ford-proprietary PIDs; they are explicitly labeled experimental.
     */
    fun standardExperimentalExamples(): List<CustomPidDefinition> = listOf(
        CustomPidDefinition(
            id = "std_22f405",
            name = "Soğutma Suyu (Mod 22)",
            command = "22F405",
            unit = "°C",
            formula = "A-40",
            isEnabled = true,
            isExperimental = true,
            note = "Standart F405 (Deneysel)"
        ),
        CustomPidDefinition(
            id = "std_22f40c",
            name = "Motor Devri (Mod 22)",
            command = "22F40C",
            unit = "dev/dk",
            formula = "(A*256+B)/4",
            isEnabled = true,
            isExperimental = true,
            note = "Standart F40C (Deneysel)"
        ),
        CustomPidDefinition(
            id = "std_22f40d",
            name = "Araç Hızı (Mod 22)",
            command = "22F40D",
            unit = "km/sa",
            formula = "A",
            isEnabled = true,
            isExperimental = true,
            note = "Standart F40D (Deneysel)"
        ),
        CustomPidDefinition(
            id = "std_22f442",
            name = "Kontrol Ünitesi Gerilimi (Mod 22)",
            command = "22F442",
            unit = "V",
            formula = "(A*256+B)/1000",
            isEnabled = true,
            isExperimental = true,
            note = "Standart F442 (Deneysel)"
        )
    )
}

/**
 * Extracts payload bytes (A, B, C, D...) after stripping the positive response header
 * (41/49/62 + echoed PID), and decodes UDS Negative Response Codes (7F xx yy).
 */
object ExperimentalResponseParser {

    fun parsePayloadBytes(modeHex: String, pidHex: String, rawCleaned: String): Pair<List<Int>?, String> {
        val hex = rawCleaned.replace(" ", "").replace("\r", "").replace("\n", "").uppercase()
        if (hex.isEmpty()) return null to "Boş yanıt"

        // Check UDS Negative Response: 7F <service> <NRC>
        val nrcIdx = hex.indexOf("7F$modeHex")
        if (nrcIdx >= 0 && hex.length >= nrcIdx + 6) {
            val nrc = hex.substring(nrcIdx + 4, nrcIdx + 6)
            return null to explainNrc(nrc)
        }

        val expectedModeByte = (modeHex.toIntOrNull(16) ?: return null to "Geçersiz mod") + 0x40
        val expectedHeader = "%02X%s".format(expectedModeByte, pidHex.uppercase())
        val headerIdx = hex.indexOf(expectedHeader)
        if (headerIdx < 0) {
            return null to "Beklenen başlık ($expectedHeader) bulunamadı"
        }

        val payloadHex = hex.substring(headerIdx + expectedHeader.length)
        if (payloadHex.length < 2) {
            return null to "Veri baytı yok"
        }
        val bytes = mutableListOf<Int>()
        var i = 0
        while (i + 1 < payloadHex.length) {
            val pair = payloadHex.substring(i, i + 2)
            val value = pair.toIntOrNull(16) ?: break
            bytes.add(value)
            i += 2
        }
        if (bytes.isEmpty()) return null to "Yanıt verisi çözülemedi"
        return bytes to "Başarılı"
    }

    fun explainNrc(nrcHex: String): String = when (nrcHex.uppercase()) {
        "10" -> "Olumsuz yanıt (Kod 10): Genel ret"
        "11" -> "Olumsuz yanıt (Kod 11): Hizmet desteklenmiyor"
        "12" -> "Olumsuz yanıt (Kod 12): Alt işlev desteklenmiyor"
        "13" -> "Olumsuz yanıt (Kod 13): Geçersiz mesaj uzunluğu"
        "22" -> "Olumsuz yanıt (Kod 22): Araç koşulları uygun değil"
        "31" -> "Olumsuz yanıt (Kod 31): İstek aralık dışında (ölçüm kodu yok)"
        "33" -> "Olumsuz yanıt (Kod 33): Güvenlik erişimi gerekli"
        "78" -> "Olumsuz yanıt (Kod 78): Yanıt bekleniyor"
        else -> "Olumsuz yanıt (Kod ${nrcHex.uppercase()})"
    }

    fun formatBytesPreview(bytes: List<Int>): String {
        if (bytes.isEmpty()) return "—"
        val labels = listOf("A", "B", "C", "D", "E", "F")
        return bytes.take(6).mapIndexed { idx, v -> "${labels[idx]}=$v" }.joinToString(", ")
    }
}

/**
 * Safe pure-Kotlin recursive-descent formula evaluator supporting variables A..D,
 * numeric literals, +, -, *, /, unary minus, and parentheses. No reflection or eval.
 */
object CustomPidFormula {

    fun validate(formula: String): String? {
        val trimmed = formula.trim()
        if (trimmed.isEmpty()) return "Formül boş olamaz."
        if (trimmed.length > 64) return "Formül çok uzun (maks. 64 karakter)."
        return try {
            val parser = Parser(trimmed, listOf(100, 50, 25, 10))
            parser.parseExpression()
            if (parser.hasRemaining()) {
                "Formülde beklenmeyen karakter: '${parser.peek()}'"
            } else {
                null
            }
        } catch (e: IllegalArgumentException) {
            e.message ?: "Geçersiz formül."
        }
    }

    fun evaluate(formula: String, dataBytes: List<Int>): Double? {
        val trimmed = formula.trim()
        if (trimmed.isEmpty() || dataBytes.isEmpty()) return null
        return try {
            val parser = Parser(trimmed, dataBytes)
            val result = parser.parseExpression()
            if (parser.hasRemaining() || result.isNaN() || result.isInfinite()) null else result
        } catch (_: Exception) {
            null
        }
    }

    fun formatValue(value: Double): String {
        val absVal = abs(value)
        return when {
            absVal >= 100.0 -> "%.1f".format(value)
            absVal >= 10.0 -> "%.2f".format(value)
            else -> "%.2f".format(value)
        }
    }

    private class Parser(
        raw: String,
        private val bytes: List<Int>
    ) {
        private val src = raw.replace(" ", "").replace(",", ".").uppercase()
        private var pos = 0

        fun hasRemaining(): Boolean = pos < src.length
        fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        fun parseExpression(): Double {
            var left = parseTerm()
            while (hasRemaining()) {
                when (peek()) {
                    '+' -> { pos++; left += parseTerm() }
                    '-' -> { pos++; left -= parseTerm() }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (hasRemaining()) {
                when (peek()) {
                    '*' -> { pos++; left *= parseFactor() }
                    '/' -> {
                        pos++
                        val right = parseFactor()
                        if (abs(right) < 1e-12) throw IllegalArgumentException("Sıfıra bölme hatası.")
                        left /= right
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseFactor(): Double {
            if (!hasRemaining()) throw IllegalArgumentException("Eksik ifade.")
            return when (val ch = peek()) {
                '+' -> { pos++; parseFactor() }
                '-' -> { pos++; -parseFactor() }
                '(' -> {
                    pos++
                    val value = parseExpression()
                    if (!hasRemaining() || peek() != ')') {
                        throw IllegalArgumentException("Kapanmamış parantez.")
                    }
                    pos++
                    value
                }
                'A', 'B', 'C', 'D' -> {
                    pos++
                    val idx = ch - 'A'
                    bytes.getOrNull(idx)?.toDouble()
                        ?: throw IllegalArgumentException("$ch baytı yanıt verisinde yok.")
                }
                in '0'..'9', '.' -> parseNumber()
                else -> throw IllegalArgumentException("Geçersiz karakter: '$ch'")
            }
        }

        private fun parseNumber(): Double {
            val start = pos
            var dotSeen = false
            while (hasRemaining()) {
                val ch = peek()
                if (ch in '0'..'9') {
                    pos++
                } else if (ch == '.' && !dotSeen) {
                    dotSeen = true
                    pos++
                } else {
                    break
                }
            }
            val token = src.substring(start, pos)
            return token.toDoubleOrNull() ?: throw IllegalArgumentException("Geçersiz sayı: '$token'")
        }
    }
}
