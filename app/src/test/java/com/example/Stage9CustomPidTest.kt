package com.example

import com.example.obd.CommandValidationResult
import com.example.obd.CustomPidFormula
import com.example.obd.CustomPidValidator
import com.example.obd.ExperimentalResponseParser
import com.example.obd.ObdResponse
import com.example.obd.SimulatorObdTransport
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage9CustomPidTest {

    @Test
    fun validator_allowsReadOnlyModes_01_09_22() {
        val ok01 = CustomPidValidator.validateReadOnlyCommand("0105")
        val ok09 = CustomPidValidator.validateReadOnlyCommand("0902")
        val ok22 = CustomPidValidator.validateReadOnlyCommand("22 f4 05")

        assertTrue(ok01 is CommandValidationResult.Valid)
        assertTrue(ok09 is CommandValidationResult.Valid)
        assertTrue(ok22 is CommandValidationResult.Valid)
        val valid22 = ok22 as CommandValidationResult.Valid
        assertEquals("22F405", valid22.normalizedCommand)
        assertEquals("22", valid22.modeHex)
        assertEquals("F405", valid22.pidHex)
    }

    @Test
    fun validator_blocksUnsafeAndInvalidCommands() {
        val blocked = listOf(
            "04",
            "0400",
            "1003",
            "1101",
            "14FFFFFF",
            "23000010",
            "2701",
            "2E123400",
            "2F123403",
            "3101FF00",
            "ATZ",
            "ATSP6",
            "STMA",
            "22F4",     // too short for Mode 22
            "010500",   // too long for Mode 01
            "22ZZ11",   // non-hex
            ""
        )
        blocked.forEach { cmd ->
            val res = CustomPidValidator.validateReadOnlyCommand(cmd)
            assertTrue("Expected $cmd to be blocked, got $res", res is CommandValidationResult.Invalid)
        }
    }

    @Test
    fun formulaEvaluator_handlesStandardExpressionsAndErrors() {
        assertEquals(88.0, CustomPidFormula.evaluate("A - 40", listOf(128))!!, 0.001)
        assertEquals(1726.0, CustomPidFormula.evaluate("(A*256+B)/4", listOf(0x1A, 0xF8))!!, 0.001)
        assertEquals(14.2, CustomPidFormula.evaluate("(A*256+B)/1000", listOf(0x37, 0x78))!!, 0.001)
        assertEquals(0.0, CustomPidFormula.evaluate("((A-128)*100)/128", listOf(128))!!, 0.001)
        assertEquals(-5.5, CustomPidFormula.evaluate("-5,5", listOf(0))!!, 0.001)
        assertEquals(30.0, CustomPidFormula.evaluate("A*2+B", listOf(10, 10))!!, 0.001)

        // Error cases
        assertNull(CustomPidFormula.evaluate("A / 0", listOf(10)))
        assertNull(CustomPidFormula.evaluate("A + B", listOf(10))) // missing B
        assertNotNull(CustomPidFormula.validate("(A+B"))
        assertNotNull(CustomPidFormula.validate("A + X"))
        assertNull(CustomPidFormula.validate("(A*256+B)/100"))
    }

    @Test
    fun responseParser_extractsBytesAndExplainsUdsNrc() {
        val (bytes22, status22) = ExperimentalResponseParser.parsePayloadBytes("22", "F405", "62 F4 05 82")
        assertEquals("Başarılı", status22)
        assertEquals(listOf(0x82), bytes22)

        val (bytes01, status01) = ExperimentalResponseParser.parsePayloadBytes("01", "0C", "410C1AF8")
        assertEquals("Başarılı", status01)
        assertEquals(listOf(0x1A, 0xF8), bytes01)

        val (nrcBytes, nrcStatus) = ExperimentalResponseParser.parsePayloadBytes("22", "1234", "7F 22 31")
        assertNull(nrcBytes)
        assertTrue(nrcStatus.contains("Kod 31"))

        val (nrc11Bytes, nrc11Status) = ExperimentalResponseParser.parsePayloadBytes("22", "F405", "7F2211")
        assertNull(nrc11Bytes)
        assertTrue(nrc11Status.contains("Kod 11"))
    }

    @Test
    fun simulator_handlesMode22StandardDidsAndReturnsNrc31ForUnknown() = runTest {
        val sim = SimulatorObdTransport()
        sim.connect()

        val respTemp = sim.sendCommand("22F405", 1000L)
        assertTrue(respTemp is ObdResponse.Success)
        val (tempBytes, _) = ExperimentalResponseParser.parsePayloadBytes(
            "22",
            "F405",
            (respTemp as ObdResponse.Success).cleaned
        )
        assertNotNull(tempBytes)
        val tempVal = CustomPidFormula.evaluate("A-40", tempBytes!!)
        assertNotNull(tempVal)
        assertTrue(tempVal!! in 60.0..105.0)

        val respVolt = sim.sendCommand("22F442", 1000L)
        assertTrue(respVolt is ObdResponse.Success)
        val (voltBytes, _) = ExperimentalResponseParser.parsePayloadBytes(
            "22",
            "F442",
            (respVolt as ObdResponse.Success).cleaned
        )
        val voltVal = CustomPidFormula.evaluate("(A*256+B)/1000", voltBytes!!)
        assertTrue(voltVal!! in 11.5..15.0)

        val respUnknown = sim.sendCommand("221234", 1000L)
        assertTrue(respUnknown is ObdResponse.Success)
        val (unkBytes, unkStatus) = ExperimentalResponseParser.parsePayloadBytes(
            "22",
            "1234",
            (respUnknown as ObdResponse.Success).cleaned
        )
        assertNull(unkBytes)
        assertTrue(unkStatus.contains("Kod 31"))

        sim.disconnect()
    }
}
