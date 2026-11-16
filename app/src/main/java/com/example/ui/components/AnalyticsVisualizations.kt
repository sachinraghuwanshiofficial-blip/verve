package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.engine.CardioLoadAcwrSummary
import com.example.data.engine.DaytimeBlockType
import com.example.data.engine.DaytimeStressBreakdown
import com.example.data.engine.EnergyBankPoint
import com.example.data.engine.OptionalBiometricsSnapshot
import com.example.data.engine.SleepConsistencySummary
import com.example.data.engine.TrainingStatus
import com.example.data.engine.VitalBaselineStatus
import com.example.data.engine.VitalRadarMetric
import com.example.data.engine.WorkoutWindowMarker
import com.example.data.model.MetricType
import com.example.ui.theme.BevelBorder
import com.example.ui.theme.BevelCard
import com.example.ui.theme.BevelCardInner
import com.example.ui.theme.BevelRecoveryEmerald
import com.example.ui.theme.BevelSleepCyan
import com.example.ui.theme.BevelSleepIndigo
import com.example.ui.theme.BevelStrainAmber
import com.example.ui.theme.BevelStressRose
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EnergyBankChartCard(
    points: List<EnergyBankPoint>,
    workoutMarkers: List<WorkoutWindowMarker>,
    currentEnergyPercent: Int,
    onCardClick: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember(points) { mutableStateOf(points.lastIndex.coerceAtLeast(0)) }
    val selectedPoint = points.getOrNull(selectedIdx)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier)
            .testTag("energy_bank_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BevelCard),
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.BatteryChargingFull,
                        contentDescription = "Energy Bank",
                        tint = BevelRecoveryEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Energy Bank",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (selectedPoint != null) {
                                val workoutNote = selectedPoint.label?.let { " • $it" } ?: ""
                                "${String.format(Locale.US, "%02d:00", selectedPoint.hourOfDay)} • Avg ${selectedPoint.avgBpm} bpm$workoutNote"
                            } else {
                                "Hourly recovery trajectory"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = TextSecondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val displayPct = selectedPoint?.energyPercent ?: currentEnergyPercent
                    val badgeColor = when {
                        displayPct >= 60 -> BevelRecoveryEmerald
                        displayPct >= 30 -> BevelStrainAmber
                        else -> BevelStressRose
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "$displayPct%",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    if (onInfoClick != null) {
                        InfoIconButton(
                            onClick = onInfoClick,
                            contentDescription = "Energy Bank Info",
                            testTag = "info_button_energy_bank"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (points.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .pointerInput(points) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                if (size.width > 0 && points.isNotEmpty()) {
                                    val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    selectedIdx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                }
                            }
                        }
                ) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val startHour = points.first().hourOfDay.toFloat()
                    val endHour = max(startHour + 1f, points.last().hourOfDay.toFloat())
                    val hourSpan = (endHour - startHour).coerceAtLeast(1f)
                    val padTop = 8.dp.toPx()
                    val padBottom = 6.dp.toPx()
                    val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                    // Horizontal 50% & 25% guides
                    for (pct in listOf(25f, 50f, 75f)) {
                        val y = padTop + ((100f - pct) / 100f) * usableH
                        drawLine(
                            color = BevelBorder.copy(alpha = 0.7f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Shaded workout windows (e.g. Morning Tempo Run)
                    for (marker in workoutMarkers) {
                        val x0 = (((marker.startHourFraction - startHour) / hourSpan).coerceIn(0f, 1f)) * size.width
                        val x1 = max(x0 + 6.dp.toPx(), (((marker.endHourFraction - startHour) / hourSpan).coerceIn(0f, 1f)) * size.width)
                        drawRoundRect(
                            color = BevelStrainAmber.copy(alpha = 0.18f),
                            topLeft = Offset(x0, 0f),
                            size = Size(x1 - x0, size.height),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                    }

                    val coords = points.mapIndexed { idx, pt ->
                        val x = (idx.toFloat() / max(1, points.size - 1)) * size.width
                        val y = padTop + ((100f - pt.energyPercent.toFloat().coerceIn(0f, 100f)) / 100f) * usableH
                        Offset(x, y)
                    }

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            val p0 = coords[i - 1]
                            val p1 = coords[i]
                            val midX = (p0.x + p1.x) * 0.5f
                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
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
                                BevelRecoveryEmerald.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = BevelRecoveryEmerald,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )

                    val selCoord = coords.getOrNull(selectedIdx)
                    if (selCoord != null) {
                        drawLine(
                            color = TextTertiary.copy(alpha = 0.5f),
                            start = Offset(selCoord.x, 0f),
                            end = Offset(selCoord.x, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawCircle(
                            color = BevelRecoveryEmerald.copy(alpha = 0.25f),
                            radius = 7.dp.toPx(),
                            center = selCoord
                        )
                        drawCircle(
                            color = BevelRecoveryEmerald,
                            radius = 3.5.dp.toPx(),
                            center = selCoord
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${String.format(Locale.US, "%02d:00", points.first().hourOfDay)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                    if (workoutMarkers.isNotEmpty()) {
                        Text(
                            text = "Shaded: ${workoutMarkers.first().title}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = BevelStrainAmber
                        )
                    }
                    Text(
                        text = "${String.format(Locale.US, "%02d:00", points.last().hourOfDay)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                }
            } else {
                Text(
                    text = "Energy trajectory updates once morning recovery and daytime HR samples sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
fun HealthMonitorGridCard(
    vitals: List<VitalRadarMetric>,
    onTileClick: (MetricType) -> Unit = {},
    onTileInfoClick: ((MetricType) -> Unit)? = null,
    visibleIds: Set<String>? = null,
    modifier: Modifier = Modifier
) {
    val displayedVitals = remember(vitals, visibleIds) {
        if (visibleIds == null) vitals else vitals.filter { it.id in visibleIds }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("health_monitor_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BevelCard),
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.MonitorHeart,
                        contentDescription = "Health Monitor",
                        tint = BevelSleepCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Health Monitor",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val inRangeCount = displayedVitals.count { it.status == VitalBaselineStatus.NORMAL }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = BevelRecoveryEmerald.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "$inRangeCount/${displayedVitals.size} In Range",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = BevelRecoveryEmerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val row1 = displayedVitals.take(2)
            val row2 = displayedVitals.drop(2).take(2)

            fun metricTypeForId(id: String): MetricType = when (id) {
                "hrv" -> MetricType.HRV
                "rhr" -> MetricType.RESTING_HR
                "rr" -> MetricType.RESP_RATE
                else -> MetricType.SPO2
            }

            if (row1.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row1.forEach { metric ->
                        val mType = metricTypeForId(metric.id)
                        VitalSparklineTile(
                            metric = metric,
                            onClick = { onTileClick(mType) },
                            onInfoClick = onTileInfoClick?.let { cb -> { cb(mType) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (row1.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            if (row2.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row2.forEach { metric ->
                        val mType = metricTypeForId(metric.id)
                        VitalSparklineTile(
                            metric = metric,
                            onClick = { onTileClick(mType) },
                            onInfoClick = onTileInfoClick?.let { cb -> { cb(mType) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (row2.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun VitalSparklineTile(
    metric: VitalRadarMetric,
    onClick: () -> Unit,
    onInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pillColor = when (metric.status) {
        VitalBaselineStatus.NORMAL -> BevelRecoveryEmerald
        VitalBaselineStatus.ELEVATED -> BevelStrainAmber
        VitalBaselineStatus.LOW -> BevelStressRose
    }

    Surface(
        onClick = onClick,
        modifier = modifier.testTag("vital_tile_${metric.id}"),
        shape = RoundedCornerShape(14.dp),
        color = BevelCardInner,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = metric.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextSecondary,
                    maxLines = 1
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = pillColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = metric.statusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = pillColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (onInfoClick != null) {
                        InfoIconButton(
                            onClick = onInfoClick,
                            contentDescription = "Info about ${metric.label}",
                            testTag = "info_button_${metric.id}",
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = metric.currentValue,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = metric.unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 7-day mini sparkline
            if (metric.sparkline7d.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                ) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val minV = metric.sparkline7d.minOrNull() ?: 0.0
                    val maxV = metric.sparkline7d.maxOrNull() ?: 1.0
                    val range = max(0.5, maxV - minV)
                    val coords = metric.sparkline7d.mapIndexed { idx, v ->
                        val x = (idx.toFloat() / max(1, metric.sparkline7d.size - 1)) * size.width
                        val normY = ((maxV - v) / range).toFloat().coerceIn(0f, 1f)
                        Offset(x, 3.dp.toPx() + normY * (size.height - 6.dp.toPx()))
                    }
                    val path = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            lineTo(coords[i].x, coords[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = pillColor,
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = pillColor,
                        radius = 2.5.dp.toPx(),
                        center = coords.last()
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = metric.baselineValue,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextTertiary
            )
        }
    }
}

@Composable
fun StressMovementTimelineCard(
    breakdown: DaytimeStressBreakdown,
    onCardClick: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier)
            .testTag("stress_movement_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BevelCard),
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Daytime Stress Timeline",
                        tint = BevelStressRose,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Daytime Stress & Movement",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "24h (15m)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    if (onInfoClick != null) {
                        InfoIconButton(
                            onClick = onInfoClick,
                            contentDescription = "Stress and Movement Info",
                            testTag = "info_button_stress_movement"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 96-block color-coded 24h bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BevelCardInner)
            ) {
                if (size.width <= 0f || size.height <= 0f || breakdown.blocks.isEmpty()) return@Canvas
                val blockW = size.width / breakdown.blocks.size.toFloat()
                for (block in breakdown.blocks) {
                    val color = when (block.type) {
                        DaytimeBlockType.SLEEP -> BevelSleepIndigo.copy(alpha = 0.55f)
                        DaytimeBlockType.REST -> BevelRecoveryEmerald.copy(alpha = 0.45f)
                        DaytimeBlockType.MOVEMENT -> BevelSleepCyan
                        DaytimeBlockType.STRESS -> BevelStressRose
                    }
                    drawRect(
                        color = color,
                        topLeft = Offset(block.blockIndex * blockW, 0f),
                        size = Size(max(1f, blockW - 0.5f), size.height)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("12a", "6a", "12p", "6p", "12a").forEach { tick ->
                    Text(
                        text = tick,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StressSummaryPill(
                    label = "Physio Stress",
                    minutes = breakdown.stressMinutes,
                    color = BevelStressRose,
                    modifier = Modifier.weight(1f)
                )
                StressSummaryPill(
                    label = "Movement",
                    minutes = breakdown.movementMinutes,
                    color = BevelSleepCyan,
                    modifier = Modifier.weight(1f)
                )
                StressSummaryPill(
                    label = "Rest / Calm",
                    minutes = breakdown.restMinutes,
                    color = BevelRecoveryEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StressSummaryPill(
    label: String,
    minutes: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = BevelCardInner,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextSecondary,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            val hrs = minutes / 60
            val rem = minutes % 60
            val formatted = if (hrs > 0) "${hrs}h ${rem}m" else "${rem}m"
            Text(
                text = formatted,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun SleepConsistencyCard(
    consistency: SleepConsistencySummary,
    onCardClick: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val alignmentColor = when {
        consistency.circadianAlignmentPercent >= 85 -> BevelRecoveryEmerald
        consistency.circadianAlignmentPercent >= 70 -> BevelStrainAmber
        else -> BevelStressRose
    }
    val dayFmt = remember { DateTimeFormatter.ofPattern("EE") }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier)
            .testTag("sleep_consistency_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BevelCard),
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.NightlightRound,
                        contentDescription = "7-Day Sleep Consistency",
                        tint = BevelSleepIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "7-Day Sleep Consistency",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = alignmentColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${consistency.circadianAlignmentPercent}% Aligned",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = alignmentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (onInfoClick != null) {
                        InfoIconButton(
                            onClick = onInfoClick,
                            contentDescription = "Sleep Consistency Info",
                            testTag = "info_button_sleep_consistency"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 7-day Bedtime -> Wake Window Range Chart (-3h [21:00] to +11h [11:00])
            if (consistency.days.isNotEmpty()) {
                val axisMin = -3f // 21:00
                val axisMax = 11f // 11:00
                val axisSpan = axisMax - axisMin

                for (day in consistency.days) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = day.date.format(dayFmt).take(2),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = TextSecondary,
                            modifier = Modifier.width(28.dp)
                        )
                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(BevelCardInner)
                        ) {
                            if (size.width <= 0f || size.height <= 0f) return@Canvas
                            val startNorm = ((day.bedtimeHourDecimal - axisMin) / axisSpan).coerceIn(0f, 0.95f)
                            val endNorm = ((day.wakeHourDecimal - axisMin) / axisSpan).coerceIn(startNorm + 0.05f, 1f)
                            val x0 = startNorm * size.width
                            val barW = max(8.dp.toPx(), (endNorm - startNorm) * size.width)
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(BevelSleepIndigo, BevelSleepCyan)
                                ),
                                topLeft = Offset(x0, 2.dp.toPx()),
                                size = Size(barW, size.height - 4.dp.toPx()),
                                cornerRadius = CornerRadius(5.dp.toPx())
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${day.totalSleepMinutes / 60}h${String.format(Locale.US, "%02d", day.totalSleepMinutes % 60)}m",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.width(46.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BevelCardInner)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Social Jetlag", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = "±${consistency.socialJetlagMinutes} min",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = alignmentColor
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("7d Sleep Debt", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = "${consistency.cumulativeDebtMinutes}m",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (consistency.cumulativeDebtMinutes > 90) BevelStrainAmber else BevelRecoveryEmerald
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Nap Credit", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = if (consistency.napCreditMinutes > 0) "+${consistency.napCreditMinutes}m" else "0m",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = BevelSleepCyan
                    )
                }
            }
        }
    }
}

@Composable
fun TrainingStatusGaugeCard(
    acwr: CardioLoadAcwrSummary,
    onCardClick: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val statusColor = when (acwr.status) {
        TrainingStatus.DETRAINING -> BevelSleepCyan
        TrainingStatus.MAINTAINING -> BevelRecoveryEmerald
        TrainingStatus.OPTIMAL -> BevelRecoveryEmerald
        TrainingStatus.OVERREACHING -> BevelStressRose
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier)
            .testTag("training_status_gauge_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BevelCard),
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "ACWR Training Status",
                        tint = BevelStrainAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ACWR Training Status",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = acwr.status.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (onInfoClick != null) {
                        InfoIconButton(
                            onClick = onInfoClick,
                            contentDescription = "Cardio Load ACWR Info",
                            testTag = "info_button_acwr"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Semicircular ACWR Gauge (0.5 -> 1.7 ratio across 180 deg)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(
                    modifier = Modifier
                        .width(210.dp)
                        .height(105.dp)
                ) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val strokeW = 14.dp.toPx()
                    val diameter = size.width - strokeW
                    val topLeft = Offset(strokeW * 0.5f, strokeW * 0.5f)
                    val arcSize = Size(diameter, diameter)

                    // 4 zone arcs across 180 deg (-180..0)
                    val segments = listOf(
                        45f to BevelSleepCyan.copy(alpha = 0.5f),      // Detraining
                        45f to BevelRecoveryEmerald.copy(alpha = 0.55f), // Maintaining
                        50f to BevelRecoveryEmerald,                    // Optimal (1.05 - 1.35)
                        40f to BevelStressRose                          // Overreaching
                    )
                    var startAngle = 180f
                    for ((sweep, color) in segments) {
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweep - 2f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        startAngle += sweep
                    }

                    // Needle pointing to current ACWR (mapped from 0.5..1.7)
                    val norm = ((acwr.acwr.toFloat() - 0.5f) / 1.2f).coerceIn(0f, 1f)
                    val angleRad = (PI + norm * PI).toFloat()
                    val cx = size.width * 0.5f
                    val cy = size.width * 0.5f
                    val needleLen = (diameter * 0.42f)
                    val nx = cx + cos(angleRad) * needleLen
                    val ny = cy + sin(angleRad) * needleLen
                    drawLine(
                        color = Color.White,
                        start = Offset(cx, cy),
                        end = Offset(nx, ny),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = statusColor,
                        radius = 5.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.US, "%.2fx", acwr.acwr),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = statusColor
                    )
                    Text(
                        text = "ACUTE : CHRONIC RATIO",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = acwr.status.description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Workout Strain vs Daily NEAT Strain Split
            val totalSplit = max(0.1, acwr.workoutStrainTotal + acwr.neatStrainTotal)
            val workoutFrac = (acwr.workoutStrainTotal / totalSplit).toFloat().coerceIn(0.05f, 0.95f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BevelCardInner)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Workout Strain: ${String.format(Locale.US, "%.1f", acwr.workoutStrainTotal)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = BevelStrainAmber
                    )
                    Text(
                        text = "NEAT / Step Strain: ${String.format(Locale.US, "%.1f", acwr.neatStrainTotal)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = BevelSleepCyan
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(BevelBorder)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(workoutFrac)
                            .background(BevelStrainAmber)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight((1f - workoutFrac).coerceAtLeast(0.05f))
                            .background(BevelSleepCyan)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptionalHealthModulesCard(
    optional: OptionalBiometricsSnapshot,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("optional_health_modules_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BevelCard),
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Sensors,
                    contentDescription = "Extended Health Modules",
                    tint = BevelSleepIndigo,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (optional.hasAnyData) "Extended Biometrics" else "Optional Health Connect Sensors",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (optional.hasAnyData) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    optional.vo2MaxMlKgMin?.let {
                        OptionalMetricChip("VO2 Max", String.format(Locale.US, "%.1f", it))
                    }
                    optional.skinTempDeltaC?.let {
                        OptionalMetricChip("Skin Temp", String.format(Locale.US, "%+.2f°C", it))
                    }
                    optional.weightKg?.let {
                        OptionalMetricChip("Weight", String.format(Locale.US, "%.1f kg", it))
                    }
                    optional.bodyFatPercent?.let {
                        OptionalMetricChip("Body Fat", String.format(Locale.US, "%.1f%%", it))
                    }
                    optional.hydrationLiters?.let {
                        OptionalMetricChip("Hydration", String.format(Locale.US, "%.2f L", it))
                    }
                    optional.nutritionCalories?.let {
                        OptionalMetricChip("Nutrition", "${it.roundToInt()} kcal")
                    }
                }
            } else {
                Text(
                    text = "Ready to auto-unlock VO2 Max, Skin Temperature, Weight, Body Fat, Hydration & Nutrition cards when those optional permissions are enabled in Health Connect.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun OptionalMetricChip(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BevelCardInner,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = BevelRecoveryEmerald,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "$label: $value",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
