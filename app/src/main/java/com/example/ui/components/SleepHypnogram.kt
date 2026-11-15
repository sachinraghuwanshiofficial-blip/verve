package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SleepHeartRatePoint
import com.example.data.model.SleepStageInterval
import com.example.data.model.SleepStageType
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepBlue
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.SleepPurple
import com.example.ui.theme.SleepStageAmber
import com.example.ui.theme.SleepStageBlue
import com.example.ui.theme.SleepStageCyan
import com.example.ui.theme.SleepStagePurple
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max

@Composable
fun SleepArchitectureHypnogram(
    stages: List<SleepStageInterval>,
    hrCurve: List<SleepHeartRatePoint>,
    startTimeMillis: Long,
    endTimeMillis: Long,
    deepMinutes: Int,
    remMinutes: Int,
    lightMinutes: Int,
    awakeMinutes: Int,
    lowestHr: Int,
    avgHr: Int,
    modifier: Modifier = Modifier
) {
    val timeFormatter = remember {
        DateTimeFormatter.ofPattern("h:mm a").withZone(ZoneId.systemDefault())
    }

    val resolvedStages = remember(stages, startTimeMillis, endTimeMillis, deepMinutes, remMinutes, lightMinutes, awakeMinutes) {
        if (stages.isNotEmpty()) {
            stages.sortedBy { it.startTime }
        } else {
            synthesizeFallbackIntervals(
                startTimeMillis = startTimeMillis,
                endTimeMillis = endTimeMillis,
                deepMinutes = deepMinutes,
                remMinutes = remMinutes,
                lightMinutes = lightMinutes,
                awakeMinutes = awakeMinutes
            )
        }
    }

    val spanStartMillis = remember(startTimeMillis, resolvedStages) {
        when {
            startTimeMillis > 0L -> startTimeMillis
            resolvedStages.isNotEmpty() -> resolvedStages.first().startTime.toEpochMilli()
            else -> 0L
        }
    }
    val spanEndMillis = remember(endTimeMillis, resolvedStages, spanStartMillis) {
        when {
            endTimeMillis > spanStartMillis -> endTimeMillis
            resolvedStages.isNotEmpty() -> resolvedStages.last().endTime.toEpochMilli().coerceAtLeast(spanStartMillis + 60_000L)
            else -> spanStartMillis + 60_000L
        }
    }
    val totalSpanMs = (spanEndMillis - spanStartMillis).coerceAtLeast(1L)

    val totalStageMinutes = max(1, deepMinutes + remMinutes + lightMinutes + awakeMinutes).toFloat()
    val legendItems = listOf(
        SleepStageData("Awake", awakeMinutes, ((awakeMinutes / totalStageMinutes) * 100f).toInt(), SleepStageAmber),
        SleepStageData("REM", remMinutes, ((remMinutes / totalStageMinutes) * 100f).toInt(), SleepStagePurple),
        SleepStageData("Light", lightMinutes, ((lightMinutes / totalStageMinutes) * 100f).toInt(), SleepStageCyan),
        SleepStageData("Deep (SWS)", deepMinutes, ((deepMinutes / totalStageMinutes) * 100f).toInt(), SleepStageBlue)
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // 1. 4-Tier Time-Axis Step-Line Hypnogram
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .testTag("hypnogram_timeline_canvas")
        ) {
            // Left tier labels
            Column(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceAround
            ) {
                Text(
                    text = "Awake",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = SleepStageAmber
                )
                Text(
                    text = "REM",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = SleepStagePurple
                )
                Text(
                    text = "Light",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = SleepStageCyan
                )
                Text(
                    text = "Deep",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = SleepStageBlue
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                if (size.width <= 0f || size.height <= 0f) return@Canvas

                val rowHeight = size.height / 4f
                fun tierCenterY(stage: SleepStageType): Float = when (stage) {
                    SleepStageType.AWAKE -> rowHeight * 0.5f
                    SleepStageType.REM -> rowHeight * 1.5f
                    SleepStageType.LIGHT -> rowHeight * 2.5f
                    SleepStageType.DEEP -> rowHeight * 3.5f
                }

                fun stageColor(stage: SleepStageType): Color = when (stage) {
                    SleepStageType.AWAKE -> SleepStageAmber
                    SleepStageType.REM -> SleepStagePurple
                    SleepStageType.LIGHT -> SleepStageCyan
                    SleepStageType.DEEP -> SleepStageBlue
                }

                // Draw horizontal tier guide lines
                for (tier in 0..3) {
                    val y = rowHeight * (tier + 0.5f)
                    drawLine(
                        color = DarkBorder.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val barThickness = 5.dp.toPx()
                val bandHeight = rowHeight * 0.68f
                val connectorWidth = 1.5.dp.toPx()

                var previousEndX: Float? = null
                var previousY: Float? = null

                for (interval in resolvedStages) {
                    val startRatio = ((interval.startTime.toEpochMilli() - spanStartMillis).toDouble() / totalSpanMs.toDouble())
                        .toFloat()
                        .coerceIn(0f, 1f)
                    val endRatio = ((interval.endTime.toEpochMilli() - spanStartMillis).toDouble() / totalSpanMs.toDouble())
                        .toFloat()
                        .coerceIn(startRatio, 1f)

                    val x0 = startRatio * size.width
                    val x1 = max(x0 + 2f, endRatio * size.width)
                    val y = tierCenterY(interval.stage)
                    val color = stageColor(interval.stage)

                    // Subtle translucent stage band
                    drawRect(
                        color = color.copy(alpha = 0.16f),
                        topLeft = Offset(x0, y - bandHeight / 2f),
                        size = Size(x1 - x0, bandHeight)
                    )

                    // Vertical transition step from previous tier
                    if (previousEndX != null && previousY != null && previousY != y) {
                        drawLine(
                            color = TextTertiary.copy(alpha = 0.65f),
                            start = Offset(x0, previousY),
                            end = Offset(x0, y),
                            strokeWidth = connectorWidth
                        )
                    }

                    // Crisp stage step bar
                    drawLine(
                        color = color,
                        start = Offset(x0, y),
                        end = Offset(x1, y),
                        strokeWidth = barThickness,
                        cap = StrokeCap.Round
                    )

                    previousEndX = x1
                    previousY = y
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Aligned X-Axis Timestamps (startTime, midpoint, endTime)
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.width(56.dp))
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (spanStartMillis > 0L && spanEndMillis > spanStartMillis) {
                    val midMillis = spanStartMillis + (totalSpanMs / 2L)
                    Text(
                        text = timeFormatter.format(Instant.ofEpochMilli(spanStartMillis)),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                    Text(
                        text = timeFormatter.format(Instant.ofEpochMilli(midMillis)),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                    Text(
                        text = timeFormatter.format(Instant.ofEpochMilli(spanEndMillis)),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                } else {
                    Text(
                        text = "Bedtime",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                    Text(
                        text = "Midpoint",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                    Text(
                        text = "Wake",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Stage Duration & Percentage Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (stage in legendItems) {
                Column(horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(8.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(stage.color)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stage.name,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    val durationText = if (stage.minutes >= 60) {
                        "${stage.minutes / 60}h ${stage.minutes % 60}m"
                    } else {
                        "${stage.minutes}m"
                    }
                    Text(
                        text = durationText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${stage.percentage}%",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = DarkBorder.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(14.dp))

        // 3. Aligned Sleeping Heart Rate Sparkline
        SleepingHeartRateSparkline(
            hrCurve = hrCurve,
            spanStartMillis = spanStartMillis,
            totalSpanMs = totalSpanMs,
            lowestHr = lowestHr,
            avgHr = avgHr
        )
    }
}

@Composable
private fun SleepingHeartRateSparkline(
    hrCurve: List<SleepHeartRatePoint>,
    spanStartMillis: Long,
    totalSpanMs: Long,
    lowestHr: Int,
    avgHr: Int
) {
    val validPoints = remember(hrCurve) {
        hrCurve.filter { it.bpm in 30..180 }.sortedBy { it.timestampMillis }
    }
    val computedMin = remember(validPoints, lowestHr) {
        if (lowestHr > 0) lowestHr else validPoints.minOfOrNull { it.bpm } ?: 0
    }
    val computedAvg = remember(validPoints, avgHr) {
        if (avgHr > 0) avgHr else if (validPoints.isNotEmpty()) validPoints.map { it.bpm }.average().toInt() else 0
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sleeping_hr_sparkline")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sleeping Heart Rate",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (computedMin > 0 || computedAvg > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Min: $computedMin bpm",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = RecoveryGreen
                    )
                    Text(
                        text = "Avg: $computedAvg bpm",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SleepStageCyan
                    )
                }
            } else {
                Text(
                    text = "No HR stream",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (validPoints.size >= 2) {
            val minVal = validPoints.minOf { it.bpm }
            val maxVal = validPoints.maxOf { it.bpm }
            val range = max(4, maxVal - minVal).toFloat()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(48.dp)
                        .fillMaxHeight()
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$maxVal",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                    Text(
                        text = "$minVal",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = RecoveryGreen
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas

                    val padY = 6.dp.toPx()
                    val usableHeight = (size.height - padY * 2f).coerceAtLeast(1f)

                    // Subtle baseline guide
                    drawLine(
                        color = DarkBorder.copy(alpha = 0.55f),
                        start = Offset(0f, size.height * 0.5f),
                        end = Offset(size.width, size.height * 0.5f),
                        strokeWidth = 1.dp.toPx()
                    )

                    val coords = validPoints.mapIndexed { idx, pt ->
                        val ratioX = if (spanStartMillis > 0L && totalSpanMs > 1L) {
                            ((pt.timestampMillis - spanStartMillis).toDouble() / totalSpanMs.toDouble())
                                .toFloat()
                                .coerceIn(0f, 1f)
                        } else {
                            idx.toFloat() / max(1, validPoints.size - 1)
                        }
                        val x = ratioX * size.width
                        val normY = ((maxVal - pt.bpm).toFloat() / range).coerceIn(0f, 1f)
                        val y = padY + normY * usableHeight
                        Offset(x, y)
                    }

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            val prev = coords[i - 1]
                            val curr = coords[i]
                            val midX = (prev.x + curr.x) * 0.5f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, size.height)
                        lineTo(coords.first().x, size.height)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                SleepStageCyan.copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = SleepStageCyan,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Highlight lowest overnight HR coordinate
                    val minIdx = validPoints.indices.minByOrNull { validPoints[it].bpm } ?: 0
                    val lowestOffset = coords[minIdx]
                    drawCircle(
                        color = RecoveryGreen.copy(alpha = 0.25f),
                        radius = 6.dp.toPx(),
                        center = lowestOffset
                    )
                    drawCircle(
                        color = RecoveryGreen,
                        radius = 3.dp.toPx(),
                        center = lowestOffset
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DarkBorder.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sleeping heart rate curve populates once overnight HR samples sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
        }
    }
}

private fun synthesizeFallbackIntervals(
    startTimeMillis: Long,
    endTimeMillis: Long,
    deepMinutes: Int,
    remMinutes: Int,
    lightMinutes: Int,
    awakeMinutes: Int
): List<SleepStageInterval> {
    val totalMins = (deepMinutes + remMinutes + lightMinutes + awakeMinutes)
    if (totalMins <= 0) return emptyList()

    val start = if (startTimeMillis > 0L) {
        Instant.ofEpochMilli(startTimeMillis)
    } else {
        Instant.now().minusSeconds(totalMins * 60L)
    }
    val blocks = listOf(
        SleepStageType.AWAKE to awakeMinutes.coerceAtMost(6),
        SleepStageType.LIGHT to (lightMinutes / 2),
        SleepStageType.DEEP to deepMinutes,
        SleepStageType.REM to (remMinutes / 2),
        SleepStageType.LIGHT to (lightMinutes - lightMinutes / 2),
        SleepStageType.REM to (remMinutes - remMinutes / 2),
        SleepStageType.AWAKE to (awakeMinutes - awakeMinutes.coerceAtMost(6)).coerceAtLeast(0)
    )
    var cursor = start
    return buildList {
        for ((type, mins) in blocks) {
            if (mins > 0) {
                val next = cursor.plusSeconds(mins * 60L)
                add(SleepStageInterval(type, cursor, next, mins))
                cursor = next
            }
        }
    }
}

@Composable
fun SleepHypnogramBar(
    deepMinutes: Int,
    remMinutes: Int,
    lightMinutes: Int,
    awakeMinutes: Int,
    modifier: Modifier = Modifier
) {
    val total = max(1, deepMinutes + remMinutes + lightMinutes + awakeMinutes).toFloat()

    val stages = listOf(
        SleepStageData("Awake", awakeMinutes, ((awakeMinutes / total) * 100).toInt(), StrainOrange),
        SleepStageData("REM", remMinutes, ((remMinutes / total) * 100).toInt(), SleepPurple),
        SleepStageData("Light", lightMinutes, ((lightMinutes / total) * 100).toInt(), SleepCyan),
        SleepStageData("Deep (SWS)", deepMinutes, ((deepMinutes / total) * 100).toInt(), SleepBlue)
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(DarkBorder)
        ) {
            for (stage in stages) {
                val rawWeight = stage.minutes / total
                if (rawWeight > 0.001f && !rawWeight.isNaN() && !rawWeight.isInfinite()) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(rawWeight.coerceIn(0.001f, 100f))
                            .background(stage.color)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (stage in stages) {
                Column(horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(8.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(stage.color)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stage.name,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${stage.minutes / 60}h ${stage.minutes % 60}m",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${stage.percentage}%",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class SleepStageData(
    val name: String,
    val minutes: Int,
    val percentage: Int,
    val color: Color
)
