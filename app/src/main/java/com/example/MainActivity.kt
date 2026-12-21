package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.LabPreferencesRepository
import com.example.ui.LabMetricScreen
import com.example.ui.LabMetricViewModel
import com.example.ui.StopwatchStatus
import com.example.ui.components.LabMateSplashScreen
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.components.UpdateDialog
import com.example.ui.theme.LabMetricTheme
import com.example.update.UpdateConstants
import com.example.update.UpdatePreferencesRepository
import com.example.update.UpdateViewModel

class MainActivity : ComponentActivity() {

    private var openUpdateFromNotification by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openUpdateFromNotification = intent?.getBooleanExtra(UpdateConstants.EXTRA_OPEN_UPDATE_DIALOG, false) == true

        val preferencesRepository = LabPreferencesRepository(applicationContext)
        val updatePreferencesRepository = UpdatePreferencesRepository(applicationContext)

        setContent {
            val viewModel: LabMetricViewModel = viewModel(
                factory = LabMetricViewModel.factory(preferencesRepository)
            )
            val updateViewModel: UpdateViewModel = viewModel(
                factory = UpdateViewModel.factory(application, updatePreferencesRepository)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = uiState.darkThemeOverride ?: systemDark
            var showSplash by rememberSaveable { mutableStateOf(true) }

            val isTestIdle = !showSplash && uiState.stopwatchStatus == StopwatchStatus.READY

            // Queue/surface background-discovered updates only when stopwatch is idle
            LaunchedEffect(isTestIdle, updateState.pendingAutoPromptRelease, updateState.showSettingsSheet) {
                updateViewModel.onStopwatchIdleChanged(isTestIdle)
            }

            // Handle taps from update notification without interrupting an active test
            LaunchedEffect(openUpdateFromNotification, showSplash) {
                if (openUpdateFromNotification && !showSplash) {
                    openUpdateFromNotification = false
                    updateViewModel.handleNotificationOpenRequest(
                        isTestIdle = uiState.stopwatchStatus == StopwatchStatus.READY
                    )
                }
            }

            // Refresh "Install unknown apps" state when returning from Android Settings
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        updateViewModel.refreshInstallPermissionState()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LabMetricTheme(darkTheme = darkTheme) {
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 360),
                    label = "splash_transition",
                ) { displayingSplash ->
                    if (displayingSplash) {
                        LabMateSplashScreen(
                            onFinished = { showSplash = false },
                        )
                    } else {
                        LabMetricScreen(
                            state = uiState,
                            isDarkTheme = darkTheme,
                            onForegroundChanged = viewModel::onForegroundChanged,
                            onStartStopwatch = viewModel::startStopwatch,
                            onStopStopwatch = viewModel::stopStopwatch,
                            onResetStopwatchOnly = viewModel::resetStopwatchOnly,
                            onResetTestPreservingCalibration = viewModel::resetTestPreservingCalibration,
                            onPatientPtChanged = viewModel::onPatientPtChanged,
                            onControlPtChanged = viewModel::onControlPtChanged,
                            onIsiChanged = viewModel::onIsiChanged,
                            onRestoreDefaults = viewModel::restoreDefaultCalibration,
                            onToggleTheme = { viewModel.toggleTheme(darkTheme) },
                            onShowInfoSheet = viewModel::setInfoSheetVisible,
                            hasUpdateAvailable = updateState.isUpdateAvailable,
                            onOpenSettings = { updateViewModel.setSettingsSheetVisible(true) },
                        )
                    }
                }

                if (updateState.showSettingsSheet && !showSplash) {
                    SettingsBottomSheet(
                        updateState = updateState,
                        onToggleAutoUpdate = updateViewModel::setAutoUpdateEnabled,
                        onCheckNow = updateViewModel::checkForUpdatesManually,
                        onViewUpdate = updateViewModel::openUpdateDialogForLatest,
                        onDismiss = { updateViewModel.setSettingsSheetVisible(false) },
                    )
                }

                if (!showSplash) {
                    UpdateDialog(
                        phase = updateState.dialogPhase,
                        installedVersionName = updateState.installedVersionName,
                        installedVersionCode = updateState.installedVersionCode,
                        onUpdateNow = {
                            val current = updateState.dialogPhase
                            if (current is com.example.update.UpdateDialogPhase.Available) {
                                updateViewModel.startDownloadAndVerify(current.release)
                            }
                        },
                        onLater = updateViewModel::dismissUpdateDialogLater,
                        onCancelDownload = updateViewModel::cancelActiveDownload,
                        onInstallClick = { updateViewModel.proceedToInstall() },
                        onRetry = {
                            val current = updateState.dialogPhase
                            if (current is com.example.update.UpdateDialogPhase.Failed) {
                                updateViewModel.startDownloadAndVerify(current.release)
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(UpdateConstants.EXTRA_OPEN_UPDATE_DIALOG, false)) {
            openUpdateFromNotification = true
        }
    }
}
