package com.example

import com.example.obd.DtcCatalog
import com.example.obd.ObdParser
import com.example.obd.ObdResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DtcParserTest {

    @Test
    fun parseMode03_withCanCountByte_decodesKnownAndUnknown() {
        val resp = ObdParser.classifyResponse("430204011234")
        val codes = DtcCatalog.parseDtcResponse("43", resp)
        assertEquals(listOf("P0401", "P1234"), codes)
    }

    @Test
    fun parseMode03_skipsZeroPadding() {
        val resp = ObdParser.classifyResponse("43040100000000")
        val codes = DtcCatalog.parseDtcResponse("43", resp)
        assertEquals(listOf("P0401"), codes)
    }

    @Test
    fun parseMode03_emptyResponse_returnsEmptyList() {
        val resp = ObdParser.classifyResponse("4300")
        assertTrue(DtcCatalog.parseDtcResponse("43", resp).isEmpty())
    }

    @Test
    fun parseMode07_andPrefixTypes_decodeP_C_B_U() {
        // P0299 = 0x0299, C0123 = 0x4123, B0001 = 0x8001, U0100 = 0xC100
        val resp = ObdParser.classifyResponse("4704029941238001C100")
        val codes = DtcCatalog.parseDtcResponse("47", resp)
        assertEquals(listOf("P0299", "C0123", "B0001", "U0100"), codes)
    }

    @Test
    fun parseMultiFrameIsoTp_stripsFrameIndexes() {
        val raw = "0: 43 02 04 01 1: 02 99 00 00"
        val resp = ObdResponse.Success(raw = raw, cleaned = raw)
        val codes = DtcCatalog.parseDtcResponse("43", resp)
        assertEquals(listOf("P0401", "P0299"), codes)
    }

    @Test
    fun describeCode_doesNotInventUnknownManufacturerCodeMeaning() {
        val (knownDesc, isKnown) = DtcCatalog.describeCode("P0401")
        assertTrue(isKnown)
        assertTrue(knownDesc.contains("EGR"))

        val (unknownDesc, isUnknownKnown) = DtcCatalog.describeCode("P1234")
        assertFalse(isUnknownKnown)
        assertTrue(unknownDesc.contains("Anlam uydurulmadı"))
        assertTrue(unknownDesc.contains("P1234"))
    }

    @Test
    fun parseFreezeFrameByte_handlesFrameIndexAndValues() {
        // 42 0C 00 26 48 -> RPM = (0x26*256 + 0x48)/4 = 2450
        val rpmResp = ObdParser.classifyResponse("420C002648")
        val rpmBytes = DtcCatalog.parseFreezeFrameByte("0C", rpmResp, 2)
        assertNotNull(rpmBytes)
        assertEquals(2450, ((rpmBytes!![0] * 256) + rpmBytes[1]) / 4)

        // Single byte without frame index
        val loadResp = ObdParser.classifyResponse("4204AD")
        val loadBytes = DtcCatalog.parseFreezeFrameByte("04", loadResp, 1)
        assertEquals(listOf(0xAD), loadBytes)

        // Wrong header returns null
        val wrong = ObdParser.classifyResponse("410C2648")
        assertNull(DtcCatalog.parseFreezeFrameByte("0C", wrong, 2))
    }
}
