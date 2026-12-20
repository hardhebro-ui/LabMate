package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.LabPreferencesRepository
import com.example.ui.LabMetricScreen
import com.example.ui.LabMetricViewModel
import com.example.ui.components.LabMateSplashScreen
import com.example.ui.theme.LabMetricTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val preferencesRepository = LabPreferencesRepository(applicationContext)

        setContent {
            val viewModel: LabMetricViewModel = viewModel(
                factory = LabMetricViewModel.factory(preferencesRepository)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = uiState.darkThemeOverride ?: systemDark
            var showSplash by rememberSaveable { mutableStateOf(true) }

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
                        )
                    }
                }
            }
        }
    }
}
