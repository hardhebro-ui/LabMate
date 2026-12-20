package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.CalculationOutcome
import com.example.ui.theme.LocalLabColors
import com.example.ui.theme.ResultReadoutStyle
import kotlinx.coroutines.delay

@Composable
fun ResultsSection(
    outcome: CalculationOutcome,
    onCopyRatio: (String) -> Unit,
    onCopyInr: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val success = outcome as? CalculationOutcome.Success
    val placeholder = stringResource(R.string.result_placeholder)
    val hintText = when (outcome) {
        is CalculationOutcome.AwaitingInput -> stringResource(R.string.result_waiting_hint)
        is CalculationOutcome.Invalid -> if (outcome.isOverflow) {
            stringResource(R.string.error_overflow)
        } else {
            stringResource(R.string.result_invalid_hint)
        }
        is CalculationOutcome.Success -> null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.results_section_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = stringResource(R.string.results_precision_tag),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        // Separate Card 1: Prothrombin Ratio
        LabResultCard(
            title = stringResource(R.string.ratio_label),
            subtitle = stringResource(R.string.ratio_short_formula),
            valueText = success?.formattedRatio ?: placeholder,
            isActive = success != null,
            hintText = hintText,
            isError = outcome is CalculationOutcome.Invalid,
            accentColor = MaterialTheme.colorScheme.primary,
            accentContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            icon = Icons.Rounded.Science,
            copyContentDescription = stringResource(R.string.copy_ratio_cd),
            cardTestTag = "prothrombin_ratio_card",
            valueTestTag = "prothrombin_ratio_value",
            copyTestTag = "copy_ratio_button",
            onCopy = {
                if (success != null) {
                    onCopyRatio(success.formattedRatio)
                }
            },
        )

        // Separate Card 2: INR
        LabResultCard(
            title = stringResource(R.string.inr_label),
            subtitle = stringResource(R.string.inr_full_name) + " · " + stringResource(R.string.inr_short_formula),
            valueText = success?.formattedInr ?: placeholder,
            isActive = success != null,
            hintText = hintText,
            isError = outcome is CalculationOutcome.Invalid,
            accentColor = MaterialTheme.colorScheme.secondary,
            accentContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
            icon = Icons.Rounded.Analytics,
            copyContentDescription = stringResource(R.string.copy_inr_cd),
            cardTestTag = "inr_result_card",
            valueTestTag = "inr_result_value",
            copyTestTag = "copy_inr_button",
            onCopy = {
                if (success != null) {
                    onCopyInr(success.formattedInr)
                }
            },
        )
    }
}

@Composable
private fun LabResultCard(
    title: String,
    subtitle: String,
    valueText: String,
    isActive: Boolean,
    hintText: String?,
    isError: Boolean,
    accentColor: Color,
    accentContainerColor: Color,
    icon: ImageVector,
    copyContentDescription: String,
    cardTestTag: String,
    valueTestTag: String,
    copyTestTag: String,
    onCopy: () -> Unit,
) {
    val labColors = LocalLabColors.current
    var justCopied by remember { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1500L)
            justCopied = false
        }
    }

    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            isActive -> accentColor.copy(alpha = 0.42f)
            else -> labColors.cardBorder
        },
        animationSpec = tween(220),
        label = "result_border",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        shape = MaterialTheme.shapes.large,
        shadowElevation = if (isActive) 2.dp else 1.dp,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, borderColor),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        val accentBarColor = when {
            isError -> MaterialTheme.colorScheme.error
            isActive -> accentColor
            else -> MaterialTheme.colorScheme.outlineVariant
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = accentBarColor,
                        size = Size(width = 5.dp.toPx(), height = size.height),
                    )
                }
                .padding(start = 21.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
        ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isActive) accentContainerColor else MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isActive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Keep minimum 48.dp touch target on IconButton
                    IconButton(
                        onClick = {
                            if (isActive) {
                                justCopied = true
                                onCopy()
                            }
                        },
                        enabled = isActive,
                        modifier = Modifier.testTag(copyTestTag),
                    ) {
                        Icon(
                            imageVector = if (justCopied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                            contentDescription = copyContentDescription,
                            tint = when {
                                justCopied -> labColors.timerActive
                                isActive -> accentColor
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Responsive single-line 9-decimal readout (never clips or wraps digits)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                ) {
                    val charCount = valueText.length.coerceAtLeast(11)
                    // Estimate safe JetBrains Mono font size so all characters stay on one line
                    val maxFontSp = (maxWidth.value / (charCount * 0.65f)).coerceIn(15f, 30f)

                    Text(
                        text = valueText,
                        style = ResultReadoutStyle.copy(fontSize = maxFontSp.sp),
                        color = if (isActive) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag(valueTestTag),
                    )
                }

                if (hintText != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = hintText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
        }
    }
}
