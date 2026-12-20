package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.FieldValidationError
import com.example.domain.PtInputSource
import com.example.ui.theme.LocalLabColors
import com.example.ui.theme.MonoInputStyle

@Composable
fun ParametersCard(
    patientPtText: String,
    controlPtText: String,
    isiText: String,
    ptInputSource: PtInputSource,
    patientPtError: FieldValidationError?,
    controlPtError: FieldValidationError?,
    isiError: FieldValidationError?,
    isDefaultCalibration: Boolean,
    canClearTest: Boolean,
    onPatientPtChange: (String) -> Unit,
    onControlPtChange: (String) -> Unit,
    onIsiChange: (String) -> Unit,
    onRestoreDefaults: () -> Unit,
    onNewTestClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val labColors = LocalLabColors.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        shadowElevation = 1.dp,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, labColors.cardBorder),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.parameters_section_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Live input source badge
                if (ptInputSource != PtInputSource.NONE) {
                    val isFromTimer = ptInputSource == PtInputSource.STOPWATCH
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isFromTimer) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (isFromTimer) Icons.Rounded.Timer else Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = if (isFromTimer) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = if (isFromTimer) {
                                    stringResource(R.string.source_stopwatch)
                                } else {
                                    stringResource(R.string.source_manual)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isFromTimer) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Patient PT field (full width, prominent)
            OutlinedTextField(
                value = patientPtText,
                onValueChange = onPatientPtChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("patient_pt_input"),
                label = {
                    Text(
                        text = stringResource(R.string.label_patient_pt),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                placeholder = { Text(stringResource(R.string.hint_patient_pt)) },
                singleLine = true,
                textStyle = MonoInputStyle,
                isError = patientPtError != null,
                supportingText = patientPtError?.let { error ->
                    { Text(text = validationErrorMessage(error)) }
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (patientPtText.isNotEmpty()) {
                            IconButton(
                                onClick = { onPatientPtChange("") },
                                modifier = Modifier.testTag("clear_patient_pt_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Backspace,
                                    contentDescription = stringResource(R.string.clear_patient_pt_cd),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.unit_sec),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 14.dp),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Control PT & ISI Value side by side (stack gracefully on very narrow widths)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackVertically = maxWidth < 300.dp
                if (stackVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ControlPtField(
                            value = controlPtText,
                            error = controlPtError,
                            onValueChange = onControlPtChange,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        IsiField(
                            value = isiText,
                            error = isiError,
                            onValueChange = onIsiChange,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        ControlPtField(
                            value = controlPtText,
                            error = controlPtError,
                            onValueChange = onControlPtChange,
                            modifier = Modifier.weight(1f),
                        )
                        IsiField(
                            value = isiText,
                            error = isiError,
                            onValueChange = onIsiChange,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Calibration Defaults status & restore button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isDefaultCalibration) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = labColors.timerActive,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.btn_defaults_active) + " (14 s / 1.1)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    TextButton(
                        onClick = onRestoreDefaults,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("restore_defaults_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.btn_restore_defaults),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Primary Clear / New Test action (preserves Control PT & ISI)
            FilledTonalButton(
                onClick = onNewTestClear,
                enabled = canClearTest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("new_test_clear_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ClearAll,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.btn_new_test),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ControlPtField(
    value: String,
    error: FieldValidationError?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.testTag("control_pt_input"),
        label = {
            Text(
                text = stringResource(R.string.label_control_pt),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        placeholder = { Text(stringResource(R.string.hint_control_pt)) },
        singleLine = true,
        textStyle = MonoInputStyle,
        isError = error != null,
        supportingText = error?.let { { Text(text = validationErrorMessage(it)) } },
        suffix = {
            Text(
                text = stringResource(R.string.unit_sec),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next,
        ),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}

@Composable
private fun IsiField(
    value: String,
    error: FieldValidationError?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.testTag("isi_value_input"),
        label = {
            Text(
                text = stringResource(R.string.label_isi_value),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        placeholder = { Text(stringResource(R.string.hint_isi_value)) },
        singleLine = true,
        textStyle = MonoInputStyle,
        isError = error != null,
        supportingText = error?.let { { Text(text = validationErrorMessage(it)) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Done,
        ),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.secondary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}

@Composable
private fun validationErrorMessage(error: FieldValidationError): String = when (error) {
    FieldValidationError.INVALID_NUMBER -> stringResource(R.string.error_invalid_number)
    FieldValidationError.MUST_BE_POSITIVE -> stringResource(R.string.error_positive_required)
    FieldValidationError.DIVISION_BY_ZERO -> stringResource(R.string.error_division_by_zero)
}
