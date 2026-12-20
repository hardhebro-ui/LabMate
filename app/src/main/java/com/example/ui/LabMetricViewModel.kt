package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LabPreferencesStore
import com.example.domain.AndroidMonotonicClock
import com.example.domain.MonotonicClock
import com.example.domain.PtInrCalculator
import com.example.domain.PtInputSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LabMetricViewModel(
    private val preferencesStore: LabPreferencesStore,
    private val clock: MonotonicClock = AndroidMonotonicClock(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(LabMetricUiState())
    val uiState: StateFlow<LabMetricUiState> = _uiState.asStateFlow()

    private var timerStartNanos: Long = 0L
    private var tickerJob: Job? = null
    private var isUiInForeground: Boolean = true

    init {
        viewModelScope.launch {
            val saved = preferencesStore.readInitial()
            val nowNanos = clock.elapsedRealtimeNanos()

            // Guard against device reboot resetting elapsedRealtimeNanos below stored anchor.
            val canResumeTimer = saved.timerIsRunning && nowNanos >= saved.timerStartNanos && saved.timerStartNanos > 0L

            val initialElapsedMillis: Long
            val initialStatus: StopwatchStatus
            if (canResumeTimer) {
                timerStartNanos = saved.timerStartNanos
                initialElapsedMillis = PtInrCalculator.elapsedMillisBetween(timerStartNanos, nowNanos)
                initialStatus = StopwatchStatus.RUNNING
            } else {
                timerStartNanos = 0L
                if (saved.timerIsRunning) {
                    preferencesStore.saveTimerReset(clearPatientPt = false)
                }
                initialElapsedMillis = saved.timerCapturedMillis.coerceAtLeast(0L)
                initialStatus = if (initialElapsedMillis > 0L) {
                    StopwatchStatus.CAPTURED
                } else {
                    StopwatchStatus.READY
                }
            }

            val eval = PtInrCalculator.evaluate(
                patientPtRaw = saved.patientPt,
                controlPtRaw = saved.controlPt,
                isiRaw = saved.isiValue,
            )

            _uiState.value = LabMetricUiState(
                isHydrated = true,
                stopwatchStatus = initialStatus,
                elapsedMillis = initialElapsedMillis,
                patientPtText = saved.patientPt,
                controlPtText = saved.controlPt,
                isiText = saved.isiValue,
                ptInputSource = saved.ptInputSource,
                patientPtError = eval.patientPtError,
                controlPtError = eval.controlPtError,
                isiError = eval.isiError,
                calculationOutcome = eval.outcome,
                isDefaultCalibration = PtInrCalculator.isDefaultCalibration(saved.controlPt, saved.isiValue),
                darkThemeOverride = saved.darkThemeOverride,
            )

            if (canResumeTimer && isUiInForeground) {
                startTicker()
            }
        }
    }

    fun onForegroundChanged(inForeground: Boolean) {
        isUiInForeground = inForeground
        if (inForeground && _uiState.value.isRunning) {
            refreshElapsedFromMonotonicClock()
            startTicker()
        } else if (!inForeground) {
            stopTicker()
        }
    }

    fun startStopwatch() {
        val nowNanos = clock.elapsedRealtimeNanos()
        timerStartNanos = nowNanos
        _uiState.update { current ->
            current.copy(
                stopwatchStatus = StopwatchStatus.RUNNING,
                elapsedMillis = 0L,
            )
        }
        viewModelScope.launch {
            preferencesStore.saveTimerRunning(startNanos = nowNanos)
        }
        if (isUiInForeground) {
            startTicker()
        }
    }

    fun stopStopwatch() {
        if (!_uiState.value.isRunning) return
        stopTicker()
        val nowNanos = clock.elapsedRealtimeNanos()
        val capturedMillis = PtInrCalculator.elapsedMillisBetween(timerStartNanos, nowNanos)
        val patientPtFormatted = PtInrCalculator.formatPtFromMillis(capturedMillis)
        timerStartNanos = 0L

        val current = _uiState.value
        val eval = PtInrCalculator.evaluate(
            patientPtRaw = patientPtFormatted,
            controlPtRaw = current.controlPtText,
            isiRaw = current.isiText,
        )

        _uiState.update {
            it.copy(
                stopwatchStatus = StopwatchStatus.CAPTURED,
                elapsedMillis = capturedMillis,
                patientPtText = patientPtFormatted,
                ptInputSource = PtInputSource.STOPWATCH,
                patientPtError = eval.patientPtError,
                controlPtError = eval.controlPtError,
                isiError = eval.isiError,
                calculationOutcome = eval.outcome,
            )
        }

        viewModelScope.launch {
            preferencesStore.saveTimerStopped(
                capturedMillis = capturedMillis,
                patientPtText = patientPtFormatted,
            )
        }
    }

    fun resetStopwatchOnly() {
        stopTicker()
        timerStartNanos = 0L
        _uiState.update {
            it.copy(
                stopwatchStatus = StopwatchStatus.READY,
                elapsedMillis = 0L,
            )
        }
        viewModelScope.launch {
            preferencesStore.saveTimerReset(clearPatientPt = false)
        }
    }

    /**
     * Resets the stopwatch and clears Patient PT + results while preserving Control PT and ISI.
     */
    fun resetTestPreservingCalibration() {
        stopTicker()
        timerStartNanos = 0L
        val current = _uiState.value
        val eval = PtInrCalculator.evaluate(
            patientPtRaw = "",
            controlPtRaw = current.controlPtText,
            isiRaw = current.isiText,
        )
        _uiState.update {
            it.copy(
                stopwatchStatus = StopwatchStatus.READY,
                elapsedMillis = 0L,
                patientPtText = "",
                ptInputSource = PtInputSource.NONE,
                patientPtError = eval.patientPtError,
                controlPtError = eval.controlPtError,
                isiError = eval.isiError,
                calculationOutcome = eval.outcome,
            )
        }
        viewModelScope.launch {
            preferencesStore.saveTimerReset(clearPatientPt = true)
        }
    }

    fun onPatientPtChanged(raw: String) {
        val sanitized = sanitizeDecimalInput(raw)
        val source = if (sanitized.isBlank()) PtInputSource.NONE else PtInputSource.MANUAL
        val current = _uiState.value
        val eval = PtInrCalculator.evaluate(
            patientPtRaw = sanitized,
            controlPtRaw = current.controlPtText,
            isiRaw = current.isiText,
        )
        _uiState.update {
            it.copy(
                patientPtText = sanitized,
                ptInputSource = source,
                patientPtError = eval.patientPtError,
                controlPtError = eval.controlPtError,
                isiError = eval.isiError,
                calculationOutcome = eval.outcome,
            )
        }
        viewModelScope.launch {
            preferencesStore.savePatientPt(sanitized, source)
        }
    }

    fun onControlPtChanged(raw: String) {
        val sanitized = sanitizeDecimalInput(raw)
        val current = _uiState.value
        val eval = PtInrCalculator.evaluate(
            patientPtRaw = current.patientPtText,
            controlPtRaw = sanitized,
            isiRaw = current.isiText,
        )
        _uiState.update {
            it.copy(
                controlPtText = sanitized,
                patientPtError = eval.patientPtError,
                controlPtError = eval.controlPtError,
                isiError = eval.isiError,
                calculationOutcome = eval.outcome,
                isDefaultCalibration = PtInrCalculator.isDefaultCalibration(sanitized, current.isiText),
            )
        }
        viewModelScope.launch {
            preferencesStore.saveControlPt(sanitized)
        }
    }

    fun onIsiChanged(raw: String) {
        val sanitized = sanitizeDecimalInput(raw)
        val current = _uiState.value
        val eval = PtInrCalculator.evaluate(
            patientPtRaw = current.patientPtText,
            controlPtRaw = current.controlPtText,
            isiRaw = sanitized,
        )
        _uiState.update {
            it.copy(
                isiText = sanitized,
                patientPtError = eval.patientPtError,
                controlPtError = eval.controlPtError,
                isiError = eval.isiError,
                calculationOutcome = eval.outcome,
                isDefaultCalibration = PtInrCalculator.isDefaultCalibration(current.controlPtText, sanitized),
            )
        }
        viewModelScope.launch {
            preferencesStore.saveIsiValue(sanitized)
        }
    }

    fun restoreDefaultCalibration() {
        val controlDefault = PtInrCalculator.DEFAULT_CONTROL_PT_TEXT
        val isiDefault = PtInrCalculator.DEFAULT_ISI_TEXT
        val eval = PtInrCalculator.evaluate(
            patientPtRaw = _uiState.value.patientPtText,
            controlPtRaw = controlDefault,
            isiRaw = isiDefault,
        )
        _uiState.update {
            it.copy(
                controlPtText = controlDefault,
                isiText = isiDefault,
                patientPtError = eval.patientPtError,
                controlPtError = eval.controlPtError,
                isiError = eval.isiError,
                calculationOutcome = eval.outcome,
                isDefaultCalibration = true,
            )
        }
        viewModelScope.launch {
            preferencesStore.restoreDefaultCalibration()
        }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        val next = !currentlyDark
        _uiState.update { it.copy(darkThemeOverride = next) }
        viewModelScope.launch {
            preferencesStore.saveDarkThemeOverride(next)
        }
    }

    fun setInfoSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showInfoSheet = visible) }
    }

    private fun refreshElapsedFromMonotonicClock() {
        if (!_uiState.value.isRunning || timerStartNanos <= 0L) return
        val elapsed = PtInrCalculator.elapsedMillisBetween(
            startNanos = timerStartNanos,
            currentNanos = clock.elapsedRealtimeNanos(),
        )
        _uiState.update { it.copy(elapsedMillis = elapsed) }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (isActive && _uiState.value.isRunning) {
                refreshElapsedFromMonotonicClock()
                delay(TICK_INTERVAL_MS)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    /**
     * Allows digits and at most one decimal separator (`.` or `,` normalized to `.`).
     */
    private fun sanitizeDecimalInput(raw: String): String {
        val builder = StringBuilder(raw.length)
        var seenDot = false
        for (ch in raw) {
            when {
                ch.isDigit() -> builder.append(ch)
                (ch == '.' || ch == ',') && !seenDot -> {
                    builder.append('.')
                    seenDot = true
                }
                ch == '-' && builder.isEmpty() -> {
                    // Allow leading minus so validation explicitly flags non-positive input.
                    builder.append(ch)
                }
            }
        }
        return builder.toString()
    }

    override fun onCleared() {
        stopTicker()
        super.onCleared()
    }

    companion object {
        private const val TICK_INTERVAL_MS = 16L

        fun factory(preferencesStore: LabPreferencesStore): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LabMetricViewModel(preferencesStore = preferencesStore) as T
                }
            }
    }
}
