package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.StrainRed
import com.example.ui.theme.YellowModerate

@Composable
fun BaselineBandChart(
    currentValue: Double,
    baselineMean: Double,
    baselineStdDev: Double,
    unit: String,
    metricName: String,
    lowerIsBetter: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Sanitize all inputs to prevent NaN or non-positive values
    val safeMean = if (baselineMean.isNaN() || baselineMean <= 0.0) 50.0 else baselineMean
    val safeStdDev = if (baselineStdDev.isNaN() || baselineStdDev <= 0.0) (safeMean * 0.12).coerceAtLeast(3.0) else baselineStdDev
    val safeCurrent = if (currentValue.isNaN() || currentValue <= 0.0) safeMean else currentValue

    val lowerBand = (safeMean - safeStdDev).coerceAtLeast(5.0)
    val upperBand = safeMean + safeStdDev
    val minDisplay = (safeMean - safeStdDev * 2.5).coerceAtLeast(0.0)
    val maxDisplay = (safeMean + safeStdDev * 2.5).coerceAtLeast(minDisplay + 10.0)
    val range = (maxDisplay - minDisplay).coerceAtLeast(5.0)

    val delta = safeCurrent - safeMean
    val isWithinNormal = safeCurrent in lowerBand..upperBand
    val statusColor = when {
        isWithinNormal -> YellowModerate
        (!lowerIsBetter && safeCurrent > upperBand) || (lowerIsBetter && safeCurrent < lowerBand) -> RecoveryGreen
        else -> StrainRed
    }

    val statusText = when {
        isWithinNormal -> "Within Baseline Range"
        (!lowerIsBetter && safeCurrent > upperBand) -> "Above Baseline (+${delta.toInt()} $unit)"
        (lowerIsBetter && safeCurrent < lowerBand) -> "Optimal Rest (-${(-delta).toInt()} $unit)"
        else -> "Suppressed vs Baseline (${delta.toInt()} $unit)"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DarkSurfaceElevated)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = metricName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = statusColor
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Visual Baseline Band Track
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height

            if (canvasWidth <= 0f || canvasHeight <= 0f) return@Canvas

            // 1. Background Rail
            drawRoundRect(
                color = DarkBorder,
                topLeft = Offset(0f, canvasHeight * 0.35f),
                size = Size(canvasWidth, (canvasHeight * 0.30f).coerceAtLeast(2f)),
                cornerRadius = CornerRadius(8f, 8f)
            )

            // 2. Normal Baseline Band (Mean +/- 1 StdDev)
            val bandStartRaw = ((lowerBand - minDisplay) / range).toFloat()
            val bandEndRaw = ((upperBand - minDisplay) / range).toFloat()

            val bandStartFraction = if (bandStartRaw.isNaN()) 0.25f else bandStartRaw.coerceIn(0f, 1f)
            val bandEndFraction = if (bandEndRaw.isNaN()) 0.75f else bandEndRaw.coerceIn(bandStartFraction, 1f)

            val bandLeft = (canvasWidth * bandStartFraction).coerceIn(0f, canvasWidth)
            val availableWidth = (canvasWidth - bandLeft).coerceAtLeast(0f)
            val bandWidth = (canvasWidth * (bandEndFraction - bandStartFraction)).coerceIn(0f, availableWidth)

            if (bandWidth > 0f) {
                drawRoundRect(
                    color = Color(0xFF3B82F6).copy(alpha = 0.35f),
                    topLeft = Offset(bandLeft, canvasHeight * 0.20f),
                    size = Size(bandWidth, (canvasHeight * 0.60f).coerceAtLeast(4f)),
                    cornerRadius = CornerRadius(6f.coerceAtMost(bandWidth / 2f), 6f)
                )
            }

            // 3. Baseline Mean Center Line
            val meanRaw = ((safeMean - minDisplay) / range).toFloat()
            val meanFraction = if (meanRaw.isNaN()) 0.5f else meanRaw.coerceIn(0f, 1f)
            val meanX = (canvasWidth * meanFraction).coerceIn(0f, canvasWidth)

            drawLine(
                color = Color.White.copy(alpha = 0.6f),
                start = Offset(meanX, canvasHeight * 0.10f),
                end = Offset(meanX, canvasHeight * 0.90f),
                strokeWidth = 3f
            )

            // 4. Current Value Marker Point
            val currentRaw = ((safeCurrent - minDisplay) / range).toFloat()
            val currentFraction = if (currentRaw.isNaN()) 0.5f else currentRaw.coerceIn(0f, 1f)
            val currentX = (canvasWidth * currentFraction).coerceIn(0f, canvasWidth)

            drawCircle(
                color = statusColor,
                radius = 9f,
                center = Offset(currentX, canvasHeight * 0.50f)
            )
            drawCircle(
                color = Color.White,
                radius = 4f,
                center = Offset(currentX, canvasHeight * 0.50f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Range Labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${lowerBand.toInt()} $unit (Lower Normal)",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Mean ${safeMean.toInt()} $unit",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${upperBand.toInt()} $unit (Upper Normal)",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
