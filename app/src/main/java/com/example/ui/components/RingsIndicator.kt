package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RecoveryState
import com.example.ui.theme.RecoveryContainer
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepContainer
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.StrainContainer
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.YellowModerate

@Composable
fun ConcentricRingsIndicator(
    recoveryScore: Int,
    recoveryState: RecoveryState,
    strainScore: Double,
    sleepScore: Int,
    modifier: Modifier = Modifier,
    size: Dp = 230.dp,
    strokeWidth: Dp = 15.dp,
    gap: Dp = 7.dp
) {
    val animatedRecovery by animateFloatAsState(
        targetValue = recoveryScore.toFloat().coerceIn(0f, 100f),
        animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
        label = "recovery"
    )

    val animatedStrain by animateFloatAsState(
        targetValue = strainScore.toFloat().coerceIn(0f, 21f),
        animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
        label = "strain"
    )

    val animatedSleep by animateFloatAsState(
        targetValue = sleepScore.toFloat().coerceIn(0f, 100f),
        animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
        label = "sleep"
    )

    val recoveryColor = when (recoveryState) {
        RecoveryState.GREEN -> RecoveryGreen
        RecoveryState.YELLOW -> YellowModerate
        RecoveryState.RED -> StrainRed
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val gapPx = gap.toPx()
            val centerOffset = Offset(size.toPx() / 2f, size.toPx() / 2f)

            // Outer Ring: Recovery (Radius 1)
            val outerRadius = (size.toPx() - strokePx) / 2f
            val outerTopLeft = Offset(centerOffset.x - outerRadius, centerOffset.y - outerRadius)
            val outerSize = Size(outerRadius * 2f, outerRadius * 2f)

            // Track
            drawArc(
                color = RecoveryContainer.copy(alpha = 0.5f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = outerTopLeft,
                size = outerSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Progress
            val recoverySweep = (animatedRecovery / 100f) * 360f
            if (recoverySweep > 0f) {
                drawArc(
                    color = recoveryColor,
                    startAngle = -90f,
                    sweepAngle = recoverySweep,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Middle Ring: Strain (Radius 2)
            val middleRadius = outerRadius - strokePx - gapPx
            val middleTopLeft = Offset(centerOffset.x - middleRadius, centerOffset.y - middleRadius)
            val middleSize = Size(middleRadius * 2f, middleRadius * 2f)

            // Track
            drawArc(
                color = StrainContainer.copy(alpha = 0.5f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = middleTopLeft,
                size = middleSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Progress (0 to 21 maps to 0 to 360 degrees)
            val strainSweep = (animatedStrain / 21f) * 360f
            if (strainSweep > 0f) {
                drawArc(
                    color = StrainOrange,
                    startAngle = -90f,
                    sweepAngle = strainSweep,
                    useCenter = false,
                    topLeft = middleTopLeft,
                    size = middleSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Inner Ring: Sleep (Radius 3)
            val innerRadius = middleRadius - strokePx - gapPx
            val innerTopLeft = Offset(centerOffset.x - innerRadius, centerOffset.y - innerRadius)
            val innerSize = Size(innerRadius * 2f, innerRadius * 2f)

            // Track
            drawArc(
                color = SleepContainer.copy(alpha = 0.5f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = innerTopLeft,
                size = innerSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Progress
            val sleepSweep = (animatedSleep / 100f) * 360f
            if (sleepSweep > 0f) {
                drawArc(
                    color = SleepCyan,
                    startAngle = -90f,
                    sweepAngle = sleepSweep,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        // Center Readout
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${recoveryScore}%",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp
                ),
                color = recoveryColor
            )
            Text(
                text = "RECOVERY",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Strain ${String.format("%.1f", strainScore)}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                ),
                color = StrainOrange
            )
        }
    }
}

@Composable
fun SingleRingGauge(
    score: Float,
    maxScore: Float = 100f,
    scoreText: String,
    subText: String,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 150.dp,
    strokeWidth: Dp = 13.dp
) {
    val safeMax = if (maxScore <= 0f || maxScore.isNaN()) 100f else maxScore
    val safeScore = if (score.isNaN() || score < 0f) 0f else score.coerceAtMost(safeMax)
    val animatedProgress by animateFloatAsState(
        targetValue = (safeScore / safeMax).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "single_ring_progress"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val arcSize = size.toPx() - strokePx
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val canvasArcSize = Size(arcSize, arcSize)

            // Background Track
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = canvasArcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Foreground Progress Arc
            val sweep = animatedProgress * 360f
            if (sweep > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = canvasArcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = scoreText,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 36.sp
                ),
                color = color
            )
            if (subText.isNotBlank()) {
                Text(
                    text = subText.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

