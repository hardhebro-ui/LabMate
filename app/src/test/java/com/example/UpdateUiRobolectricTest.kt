package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.components.UpdateDialog
import com.example.ui.theme.LabMetricTheme
import com.example.update.ReleaseInfo
import com.example.update.UpdateDialogPhase
import com.example.update.UpdateUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdateUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleRelease = ReleaseInfo(
        tagName = "v1.1",
        versionName = "1.1",
        versionCode = 2L,
        releaseNotes = "Improved coagulation timer contrast and update checker.",
        apkFileName = "LabMate-v1.1.apk",
        apkDownloadUrl = "https://github.com/hardhebro-ui/LabMate/releases/download/v1.1/LabMate-v1.1.apk",
        apkSizeBytes = 12_000_000L,
        sha256Checksum = "a".repeat(64),
        publishedAt = "2026-12-20T00:00:00Z",
        htmlUrl = "https://github.com/hardhebro-ui/LabMate/releases/tag/v1.1",
    )

    @Test
    fun `update dialog displays version comparison and triggers Update Now`() {
        var updateClicked = false
        composeRule.setContent {
            LabMetricTheme(darkTheme = false) {
                UpdateDialog(
                    phase = UpdateDialogPhase.Available(sampleRelease),
                    installedVersionName = "1.0",
                    installedVersionCode = 1L,
                    onUpdateNow = { updateClicked = true },
                    onLater = {},
                    onCancelDownload = {},
                    onInstallClick = {},
                    onRetry = {},
                )
            }
        }

        composeRule.onNodeWithTag("update_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("update_later_button").assertIsDisplayed()
        composeRule.onNodeWithTag("update_now_button").performClick()
        assertTrue(updateClicked)
    }

    @Test
    fun `settings sheet renders app updates controls and check button`() {
        var checkClicked = false
        composeRule.setContent {
            LabMetricTheme(darkTheme = true) {
                SettingsBottomSheet(
                    updateState = UpdateUiState(
                        installedVersionName = "1.0",
                        installedVersionCode = 1L,
                        autoUpdateEnabled = true,
                        latestRelease = sampleRelease,
                    ),
                    onToggleAutoUpdate = {},
                    onCheckNow = { checkClicked = true },
                    onViewUpdate = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_update_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_view_update_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("check_updates_button").performScrollTo().performClick()
        assertTrue(checkClicked)
    }
}
