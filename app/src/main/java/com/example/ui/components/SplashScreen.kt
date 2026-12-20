package com.example.ui.components

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SplashNavyTop = Color(0xFF051829)
private val SplashNavyMid = Color(0xFF082338)
private val SplashTealBottom = Color(0xFF073A49)
private val SplashCyanGlow = Color(0xFF22D3EE)
private val SplashTealAccent = Color(0xFF2DD4BF)
private val SplashTextPrimary = Color(0xFFF1F8FC)
private val SplashTextSecondary = Color(0xFFA9C9DC)

@Composable
fun LabMateSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
    }

    val iconScale = remember { Animatable(0.82f) }
    val iconAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(18f) }
    val textAlpha = remember { Animatable(0f) }
    val progressFraction = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            iconAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        launch {
            delay(180L)
            textAlpha.animateTo(1f, animationSpec = tween(480, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180L)
            textOffsetY.animateTo(0f, animationSpec = tween(480, easing = FastOutSlowInEasing))
        }
        progressFraction.animateTo(
            targetValue = 1f,
            animationSpec = tween(1450, easing = FastOutSlowInEasing),
        )
        delay(120L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SplashNavyTop, SplashNavyMid, SplashTealBottom)
                )
            )
            .testTag("labmate_splash_screen"),
    ) {
        // Subtle ambient scientific rings & radial cyan halo behind the icon
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.43f)
            val minDim = size.minDimension

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SplashCyanGlow.copy(alpha = 0.22f),
                        SplashTealAccent.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = minDim * 0.56f,
                ),
                radius = minDim * 0.56f,
                center = center,
            )

            drawCircle(
                color = SplashCyanGlow.copy(alpha = 0.09f),
                radius = minDim * 0.30f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = SplashTealAccent.copy(alpha = 0.06f),
                radius = minDim * 0.42f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(1.1f))

            // Prominent LabMate Emblem inside glossy navy-cyan rounded bezel
            Surface(
                modifier = Modifier
                    .size(136.dp)
                    .scale(iconScale.value)
                    .alpha(iconAlpha.value),
                shape = RoundedCornerShape(32.dp),
                color = SplashNavyMid,
                border = BorderStroke(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            SplashCyanGlow.copy(alpha = 0.65f),
                            SplashTealAccent.copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.14f),
                        )
                    ),
                ),
                shadowElevation = 18.dp,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_labmate_art_1797739453289),
                    contentDescription = stringResource(R.string.brand_icon_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(32.dp)),
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Brand Name, Identity Pill, and Tagline
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = textAlpha.value
                        translationY = textOffsetY.value.dp.toPx()
                    },
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 38.sp,
                        lineHeight = 44.sp,
                        letterSpacing = (-0.8).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = SplashTextPrimary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = SplashCyanGlow.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, SplashCyanGlow.copy(alpha = 0.28f)),
                ) {
                    Text(
                        text = stringResource(R.string.splash_module_label),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = SplashCyanGlow,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        letterSpacing = 0.2.sp,
                    ),
                    color = SplashTextSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.weight(1.25f))

            // Sleek bottom progress bar & offline indicator
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.alpha(textAlpha.value),
            ) {
                Canvas(
                    modifier = Modifier
                        .width(128.dp)
                        .height(3.5.dp),
                ) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.14f),
                        size = size,
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                    val activeWidth = size.width * progressFraction.value.coerceIn(0f, 1f)
                    if (activeWidth > 1f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(SplashTealAccent, SplashCyanGlow),
                            ),
                            topLeft = Offset.Zero,
                            size = Size(activeWidth, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = SplashTealAccent.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.offline_badge),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.4.sp,
                        ),
                        color = SplashTextSecondary.copy(alpha = 0.85f),
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
