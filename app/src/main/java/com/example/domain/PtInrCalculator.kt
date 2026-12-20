package com.example.domain

import java.util.Locale
import kotlin.math.pow

enum class FieldValidationError {
    INVALID_NUMBER,
    MUST_BE_POSITIVE,
    DIVISION_BY_ZERO,
}

enum class PtInputSource {
    NONE,
    STOPWATCH,
    MANUAL,
}

sealed interface CalculationOutcome {
    data object AwaitingInput : CalculationOutcome

    data class Invalid(val isOverflow: Boolean = false) : CalculationOutcome

    data class Success(
        val patientPt: Double,
        val controlPt: Double,
        val isi: Double,
        val ratio: Double,
        val inr: Double,
        val formattedPatientPt: String,
        val formattedControlPt: String,
        val formattedIsi: String,
        val formattedRatio: String,
        val formattedInr: String,
    ) : CalculationOutcome
}

data class ValidationAndResult(
    val patientPtError: FieldValidationError?,
    val controlPtError: FieldValidationError?,
    val isiError: FieldValidationError?,
    val outcome: CalculationOutcome,
)

object PtInrCalculator {
    const val DEFAULT_CONTROL_PT_TEXT = "14"
    const val DEFAULT_ISI_TEXT = "1.1"
    const val RESULT_DECIMAL_PLACES = 9
    private const val NANOS_PER_MILLI = 1_000_000L

    /**
     * Parses a decimal string cleanly using Locale-independent dot separator.
     * Accepts commas as decimal separator so European/regional keyboards work seamlessly.
     */
    fun parseNumber(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val value = normalized.toDoubleOrNull() ?: return null
        return if (value.isFinite()) value else null
    }

    /**
     * Formats a floating-point value to exactly 9 decimal places (matches Blogger JS logic).
     */
    fun formatNineDecimals(value: Double): String =
        String.format(Locale.US, "%.${RESULT_DECIMAL_PLACES}f", value)

    /**
     * Formats elapsed milliseconds into a clean stopwatch readout with leading zero under 10s,
     * e.g. "00.000", "08.452", "14.327", "125.004".
     */
    fun formatStopwatchSeconds(elapsedMillis: Long): String {
        val safeMillis = elapsedMillis.coerceAtLeast(0L)
        val totalSeconds = safeMillis / 1000L
        val millisPart = safeMillis % 1000L
        return String.format(Locale.US, "%02d.%03d", totalSeconds, millisPart)
    }

    /**
     * Formats elapsed milliseconds as a secondary mm:ss.mmm string when >= 60 seconds.
     */
    fun formatMinutesSeconds(elapsedMillis: Long): String {
        val safeMillis = elapsedMillis.coerceAtLeast(0L)
        val totalSeconds = safeMillis / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val millisPart = safeMillis % 1000L
        return String.format(Locale.US, "%02d:%02d.%03d", minutes, seconds, millisPart)
    }

    /**
     * Formats elapsed milliseconds as a clean numeric string for populating the Patient PT field.
     */
    fun formatPtFromMillis(elapsedMillis: Long): String {
        val safeMillis = elapsedMillis.coerceAtLeast(0L)
        return String.format(Locale.US, "%.3f", safeMillis / 1000.0)
    }

    /**
     * Computes elapsed milliseconds from monotonic nanosecond timestamps.
     */
    fun elapsedMillisBetween(startNanos: Long, currentNanos: Long): Long {
        if (currentNanos < startNanos) return 0L
        return (currentNanos - startNanos) / NANOS_PER_MILLI
    }

    /**
     * Trims unnecessary trailing noise for trace display while keeping user input faithful.
     */
    private fun formatTraceValue(raw: String, fallback: Double): String {
        val trimmed = raw.trim().replace(',', '.')
        return if (trimmed.isNotEmpty() && trimmed.toDoubleOrNull() != null) {
            trimmed
        } else {
            fallback.toString()
        }
    }

    /**
     * Evaluates validation errors and computes Prothrombin Ratio & INR using the exact formula:
     *   Prothrombin Ratio = Patient PT / Control PT
     *   INR = (Prothrombin Ratio) ^ ISI
     */
    fun evaluate(
        patientPtRaw: String,
        controlPtRaw: String,
        isiRaw: String,
    ): ValidationAndResult {
        val patientTrimmed = patientPtRaw.trim()
        val controlTrimmed = controlPtRaw.trim()
        val isiTrimmed = isiRaw.trim()

        val patientParsed = parseNumber(patientTrimmed)
        val controlParsed = parseNumber(controlTrimmed)
        val isiParsed = parseNumber(isiTrimmed)

        val patientError = when {
            patientTrimmed.isEmpty() -> null
            patientParsed == null -> FieldValidationError.INVALID_NUMBER
            patientParsed <= 0.0 -> FieldValidationError.MUST_BE_POSITIVE
            else -> null
        }

        val controlError = when {
            controlTrimmed.isEmpty() -> null
            controlParsed == null -> FieldValidationError.INVALID_NUMBER
            controlParsed == 0.0 -> FieldValidationError.DIVISION_BY_ZERO
            controlParsed < 0.0 -> FieldValidationError.MUST_BE_POSITIVE
            else -> null
        }

        val isiError = when {
            isiTrimmed.isEmpty() -> null
            isiParsed == null -> FieldValidationError.INVALID_NUMBER
            isiParsed <= 0.0 -> FieldValidationError.MUST_BE_POSITIVE
            else -> null
        }

        if (patientError != null || controlError != null || isiError != null) {
            return ValidationAndResult(
                patientPtError = patientError,
                controlPtError = controlError,
                isiError = isiError,
                outcome = CalculationOutcome.Invalid(isOverflow = false),
            )
        }

        if (patientParsed == null || controlParsed == null || isiParsed == null) {
            return ValidationAndResult(
                patientPtError = null,
                controlPtError = null,
                isiError = null,
                outcome = CalculationOutcome.AwaitingInput,
            )
        }

        // Exact mathematical formula matching the Blogger application (IEEE-754 Double)
        val ratio = patientParsed / controlParsed
        val inr = ratio.pow(isiParsed)

        if (!ratio.isFinite() || !inr.isFinite()) {
            return ValidationAndResult(
                patientPtError = null,
                controlPtError = null,
                isiError = null,
                outcome = CalculationOutcome.Invalid(isOverflow = true),
            )
        }

        return ValidationAndResult(
            patientPtError = null,
            controlPtError = null,
            isiError = null,
            outcome = CalculationOutcome.Success(
                patientPt = patientParsed,
                controlPt = controlParsed,
                isi = isiParsed,
                ratio = ratio,
                inr = inr,
                formattedPatientPt = formatTraceValue(patientTrimmed, patientParsed),
                formattedControlPt = formatTraceValue(controlTrimmed, controlParsed),
                formattedIsi = formatTraceValue(isiTrimmed, isiParsed),
                formattedRatio = formatNineDecimals(ratio),
                formattedInr = formatNineDecimals(inr),
            ),
        )
    }

    /**
     * Checks whether the current Control PT and ISI inputs match the factory defaults (14 and 1.1).
     */
    fun isDefaultCalibration(controlPtRaw: String, isiRaw: String): Boolean {
        val control = parseNumber(controlPtRaw) ?: return false
        val isi = parseNumber(isiRaw) ?: return false
        return control == 14.0 && isi == 1.1
    }
}
