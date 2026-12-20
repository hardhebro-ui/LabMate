package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.StopwatchStatus
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalLabColors
import com.example.ui.theme.StopwatchReadoutStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun StopwatchCard(
    status: StopwatchStatus,
    elapsedFormatted: String,
    minutesSubcaption: String?,
    dialProgress: Float,
    canReset: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val labColors = LocalLabColors.current
    val haptic = LocalHapticFeedback.current
    val isRunning = status == StopwatchStatus.RUNNING

    val statusBadgeBg by animateColorAsState(
        targetValue = when (status) {
            StopwatchStatus.READY -> MaterialTheme.colorScheme.surfaceVariant
            StopwatchStatus.RUNNING -> labColors.successBadgeBg
            StopwatchStatus.CAPTURED -> MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = tween(220),
        label = "status_bg",
    )

    val statusBadgeFg by animateColorAsState(
        targetValue = when (status) {
            StopwatchStatus.READY -> MaterialTheme.colorScheme.onSurfaceVariant
            StopwatchStatus.RUNNING -> labColors.successBadgeFg
            StopwatchStatus.CAPTURED -> MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = tween(220),
        label = "status_fg",
    )

    val borderColor by animateColorAsState(
        targetValue = if (isRunning) labColors.timerActive.copy(alpha = 0.55f) else labColors.cardBorder,
        animationSpec = tween(250),
        label = "border_color",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    val elapsedCd = stringResource(R.string.stopwatch_elapsed_cd, elapsedFormatted)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        shadowElevation = 2.dp,
        tonalElevation = 1.dp,
        border = BorderStroke(if (isRunning) 1.5.dp else 1.dp, borderColor),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            labColors.heroGradientStart,
                            MaterialTheme.colorScheme.surfaceContainerLowest,
                            labColors.heroGradientEnd,
                        )
                    )
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header row: Section label + Status badge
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
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.stopwatch_section_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusBadgeBg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(if (isRunning) pulseAlpha else 1f)
                                .clip(CircleShape)
                                .background(
                                    when (status) {
                                        StopwatchStatus.READY -> MaterialTheme.colorScheme.outline
                                        StopwatchStatus.RUNNING -> labColors.timerActive
                                        StopwatchStatus.CAPTURED -> MaterialTheme.colorScheme.primary
                                    }
                                )
                        )
                        Text(
                            text = when (status) {
                                StopwatchStatus.READY -> stringResource(R.string.stopwatch_status_ready)
                                StopwatchStatus.RUNNING -> stringResource(R.string.stopwatch_status_running)
                                StopwatchStatus.CAPTURED -> stringResource(R.string.stopwatch_status_captured)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = statusBadgeFg,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Precision Chronograph Dial + Digital Readout
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp),
                contentAlignment = Alignment.Center,
            ) {
                val dialSize = min(maxWidth.value, maxHeight.value).dp
                val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                val majorTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                val minorTickColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                val primaryColor = MaterialTheme.colorScheme.primary
                val secondaryColor = labColors.timerActive
                val innerCircleBg = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.86f)

                Canvas(modifier = Modifier.size(dialSize)) {
                    val diameter = size.minDimension
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = diameter / 2f - 8.dp.toPx()
                    val innerBgRadius = outerRadius - 14.dp.toPx()

                    // Soft circular backing plate
                    drawCircle(
                        color = innerCircleBg,
                        radius = innerBgRadius,
                        center = center,
                    )

                    // 60 radial precision ticks
                    for (i in 0 until 60) {
                        val isMajor = i % 5 == 0
                        val angleRad = ((i * 6.0) - 90.0) * (PI / 180.0)
                        val tickStartR = if (isMajor) outerRadius - 14.dp.toPx() else outerRadius - 9.dp.toPx()
                        val tickEndR = outerRadius - 3.dp.toPx()
                        val start = Offset(
                            x = center.x + (tickStartR * cos(angleRad)).toFloat(),
                            y = center.y + (tickStartR * sin(angleRad)).toFloat(),
                        )
                        val end = Offset(
                            x = center.x + (tickEndR * cos(angleRad)).toFloat(),
                            y = center.y + (tickEndR * sin(angleRad)).toFloat(),
                        )
                        drawLine(
                            color = if (isMajor) majorTickColor else minorTickColor,
                            start = start,
                            end = end,
                            strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // Base ring
                    val arcInset = 4.dp.toPx()
                    val arcSize = Size(diameter - arcInset * 2, diameter - arcInset * 2)
                    val arcTopLeft = Offset(
                        x = center.x - arcSize.width / 2f,
                        y = center.y - arcSize.height / 2f,
                    )
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
                    )

                    // Active sweeping arc
                    val sweep = if (status == StopwatchStatus.READY) 0f else dialProgress * 360f
                    if (sweep > 0.5f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0f to secondaryColor,
                                0.5f to primaryColor,
                                1f to secondaryColor,
                                center = center,
                            ),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                        )

                        // Glowing indicator dot on arc tip
                        val tipAngleRad = ((sweep - 90f) * (PI / 180.0))
                        val tipRadius = arcSize.width / 2f
                        val tipCenter = Offset(
                            x = center.x + (tipRadius * cos(tipAngleRad)).toFloat(),
                            y = center.y + (tipRadius * sin(tipAngleRad)).toFloat(),
                        )
                        drawCircle(
                            color = if (isRunning) secondaryColor.copy(alpha = 0.25f) else primaryColor.copy(alpha = 0.2f),
                            radius = 8.dp.toPx(),
                            center = tipCenter,
                        )
                        drawCircle(
                            color = if (isRunning) secondaryColor else primaryColor,
                            radius = 4.dp.toPx(),
                            center = tipCenter,
                        )
                    }
                }

                // Centered Digital Readout
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .semantics { contentDescription = elapsedCd }
                        .testTag("stopwatch_display"),
                ) {
                    val parts = elapsedFormatted.split('.')
                    val secPart = parts.getOrElse(0) { "00" }
                    val msPart = parts.getOrElse(1) { "000" }
                    val secFontSize = when {
                        secPart.length >= 4 -> 32.sp
                        secPart.length == 3 -> 38.sp
                        else -> 44.sp
                    }
                    val msFontSize = when {
                        secPart.length >= 4 -> 20.sp
                        secPart.length == 3 -> 24.sp
                        else -> 28.sp
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = secPart,
                            style = StopwatchReadoutStyle.copy(fontSize = secFontSize),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = ".$msPart",
                            style = StopwatchReadoutStyle.copy(
                                fontFamily = JetBrainsMono,
                                fontSize = msFontSize,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.5).sp,
                            ),
                            color = if (isRunning) labColors.timerActive else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.stopwatch_unit_seconds).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (minutesSubcaption != null) {
                            Text(
                                text = "• $minutesSubcaption",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMono,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = when (status) {
                    StopwatchStatus.READY -> stringResource(R.string.stopwatch_hint_ready)
                    StopwatchStatus.RUNNING -> stringResource(R.string.stopwatch_hint_running)
                    StopwatchStatus.CAPTURED -> stringResource(R.string.stopwatch_hint_captured)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Start / Stop & Secondary Reset controls
            val primaryContainerColor by animateColorAsState(
                targetValue = if (isRunning) labColors.timerStop else MaterialTheme.colorScheme.primary,
                animationSpec = tween(180),
                label = "start_stop_bg",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (isRunning) onStop() else onStart()
                    },
                    modifier = Modifier
                        .weight(1.7f)
                        .height(54.dp)
                        .testTag(if (isRunning) "stopwatch_stop_button" else "stopwatch_start_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryContainerColor,
                        contentColor = Color.White,
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 2.dp,
                        pressedElevation = 0.dp,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRunning) {
                            stringResource(R.string.btn_stop_calculate)
                        } else {
                            stringResource(R.string.btn_start)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onReset()
                    },
                    enabled = canReset,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("stopwatch_reset_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (canReset) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_reset_timer),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
