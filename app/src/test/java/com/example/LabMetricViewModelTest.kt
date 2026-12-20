package com.example

import com.example.data.LabPreferencesStore
import com.example.data.PersistedLabState
import com.example.domain.CalculationOutcome
import com.example.domain.MonotonicClock
import com.example.domain.PtInputSource
import com.example.ui.LabMetricViewModel
import com.example.ui.StopwatchStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LabMetricViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `stopwatch stop transfers elapsed PT accurately even after backgrounding`() = runTest {
        var fakeNowNanos = 10_000_000_000L
        val fakeClock = MonotonicClock { fakeNowNanos }
        val fakeStore = InMemoryLabPreferencesStore()
        val viewModel = LabMetricViewModel(fakeStore, fakeClock)
        advanceUntilIdle()

        // Defaults loaded
        assertEquals("14", viewModel.uiState.value.controlPtText)
        assertEquals("1.1", viewModel.uiState.value.isiText)

        // Start stopwatch
        viewModel.startStopwatch()
        assertEquals(StopwatchStatus.RUNNING, viewModel.uiState.value.stopwatchStatus)

        // App goes to background / screen turns off while 14.327s elapses on monotonic clock
        viewModel.onForegroundChanged(false)
        fakeNowNanos += 14_327_000_000L

        // App returns to foreground
        viewModel.onForegroundChanged(true)
        assertEquals(14_327L, viewModel.uiState.value.elapsedMillis)

        // Stop & auto-calculate
        viewModel.stopStopwatch()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(StopwatchStatus.CAPTURED, state.stopwatchStatus)
        assertEquals("14.327", state.patientPtText)
        assertEquals(PtInputSource.STOPWATCH, state.ptInputSource)
        assertTrue(state.calculationOutcome is CalculationOutcome.Success)
        val success = state.calculationOutcome as CalculationOutcome.Success
        assertEquals(9, success.formattedRatio.substringAfter('.').length)
        assertEquals(9, success.formattedInr.substringAfter('.').length)
    }

    @Test
    fun `clear test resets stopwatch and Patient PT while preserving Control PT and ISI`() = runTest {
        var fakeNowNanos = 5_000_000_000L
        val fakeStore = InMemoryLabPreferencesStore()
        val viewModel = LabMetricViewModel(fakeStore) { fakeNowNanos }
        advanceUntilIdle()

        viewModel.onControlPtChanged("13.5")
        viewModel.onIsiChanged("1.2")
        viewModel.startStopwatch()
        fakeNowNanos += 27_000_000_000L
        viewModel.stopStopwatch()
        advanceUntilIdle()

        assertEquals("27.000", viewModel.uiState.value.patientPtText)
        val success = viewModel.uiState.value.calculationOutcome as CalculationOutcome.Success
        assertEquals("2.000000000", success.formattedRatio)

        // New test / Clear should preserve edited Control PT and ISI
        viewModel.resetTestPreservingCalibration()
        advanceUntilIdle()

        val afterClear = viewModel.uiState.value
        assertEquals(StopwatchStatus.READY, afterClear.stopwatchStatus)
        assertEquals(0L, afterClear.elapsedMillis)
        assertEquals("", afterClear.patientPtText)
        assertEquals("13.5", afterClear.controlPtText)
        assertEquals("1.2", afterClear.isiText)
        assertTrue(afterClear.calculationOutcome is CalculationOutcome.AwaitingInput)

        // Restore defaults returns 14 and 1.1
        viewModel.restoreDefaultCalibration()
        advanceUntilIdle()
        assertEquals("14", viewModel.uiState.value.controlPtText)
        assertEquals("1.1", viewModel.uiState.value.isiText)
        assertTrue(viewModel.uiState.value.isDefaultCalibration)
    }

    @Test
    fun `resumes running stopwatch when restored from persisted monotonic anchor`() = runTest {
        val startNanos = 20_000_000_000L
        val nowNanos = 39_500_000_000L
        val fakeStore = InMemoryLabPreferencesStore(
            PersistedLabState(
                controlPt = "14",
                isiValue = "1.1",
                timerIsRunning = true,
                timerStartNanos = startNanos,
            )
        )
        val viewModel = LabMetricViewModel(fakeStore) { nowNanos }
        viewModel.onForegroundChanged(false) // prevent infinite ticker in runTest
        advanceUntilIdle()

        assertEquals(StopwatchStatus.RUNNING, viewModel.uiState.value.stopwatchStatus)
        assertEquals(19_500L, viewModel.uiState.value.elapsedMillis)
    }

    private class InMemoryLabPreferencesStore(
        initial: PersistedLabState = PersistedLabState()
    ) : LabPreferencesStore {
        private val flow = MutableStateFlow(initial)
        override val stateFlow: Flow<PersistedLabState> = flow
        override suspend fun readInitial(): PersistedLabState = flow.value

        override suspend fun saveControlPt(value: String) {
            flow.value = flow.value.copy(controlPt = value)
        }

        override suspend fun saveIsiValue(value: String) {
            flow.value = flow.value.copy(isiValue = value)
        }

        override suspend fun savePatientPt(value: String, source: PtInputSource) {
            flow.value = flow.value.copy(patientPt = value, ptInputSource = source)
        }

        override suspend fun saveTimerRunning(startNanos: Long) {
            flow.value = flow.value.copy(
                timerIsRunning = true,
                timerStartNanos = startNanos,
                timerCapturedMillis = 0L,
            )
        }

        override suspend fun saveTimerStopped(capturedMillis: Long, patientPtText: String) {
            flow.value = flow.value.copy(
                timerIsRunning = false,
                timerStartNanos = 0L,
                timerCapturedMillis = capturedMillis,
                patientPt = patientPtText,
                ptInputSource = PtInputSource.STOPWATCH,
            )
        }

        override suspend fun saveTimerReset(clearPatientPt: Boolean) {
            flow.value = flow.value.copy(
                timerIsRunning = false,
                timerStartNanos = 0L,
                timerCapturedMillis = 0L,
                patientPt = if (clearPatientPt) "" else flow.value.patientPt,
                ptInputSource = if (clearPatientPt) PtInputSource.NONE else flow.value.ptInputSource,
            )
        }

        override suspend fun saveDarkThemeOverride(darkTheme: Boolean?) {
            flow.value = flow.value.copy(darkThemeOverride = darkTheme)
        }

        override suspend fun restoreDefaultCalibration() {
            flow.value = flow.value.copy(controlPt = "14", isiValue = "1.1")
        }
    }
}
