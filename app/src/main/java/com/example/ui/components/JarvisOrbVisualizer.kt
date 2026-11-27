package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JarvisAmberGold
import com.example.ui.theme.JarvisArcBlue
import com.example.ui.theme.JarvisBlack
import com.example.ui.theme.JarvisCyanGlow
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisGlassBorder
import com.example.ui.theme.JarvisGlassSurface
import com.example.ui.theme.JarvisNeonCyan
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisOrbVisualizer(
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    voiceAmplitude: Float,
    orbSize: Dp = 220.dp,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_orb_transition")

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening || isThinking) 4500 else 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_rotation"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSpeaking || isListening) 3200 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_rotation"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening || isSpeaking) 550 else 1600,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val activeColor = when {
        isListening -> JarvisNeonCyan
        isThinking -> JarvisAmberGold
        isSpeaking -> JarvisCyanGlow
        else -> JarvisElectricBlue
    }

    val statusLabel = when {
        isListening -> "LISTENING..."
        isThinking -> "PROCESSING..."
        isSpeaking -> "SPEAKING..."
        else -> "TAP CORE"
    }

    Box(
        modifier = Modifier
            .size(orbSize)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = JarvisNeonCyan),
                onClick = onClick
            )
            .testTag("jarvis_orb_visualizer"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f
            val dynamicAmp = if (isListening || isSpeaking) {
                (0.15f + voiceAmplitude.coerceIn(0f, 1f) * 0.35f)
            } else {
                0.08f
            }

            // Ambient radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColor.copy(alpha = 0.38f * pulseScale),
                        JarvisElectricBlue.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = center
            )

            // Outer HUD calibration ring with ticks
            val outerRingRadius = maxRadius * 0.92f
            drawCircle(
                color = activeColor.copy(alpha = 0.35f),
                radius = outerRingRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            for (i in 0 until 36) {
                val angleRad = Math.toRadians((i * 10.0) + outerRotation * 0.3)
                val tickInner = if (i % 3 == 0) outerRingRadius * 0.91f else outerRingRadius * 0.95f
                val start = Offset(
                    x = center.x + (tickInner * cos(angleRad)).toFloat(),
                    y = center.y + (tickInner * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (outerRingRadius * cos(angleRad)).toFloat(),
                    y = center.y + (outerRingRadius * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = activeColor.copy(alpha = if (i % 3 == 0) 0.85f else 0.35f),
                    start = start,
                    end = end,
                    strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.dp.toPx()
                )
            }

            // Rotating segmented tactical arcs (Outer)
            rotate(degrees = outerRotation, pivot = center) {
                val arcRadius = maxRadius * 0.78f
                val arcSize = Size(arcRadius * 2, arcRadius * 2)
                val topLeft = Offset(center.x - arcRadius, center.y - arcRadius)

                for (sweepStart in listOf(0f, 120f, 240f)) {
                    drawArc(
                        color = activeColor,
                        startAngle = sweepStart,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Counter-rotating inner Reactor Ring
            rotate(degrees = innerRotation, pivot = center) {
                val innerArcRadius = maxRadius * (0.60f + dynamicAmp * 0.25f)
                val arcSize = Size(innerArcRadius * 2, innerArcRadius * 2)
                val topLeft = Offset(center.x - innerArcRadius, center.y - innerArcRadius)

                for (sweepStart in listOf(30f, 150f, 270f)) {
                    drawArc(
                        color = JarvisArcBlue.copy(alpha = 0.9f),
                        startAngle = sweepStart,
                        sweepAngle = 55f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Voice waveform radial frequency bars around the core
            val waveBaseRadius = maxRadius * 0.44f
            val barCount = 24
            for (b in 0 until barCount) {
                val angleDeg = (b * (360f / barCount)) + innerRotation * 0.5f
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val waveMod = if (isListening || isSpeaking) {
                    val harmonic = kotlin.math.abs(sin((b * 0.7) + (outerRotation * 0.08))).toFloat()
                    waveBaseRadius * (0.12f + harmonic * (0.35f + voiceAmplitude * 0.4f))
                } else {
                    waveBaseRadius * 0.08f
                }

                val start = Offset(
                    x = center.x + (waveBaseRadius * cos(angleRad)).toFloat(),
                    y = center.y + (waveBaseRadius * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + ((waveBaseRadius + waveMod) * cos(angleRad)).toFloat(),
                    y = center.y + ((waveBaseRadius + waveMod) * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = activeColor.copy(alpha = 0.85f),
                    start = start,
                    end = end,
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Glowing Arc Reactor Inner Core
            val coreRadius = maxRadius * 0.34f * pulseScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColor.copy(alpha = 0.55f),
                        JarvisBlack.copy(alpha = 0.9f)
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )

            drawCircle(
                color = activeColor,
                radius = coreRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = when {
                    isListening -> Icons.Default.Mic
                    isThinking -> Icons.Default.Psychology
                    isSpeaking -> Icons.Default.GraphicEq
                    else -> Icons.Default.Mic
                },
                contentDescription = "JARVIS Core Microphone",
                tint = activeColor,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                color = activeColor,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun GlassmorphicHudCard(
    modifier: Modifier = Modifier,
    accentBorderColor: Color = JarvisGlassBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        JarvisGlassSurface.copy(alpha = 0.82f),
                        JarvisBlack.copy(alpha = 0.88f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentBorderColor.copy(alpha = 0.85f),
                        accentBorderColor.copy(alpha = 0.25f),
                        accentBorderColor.copy(alpha = 0.65f)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(16.dp),
        content = content
    )
}
