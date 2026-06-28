package com.example

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    // Animation states
    val transitionState = remember { MutableTransitionState(false) }
    val transition = rememberTransition(transitionState)

    // Trigger animation
    LaunchedEffect(Unit) {
        transitionState.targetState = true
        delay(2500) // 2.5 seconds splash time
        onTimeout()
    }

    val scale by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow) },
        label = "Scale"
    ) { state -> if (state) 1f else 0.4f }

    val alpha by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 1000, easing = LinearOutSlowInEasing) },
        label = "Alpha"
    ) { state -> if (state) 1f else 0f }

    val rotation by transition.animateFloat(
        transitionSpec = { spring(stiffness = Spring.StiffnessVeryLow) },
        label = "Rotation"
    ) { state -> if (state) 360f else 0f }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val backgroundColor = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        backgroundColor,
                        backgroundColor,
                        MaterialTheme.colorScheme.surface
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(24.dp)
                .alpha(alpha)
        ) {
            // Stunning Custom Automotive Graphic / Logo drawn using Canvas
            Box(
                modifier = Modifier
                    .size(150.dp)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Draw outer glowing speed gauge arc
                    drawArc(
                        color = secondaryColor.copy(alpha = 0.2f),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    
                    drawArc(
                        color = primaryColor,
                        startAngle = 135f,
                        sweepAngle = 180f, // active arc part
                        useCenter = false,
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Draw abstract sleek car/speed silhouette path
                    val carPath = Path().apply {
                        // Spoiler
                        moveTo(size.width * 0.20f, size.height * 0.55f)
                        lineTo(size.width * 0.25f, size.height * 0.48f)
                        // Roof line
                        quadraticTo(
                            size.width * 0.45f, size.height * 0.32f,
                            size.width * 0.65f, size.height * 0.45f
                        )
                        // Hood line
                        lineTo(size.width * 0.85f, size.height * 0.58f)
                        // Front bumper
                        lineTo(size.width * 0.85f, size.height * 0.64f)
                        // Bottom line
                        lineTo(size.width * 0.15f, size.height * 0.64f)
                        close()
                    }
                    drawPath(
                        path = carPath,
                        color = secondaryColor,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Draw speed dynamic lines
                    drawLine(
                        color = primaryColor,
                        start = Offset(size.width * 0.05f, size.height * 0.68f),
                        end = Offset(size.width * 0.25f, size.height * 0.68f),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = secondaryColor,
                        start = Offset(size.width * 0.12f, size.height * 0.74f),
                        end = Offset(size.width * 0.32f, size.height * 0.74f),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Dial needle
                    val needleLength = size.width * 0.35f
                    val needleAngleRad = Math.toRadians(215.0).toFloat()
                    val needleEnd = Offset(
                        size.width / 2 + needleLength * kotlin.math.cos(needleAngleRad),
                        size.height / 2 + needleLength * kotlin.math.sin(needleAngleRad)
                    )
                    drawLine(
                        color = primaryColor,
                        start = Offset(size.width / 2, size.height / 2),
                        end = needleEnd,
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // App Name with high-quality Display Typography
            Text(
                text = "Ghardaïadriver",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onBackground
                ),
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Arabic Subtitle for Ghardaïadriver
            Text(
                text = "تطبيق خدمات التوصيل والنقل في غرداية",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    color = MaterialTheme.colorScheme.primary
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Glowing loader/status dot animation
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "Dots")
                val dotAlpha1 by infiniteTransition.animateFloat(
                    initialValue = 0.2f, targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Reverse),
                    label = "Dot1"
                )
                val dotAlpha2 by infiniteTransition.animateFloat(
                    initialValue = 0.2f, targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(600, delayMillis = 200, easing = LinearEasing), RepeatMode.Reverse),
                    label = "Dot2"
                )
                val dotAlpha3 by infiniteTransition.animateFloat(
                    initialValue = 0.2f, targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(600, delayMillis = 400, easing = LinearEasing), RepeatMode.Reverse),
                    label = "Dot3"
                )

                Box(modifier = Modifier.size(10.dp).alpha(dotAlpha1).background(primaryColor, shape = androidx.compose.foundation.shape.CircleShape))
                Box(modifier = Modifier.size(10.dp).alpha(dotAlpha2).background(secondaryColor, shape = androidx.compose.foundation.shape.CircleShape))
                Box(modifier = Modifier.size(10.dp).alpha(dotAlpha3).background(primaryColor, shape = androidx.compose.foundation.shape.CircleShape))
            }
        }
    }
}
