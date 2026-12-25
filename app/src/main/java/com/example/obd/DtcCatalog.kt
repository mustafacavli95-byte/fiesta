package com.example.obd

data class ParsedDtcBatch(
    val storedCodes: List<String> = emptyList(),
    val pendingCodes: List<String> = emptyList(),
    val permanentCodes: List<String> = emptyList(),
    val freezeFrameSummary: String? = null
)

/**
 * Pure Kotlin SAE J2012 DTC decoder and conservative Turkish generic dictionary.
 * For unknown manufacturer-specific codes (e.g., P1xxx), it explicitly returns a
 * generic "description unknown" message instead of inventing meanings.
 */
object DtcCatalog {

    private val hexOnlyRegex = Regex("^[0-9A-F]+$")

    private val genericDescriptionsTr: Map<String, String> = mapOf(
        "P0087" to "Ortak yakıt hattı basıncı çok düşük",
        "P0088" to "Ortak yakıt hattı basıncı çok yüksek",
        "P0093" to "Yakıt sisteminde büyük sızıntı tespit edildi",
        "P0100" to "Hava akışmetre devresi arızası",
        "P0101" to "Hava akışmetre aralık / performans sorunu",
        "P0102" to "Hava akışmetre devre girişi düşük",
        "P0103" to "Hava akışmetre devre girişi yüksek",
        "P0105" to "Emme manifoldu mutlak basınç sensörü devresi arızası",
        "P0106" to "Emme manifoldu mutlak basınç sensörü performans sorunu",
        "P0107" to "Emme manifoldu mutlak basınç sensörü girişi düşük",
        "P0108" to "Emme manifoldu mutlak basınç sensörü girişi yüksek",
        "P0110" to "Emme havası sıcaklık sensörü arızası",
        "P0111" to "Emme havası sıcaklık sensörü performans sorunu",
        "P0112" to "Emme havası sıcaklık sensörü girişi düşük",
        "P0113" to "Emme havası sıcaklık sensörü girişi yüksek",
        "P0115" to "Motor soğutma suyu sıcaklık sensörü arızası",
        "P0116" to "Soğutma suyu sıcaklık sensörü performans sorunu",
        "P0117" to "Soğutma suyu sıcaklık sensörü girişi düşük",
        "P0118" to "Soğutma suyu sıcaklık sensörü girişi yüksek",
        "P0120" to "Gaz kelebeği / pedal konumu sensörü A arızası",
        "P0128" to "Soğutma suyu sıcaklığı termostat açma eşiğinin altında",
        "P0190" to "Ortak yakıt hattı basınç sensörü devresi arızası",
        "P0191" to "Ortak yakıt hattı basınç sensörü performans sorunu",
        "P0192" to "Ortak yakıt hattı basınç sensörü girişi düşük",
        "P0193" to "Ortak yakıt hattı basınç sensörü girişi yüksek",
        "P0201" to "1. silindir enjektör devresi arızası",
        "P0202" to "2. silindir enjektör devresi arızası",
        "P0203" to "3. silindir enjektör devresi arızası",
        "P0204" to "4. silindir enjektör devresi arızası",
        "P0234" to "Turbo aşırı doldurma basıncı durumu",
        "P0235" to "Turbo doldurma basınç sensörü A devresi arızası",
        "P0299" to "Turbo düşük doldurma basıncı durumu",
        "P0300" to "Rastgele / çoklu silindir yanma / tekleme hatası",
        "P0301" to "1. silindir yanma / tekleme hatası",
        "P0302" to "2. silindir yanma / tekleme hatası",
        "P0303" to "3. silindir yanma / tekleme hatası",
        "P0304" to "4. silindir yanma / tekleme hatası",
        "P0335" to "Krank mili konum sensörü devresi arızası",
        "P0340" to "Eksantrik mili konum sensörü devresi arızası",
        "P0380" to "Kızdırma bujisi / ön ısıtıcı devresi A arızası",
        "P0400" to "Egzoz gazı geri çevirimi (EGR) akış arızası",
        "P0401" to "Egzoz gazı geri çevirimi (EGR) yetersiz akış",
        "P0402" to "Egzoz gazı geri çevirimi (EGR) aşırı akış",
        "P0404" to "Egzoz gazı geri çevirimi (EGR) kontrol devresi performans sorunu",
        "P0405" to "Egzoz gazı geri çevirimi (EGR) sensörü A girişi düşük",
        "P0406" to "Egzoz gazı geri çevirimi (EGR) sensörü A girişi yüksek",
        "P0489" to "Egzoz gazı geri çevirimi (EGR) kontrol devresi düşük",
        "P0490" to "Egzoz gazı geri çevirimi (EGR) kontrol devresi yüksek",
        "P0500" to "Araç hız sensörü arızası",
        "P0562" to "Sistem gerilimi düşük",
        "P0563" to "Sistem gerilimi yüksek",
        "P0606" to "Motor kontrol ünitesi işlemci hatası",
        "P0670" to "Kızdırma bujisi kontrol modülü devresi arızası",
        "P0671" to "1. silindir kızdırma bujisi devresi arızası",
        "P0672" to "2. silindir kızdırma bujisi devresi arızası",
        "P0673" to "3. silindir kızdırma bujisi devresi arızası",
        "P0674" to "4. silindir kızdırma bujisi devresi arızası",
        "U0100" to "Motor kontrol ünitesi ile iletişim kaybı",
        "U0121" to "ABS kontrol ünitesi ile iletişim kaybı",
        "U0155" to "Gösterge paneli ile iletişim kaybı"
    )

    fun describeCode(code: String): Pair<String, Boolean> {
        val upper = code.uppercase().trim()
        val known = genericDescriptionsTr[upper]
        return if (known != null) {
            known to true
        } else {
            "Üreticiye özel veya bilinmeyen kod ($upper). Anlam uydurulmadı; servis dokümanıyla doğrulayın." to false
        }
    }

    /**
     * Parses Mode 03 (header 43), Mode 07 (header 47), or Mode 0A (header 4A) responses.
     * Handles single-line and ISO-TP multi-frame prefixes (e.g. "0: 43 ... 1: ...").
     */
    fun parseDtcResponse(expectedHeader: String, response: ObdResponse): List<String> {
        if (response !is ObdResponse.Success) return emptyList()
        val header = expectedHeader.uppercase()
        val cleaned = response.cleaned
            .replace(Regex("\\b[0-9A-F]:"), " ")
            .replace(" ", "")
            .uppercase()

        val sigIdx = cleaned.indexOf(header)
        if (sigIdx < 0) return emptyList()
        var payload = cleaned.substring(sigIdx + header.length)
        if (!hexOnlyRegex.matches(payload) || payload.length < 4) return emptyList()

        // CAN ISO 15765 responses include a 1-byte DTC count immediately after 43/47/4A
        // (e.g. "43 02 04 01 12 34"). If remaining length % 4 == 2, skip the count byte.
        if (payload.length % 4 == 2) {
            payload = payload.substring(2)
        }

        val codes = linkedSetOf<String>()
        for (chunk in payload.chunked(4)) {
            if (chunk.length != 4 || chunk == "0000") continue
            val b1 = chunk.substring(0, 2).toIntOrNull(16) ?: continue
            val b2 = chunk.substring(2, 4).toIntOrNull(16) ?: continue
            codes.add(decodeTwoBytes(b1, b2))
        }
        return codes.toList()
    }

    private fun decodeTwoBytes(b1: Int, b2: Int): String {
        val prefix = when ((b1 shr 6) and 0x03) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            else -> 'U'
        }
        val d2 = (b1 shr 4) and 0x03
        val d3 = b1 and 0x0F
        return "%c%d%X%02X".format(prefix, d2, d3, b2)
    }

    /**
     * Parses a single Mode 02 freeze-frame PID response (e.g. "42 0C 00 0C E4" -> RPM).
     */
    fun parseFreezeFrameByte(pid: String, response: ObdResponse, expectedBytes: Int): List<Int>? {
        if (response !is ObdResponse.Success) return null
        val compact = response.cleaned.replace(" ", "").uppercase()
        val sig = "42${pid.uppercase()}"
        val idx = compact.indexOf(sig)
        if (idx < 0) return null
        var data = compact.substring(idx + sig.length)
        // Skip frame index byte "00" if present
        if (data.startsWith("00") && data.length >= (expectedBytes + 1) * 2) {
            data = data.substring(2)
        }
        val needed = expectedBytes * 2
        if (data.length < needed) return null
        val slice = data.substring(0, needed)
        if (!hexOnlyRegex.matches(slice)) return null
        return slice.chunked(2).map { it.toInt(16) }
    }
}
