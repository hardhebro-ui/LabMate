package com.example.ui

import com.example.domain.CalculationOutcome
import com.example.domain.FieldValidationError
import com.example.domain.PtInrCalculator
import com.example.domain.PtInputSource

enum class StopwatchStatus {
    READY,
    RUNNING,
    CAPTURED,
}

data class LabMetricUiState(
    val isHydrated: Boolean = false,
    val stopwatchStatus: StopwatchStatus = StopwatchStatus.READY,
    val elapsedMillis: Long = 0L,
    val patientPtText: String = "",
    val controlPtText: String = PtInrCalculator.DEFAULT_CONTROL_PT_TEXT,
    val isiText: String = PtInrCalculator.DEFAULT_ISI_TEXT,
    val ptInputSource: PtInputSource = PtInputSource.NONE,
    val patientPtError: FieldValidationError? = null,
    val controlPtError: FieldValidationError? = null,
    val isiError: FieldValidationError? = null,
    val calculationOutcome: CalculationOutcome = CalculationOutcome.AwaitingInput,
    val isDefaultCalibration: Boolean = true,
    val darkThemeOverride: Boolean? = null,
    val showInfoSheet: Boolean = false,
) {
    val isRunning: Boolean
        get() = stopwatchStatus == StopwatchStatus.RUNNING

    val formattedStopwatchSeconds: String
        get() = PtInrCalculator.formatStopwatchSeconds(elapsedMillis)

    val formattedMinutesSubcaption: String?
        get() = if (elapsedMillis >= 60_000L) {
            PtInrCalculator.formatMinutesSeconds(elapsedMillis)
        } else {
            null
        }

    val dialProgressFraction: Float
        get() = ((elapsedMillis % 60_000L).toFloat() / 60_000f).coerceIn(0f, 1f)
}
