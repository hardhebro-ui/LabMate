package com.example.ui

import android.content.ClipData
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.CalculationOutcome
import com.example.ui.components.FormulaTraceCard
import com.example.ui.components.InfoBottomSheet
import com.example.ui.components.ParametersCard
import com.example.ui.components.ResultsSection
import com.example.ui.components.StopwatchCard
import com.example.ui.theme.LocalLabColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabMetricScreen(
    state: LabMetricUiState,
    isDarkTheme: Boolean,
    onForegroundChanged: (Boolean) -> Unit,
    onStartStopwatch: () -> Unit,
    onStopStopwatch: () -> Unit,
    onResetStopwatchOnly: () -> Unit,
    onResetTestPreservingCalibration: () -> Unit,
    onPatientPtChanged: (String) -> Unit,
    onControlPtChanged: (String) -> Unit,
    onIsiChanged: (String) -> Unit,
    onRestoreDefaults: () -> Unit,
    onToggleTheme: () -> Unit,
    onShowInfoSheet: (Boolean) -> Unit,
    hasUpdateAvailable: Boolean = false,
    onOpenSettings: () -> Unit = {},
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> onForegroundChanged(true)
                Lifecycle.Event.ON_STOP -> onForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val clipboard = LocalClipboard.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val labColors = LocalLabColors.current

    val copiedRatioMsg = stringResource(R.string.copied_ratio_msg)
    val copiedInrMsg = stringResource(R.string.copied_inr_msg)
    val copiedBothMsg = stringResource(R.string.copied_both_msg)

    fun copyText(label: String, text: String, snackMessage: String) {
        scope.launch {
            val clipData = ClipData.newPlainText(label, text)
            clipboard.setClipEntry(ClipEntry(clipData))
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(snackMessage)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_labmate_art_1797739453289),
                            contentDescription = stringResource(R.string.brand_icon_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp)),
                        )
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.2).sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.app_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = labColors.successBadgeBg,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            tint = labColors.successBadgeFg,
                                            modifier = Modifier.size(10.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.offline_badge),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                letterSpacing = 0.2.sp,
                                            ),
                                            color = labColors.successBadgeFg,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = if (isDarkTheme) {
                                stringResource(R.string.theme_toggle_light)
                            } else {
                                stringResource(R.string.theme_toggle_dark)
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { onShowInfoSheet(true) },
                        modifier = Modifier.testTag("info_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.info_content_description),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_button"),
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.settings_content_description),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hasUpdateAvailable) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(labColors.timerActive),
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val isWideLayout = maxWidth >= 760.dp
            val scrollState = rememberScrollState()
            val canResetTimer = state.isRunning || state.elapsedMillis > 0L
            val canClearTest = state.isRunning || state.elapsedMillis > 0L || state.patientPtText.isNotEmpty()

            if (isWideLayout) {
                // Canonical dual-pane laboratory console layout for tablets / foldables / landscape
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1120.dp)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        StopwatchCard(
                            status = state.stopwatchStatus,
                            elapsedFormatted = state.formattedStopwatchSeconds,
                            minutesSubcaption = state.formattedMinutesSubcaption,
                            dialProgress = state.dialProgressFraction,
                            canReset = canResetTimer,
                            onStart = onStartStopwatch,
                            onStop = onStopStopwatch,
                            onReset = onResetStopwatchOnly,
                        )
                        FormulaTraceCard(
                            outcome = state.calculationOutcome,
                            onCopyBoth = { success ->
                                val summary = buildBothSummary(success)
                                copyText("PT/INR Results", summary, copiedBothMsg)
                            },
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1.08f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ResultsSection(
                            outcome = state.calculationOutcome,
                            onCopyRatio = { value ->
                                copyText("Prothrombin Ratio", value, copiedRatioMsg)
                            },
                            onCopyInr = { value ->
                                copyText("INR", value, copiedInrMsg)
                            },
                        )
                        ParametersCard(
                            patientPtText = state.patientPtText,
                            controlPtText = state.controlPtText,
                            isiText = state.isiText,
                            ptInputSource = state.ptInputSource,
                            patientPtError = state.patientPtError,
                            controlPtError = state.controlPtError,
                            isiError = state.isiError,
                            isDefaultCalibration = state.isDefaultCalibration,
                            canClearTest = canClearTest,
                            onPatientPtChange = onPatientPtChanged,
                            onControlPtChange = onControlPtChanged,
                            onIsiChange = onIsiChanged,
                            onRestoreDefaults = onRestoreDefaults,
                            onNewTestClear = onResetTestPreservingCalibration,
                        )
                    }
                }
            } else {
                // Single-column handheld layout with prominent stopwatch on top
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    StopwatchCard(
                        status = state.stopwatchStatus,
                        elapsedFormatted = state.formattedStopwatchSeconds,
                        minutesSubcaption = state.formattedMinutesSubcaption,
                        dialProgress = state.dialProgressFraction,
                        canReset = canResetTimer,
                        onStart = onStartStopwatch,
                        onStop = onStopStopwatch,
                        onReset = onResetStopwatchOnly,
                    )

                    ResultsSection(
                        outcome = state.calculationOutcome,
                        onCopyRatio = { value ->
                            copyText("Prothrombin Ratio", value, copiedRatioMsg)
                        },
                        onCopyInr = { value ->
                            copyText("INR", value, copiedInrMsg)
                        },
                    )

                    ParametersCard(
                        patientPtText = state.patientPtText,
                        controlPtText = state.controlPtText,
                        isiText = state.isiText,
                        ptInputSource = state.ptInputSource,
                        patientPtError = state.patientPtError,
                        controlPtError = state.controlPtError,
                        isiError = state.isiError,
                        isDefaultCalibration = state.isDefaultCalibration,
                        canClearTest = canClearTest,
                        onPatientPtChange = onPatientPtChanged,
                        onControlPtChange = onControlPtChanged,
                        onIsiChange = onIsiChanged,
                        onRestoreDefaults = onRestoreDefaults,
                        onNewTestClear = onResetTestPreservingCalibration,
                    )

                    FormulaTraceCard(
                        outcome = state.calculationOutcome,
                        onCopyBoth = { success ->
                            val summary = buildBothSummary(success)
                            copyText("PT/INR Results", summary, copiedBothMsg)
                        },
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (state.showInfoSheet) {
        InfoBottomSheet(onDismiss = { onShowInfoSheet(false) })
    }
}

private fun buildBothSummary(success: CalculationOutcome.Success): String =
    "Patient PT: ${success.formattedPatientPt} s\n" +
        "Control PT: ${success.formattedControlPt} s\n" +
        "ISI: ${success.formattedIsi}\n" +
        "Prothrombin Ratio: ${success.formattedRatio}\n" +
        "INR: ${success.formattedInr}"
