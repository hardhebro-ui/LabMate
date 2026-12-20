package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.domain.PtInrCalculator
import com.example.ui.LabMetricScreen
import com.example.ui.LabMetricUiState
import com.example.ui.StopwatchStatus
import com.example.ui.theme.LabMetricTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LabMetricScreenRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `renders compact phone layout with results and stopwatch without crashes`() {
        val eval = PtInrCalculator.evaluate("14.327", "14", "1.1")
        var startClicked = false
        val state = LabMetricUiState(
            isHydrated = true,
            stopwatchStatus = StopwatchStatus.CAPTURED,
            elapsedMillis = 14_327L,
            patientPtText = "14.327",
            controlPtText = "14",
            isiText = "1.1",
            calculationOutcome = eval.outcome,
        )

        composeRule.setContent {
            LabMetricTheme(darkTheme = false) {
                LabMetricScreen(
                    state = state,
                    isDarkTheme = false,
                    onForegroundChanged = {},
                    onStartStopwatch = { startClicked = true },
                    onStopStopwatch = {},
                    onResetStopwatchOnly = {},
                    onResetTestPreservingCalibration = {},
                    onPatientPtChanged = {},
                    onControlPtChanged = {},
                    onIsiChanged = {},
                    onRestoreDefaults = {},
                    onToggleTheme = {},
                    onShowInfoSheet = {},
                )
            }
        }

        composeRule.onNodeWithTag("stopwatch_display").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("stopwatch_start_button").performScrollTo().performClick()
        assertTrue(startClicked)
        composeRule.onNodeWithTag("prothrombin_ratio_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("inr_result_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("patient_pt_input").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h600dp")
    fun `renders wide tablet dual-pane layout without crashes`() {
        val eval = PtInrCalculator.evaluate("28", "14", "1.1")
        val state = LabMetricUiState(
            isHydrated = true,
            stopwatchStatus = StopwatchStatus.CAPTURED,
            elapsedMillis = 28_000L,
            patientPtText = "28.000",
            controlPtText = "14",
            isiText = "1.1",
            calculationOutcome = eval.outcome,
        )

        composeRule.setContent {
            LabMetricTheme(darkTheme = true) {
                LabMetricScreen(
                    state = state,
                    isDarkTheme = true,
                    onForegroundChanged = {},
                    onStartStopwatch = {},
                    onStopStopwatch = {},
                    onResetStopwatchOnly = {},
                    onResetTestPreservingCalibration = {},
                    onPatientPtChanged = {},
                    onControlPtChanged = {},
                    onIsiChanged = {},
                    onRestoreDefaults = {},
                    onToggleTheme = {},
                    onShowInfoSheet = {},
                )
            }
        }

        composeRule.onNodeWithTag("stopwatch_display").assertIsDisplayed()
        composeRule.onNodeWithTag("prothrombin_ratio_card").assertIsDisplayed()
        composeRule.onNodeWithTag("inr_result_card").assertIsDisplayed()
    }

    @Test
    fun `renders LabMate splash screen without crashes`() {
        composeRule.mainClock.autoAdvance = false
        var finished = false
        composeRule.setContent {
            LabMetricTheme(darkTheme = false) {
                com.example.ui.components.LabMateSplashScreen(
                    onFinished = { finished = true },
                )
            }
        }
        composeRule.onNodeWithTag("labmate_splash_screen").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(2000L)
        composeRule.waitForIdle()
        assertTrue(finished)
    }
}
