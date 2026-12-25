package com.example

import com.example.obd.LiveTelemetry
import com.example.obd.ObdErrorType
import com.example.obd.ObdParser
import com.example.obd.ObdPidCatalog
import com.example.obd.ObdResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdParserTest {

    @Test
    fun parseRpm_spacedAndCompact() {
        val spaced = ObdParser.classifyResponse("41 0C 0C E4\r>")
        val compact = ObdParser.classifyResponse("410C0CE4>")
        assertEquals(825f, ObdParser.parseRpm(spaced))
        assertEquals(825f, ObdParser.parseRpm(compact))
    }

    @Test
    fun parseSpeed_validAndWithEcho() {
        val resp = ObdParser.classifyResponse("010D\r41 0D 5A\r>")
        assertEquals(90, ObdParser.parseSpeedKmh(resp))
    }

    @Test
    fun parseProtocol_can11Bit500k() {
        val auto = ObdParser.classifyResponse("A6\r>")
        val manual = ObdParser.classifyResponse("6>")
        val infoAuto = ObdParser.parseProtocol(auto)
        val infoManual = ObdParser.parseProtocol(manual)
        assertNotNull(infoAuto)
        assertEquals("A6", infoAuto?.code)
        assertTrue(infoAuto?.description?.contains("ISO 15765-4 CAN") == true)
        assertEquals("6", infoManual?.code)
    }

    @Test
    fun classifyErrors_allElmVariants() {
        val noData = ObdParser.classifyResponse("NO DATA\r>")
        val searching = ObdParser.classifyResponse("SEARCHING...\r>")
        val stopped = ObdParser.classifyResponse("STOPPED\r>")
        val unable = ObdParser.classifyResponse("UNABLE TO CONNECT\r>")
        val canErr = ObdParser.classifyResponse("CAN ERROR\r>")
        val unsupported = ObdParser.classifyResponse("?\r>")
        val empty = ObdParser.classifyResponse("  \r\n >")

        assertEquals(ObdErrorType.NO_DATA, (noData as ObdResponse.Failure).type)
        assertEquals(ObdErrorType.SEARCHING, (searching as ObdResponse.Failure).type)
        assertEquals(ObdErrorType.STOPPED, (stopped as ObdResponse.Failure).type)
        assertEquals(ObdErrorType.UNABLE_TO_CONNECT, (unable as ObdResponse.Failure).type)
        assertEquals(ObdErrorType.CAN_ERROR, (canErr as ObdResponse.Failure).type)
        assertEquals(ObdErrorType.UNSUPPORTED_COMMAND, (unsupported as ObdResponse.Failure).type)
        assertEquals(ObdErrorType.MALFORMED, (empty as ObdResponse.Failure).type)
    }

    @Test
    fun parseRpm_malformedReturnsNull() {
        val shortResp = ObdParser.classifyResponse("410C1A>")
        val garbage = ObdParser.classifyResponse("410CZZ11>")
        assertNull(ObdParser.parseRpm(shortResp))
        assertNull(ObdParser.parseRpm(garbage))
    }

    @Test
    fun parseSupportedPids_bitmaskBlock00() {
        // BE 1F A8 13 -> includes 01, 03, 04, 05, 06, 07, 0C, 0D, 0F, 10, 11, 1C, 1F, 20
        val resp = ObdParser.classifyResponse("41 00 BE 1F A8 13>")
        val pids = ObdPidCatalog.parseSupportedPids("00", resp)
        assertTrue(pids.contains("04"))
        assertTrue(pids.contains("05"))
        assertTrue(pids.contains("0C"))
        assertTrue(pids.contains("0D"))
        assertTrue(pids.contains("20"))
        assertTrue(!pids.contains("02"))
    }

    @Test
    fun parseLiveSensors_standardFormulas() {
        assertEquals(90, ObdPidCatalog.parseCoolantTempC(ObdParser.classifyResponse("410582")))
        assertEquals(30, ObdPidCatalog.parseIntakeAirTempC(ObdParser.classifyResponse("410F46")))
        assertEquals(180, ObdPidCatalog.parseMapKpa(ObdParser.classifyResponse("410BB4")))
        assertEquals(100, ObdPidCatalog.parseBarometricKpa(ObdParser.classifyResponse("413364")))
        assertEquals(50.0f, ObdPidCatalog.parseMafGps(ObdParser.classifyResponse("41101388"))!!, 0.01f)
        assertEquals(300.0f, ObdPidCatalog.parseFuelRailGaugeBar(ObdParser.classifyResponse("41230BB8"))!!, 0.1f)
        assertEquals(0.0f, ObdPidCatalog.parseEgrErrorPct(ObdParser.classifyResponse("412D80"))!!, 0.01f)
        assertEquals(5.0f, ObdPidCatalog.parseFuelRateLph(ObdParser.classifyResponse("415E0064"))!!, 0.01f)
        assertEquals(14.2f, ObdPidCatalog.parseBatteryVoltage(ObdParser.classifyResponse("14.2V"))!!, 0.01f)
    }

    @Test
    fun turboBoost_requiresBothMapAndBaro() {
        val withBoth = LiveTelemetry(mapKpa = 185, barometricKpa = 100)
        val missingBaro = LiveTelemetry(mapKpa = 185, barometricKpa = null)
        assertEquals(0.85f, withBoth.turboBoostBar!!, 0.001f)
        assertNull(missingBaro.turboBoostBar)
    }

    @Test
    fun parseVin_compactAndMask() {
        val vin = "WF0JXXGAJJBU00001"
        val hex = vin.map { "%02X".format(it.code) }.joinToString("")
        val parsed = ObdPidCatalog.parseVin(ObdParser.classifyResponse("490201$hex"))
        assertEquals(vin, parsed)
        assertEquals("WF0***********001", ObdPidCatalog.maskVin(vin))
    }
}
