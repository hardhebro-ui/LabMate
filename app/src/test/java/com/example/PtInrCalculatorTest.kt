package com.example

import com.example.domain.CalculationOutcome
import com.example.domain.FieldValidationError
import com.example.domain.PtInrCalculator
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PtInrCalculatorTest {

    @Test
    fun `exact formula matches defaults for Patient PT 14 Control PT 14 ISI 1_1`() {
        val result = PtInrCalculator.evaluate(
            patientPtRaw = "14",
            controlPtRaw = "14",
            isiRaw = "1.1",
        )
        assertNull(result.patientPtError)
        assertNull(result.controlPtError)
        assertNull(result.isiError)

        val success = result.outcome as CalculationOutcome.Success
        assertEquals("1.000000000", success.formattedRatio)
        assertEquals("1.000000000", success.formattedInr)
    }

    @Test
    fun `exact 9 decimal places for Patient PT 28 Control PT 14 ISI 1_1`() {
        val result = PtInrCalculator.evaluate(
            patientPtRaw = "28.000",
            controlPtRaw = "14",
            isiRaw = "1.1",
        )
        val success = result.outcome as CalculationOutcome.Success
        val expectedRatio = 28.0 / 14.0
        val expectedInr = expectedRatio.pow(1.1)

        assertEquals(expectedRatio, success.ratio, 0.0)
        assertEquals(expectedInr, success.inr, 0.0)
        assertEquals("2.000000000", success.formattedRatio)
        assertEquals("2.143546925", success.formattedInr)
    }

    @Test
    fun `exact 9 decimal places for millisecond stopwatch value 17_342`() {
        val result = PtInrCalculator.evaluate(
            patientPtRaw = "17.342",
            controlPtRaw = "14",
            isiRaw = "1.1",
        )
        val success = result.outcome as CalculationOutcome.Success
        val expectedRatio = 17.342 / 14.0
        val expectedInr = expectedRatio.pow(1.1)

        assertEquals(PtInrCalculator.formatNineDecimals(expectedRatio), success.formattedRatio)
        assertEquals(PtInrCalculator.formatNineDecimals(expectedInr), success.formattedInr)
        assertEquals(9, success.formattedRatio.substringAfter('.').length)
        assertEquals(9, success.formattedInr.substringAfter('.').length)
    }

    @Test
    fun `accepts comma decimal separator`() {
        val result = PtInrCalculator.evaluate(
            patientPtRaw = "21,0",
            controlPtRaw = "14",
            isiRaw = "1,1",
        )
        val success = result.outcome as CalculationOutcome.Success
        assertEquals("1.500000000", success.formattedRatio)
        assertEquals(PtInrCalculator.formatNineDecimals((1.5).pow(1.1)), success.formattedInr)
    }

    @Test
    fun `prevents division by zero when Control PT is zero`() {
        val result = PtInrCalculator.evaluate(
            patientPtRaw = "14.5",
            controlPtRaw = "0",
            isiRaw = "1.1",
        )
        assertEquals(FieldValidationError.DIVISION_BY_ZERO, result.controlPtError)
        assertTrue(result.outcome is CalculationOutcome.Invalid)
    }

    @Test
    fun `flags non-positive Patient PT and ISI`() {
        val result = PtInrCalculator.evaluate(
            patientPtRaw = "-5",
            controlPtRaw = "14",
            isiRaw = "0",
        )
        assertEquals(FieldValidationError.MUST_BE_POSITIVE, result.patientPtError)
        assertEquals(FieldValidationError.MUST_BE_POSITIVE, result.isiError)
        assertTrue(result.outcome is CalculationOutcome.Invalid)
    }

    @Test
    fun `returns awaiting input when Patient PT is blank`() {
        val result = PtInrCalculator.evaluate(
            patientPtRaw = "",
            controlPtRaw = "14",
            isiRaw = "1.1",
        )
        assertNull(result.patientPtError)
        assertNull(result.controlPtError)
        assertNull(result.isiError)
        assertTrue(result.outcome is CalculationOutcome.AwaitingInput)
    }

    @Test
    fun `formats stopwatch seconds with millisecond precision`() {
        assertEquals("00.000", PtInrCalculator.formatStopwatchSeconds(0L))
        assertEquals("08.452", PtInrCalculator.formatStopwatchSeconds(8_452L))
        assertEquals("14.327", PtInrCalculator.formatStopwatchSeconds(14_327L))
        assertEquals("125.004", PtInrCalculator.formatStopwatchSeconds(125_004L))
        assertEquals("02:05.004", PtInrCalculator.formatMinutesSeconds(125_004L))
        assertEquals("14.327", PtInrCalculator.formatPtFromMillis(14_327L))
        assertEquals("8.452", PtInrCalculator.formatPtFromMillis(8_452L))
    }

    @Test
    fun `monotonic delta handles normal advance and reboot guard`() {
        assertEquals(14_327L, PtInrCalculator.elapsedMillisBetween(1_000_000_000L, 15_327_450_000L))
        assertEquals(0L, PtInrCalculator.elapsedMillisBetween(50_000_000_000L, 1_000_000_000L))
    }
}
