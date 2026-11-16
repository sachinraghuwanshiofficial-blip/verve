package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MetricCatalog
import com.example.data.model.MetricTimeframe
import com.example.data.model.MetricType
import com.example.ui.VerveViewModel
import com.example.ui.components.InfoIconButton
import com.example.ui.components.MetricInfoBottomSheet
import com.example.ui.theme.BevelBorder
import com.example.ui.theme.BevelCanvas
import com.example.ui.theme.BevelCard
import com.example.ui.theme.BevelCardInner
import com.example.ui.theme.BevelRecoveryEmerald
import com.example.ui.theme.BevelSleepCyan
import com.example.ui.theme.BevelSleepIndigo
import com.example.ui.theme.BevelStrainAmber
import com.example.ui.theme.BevelStressRose
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun MetricDetailScreen(
    metricType: MetricType,
    viewModel: VerveViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todaySummary by viewModel.todaySummary.collectAsState()
    val recentSummaries by viewModel.recentSummaries.collectAsState()
    val analytics by viewModel.analyticsSnapshot.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()

    var selectedTimeframe by remember(metricType) { mutableStateOf(MetricTimeframe.SEVEN_DAYS) }
    var showInfoSheet by remember { mutableStateOf(false) }

    val summary = todaySummary ?: viewModel.repository.getDefaultTodaySummary()
    val infoContent = remember(metricType, summary, analytics, recentSummaries, userProfile) {
        MetricCatalog.buildInfo(metricType, summary, analytics, recentSummaries, userProfile)
    }
    val seriesData = remember(metricType, selectedTimeframe, summary, analytics, recentSummaries, userProfile) {
        MetricCatalog.buildTimeSeries(metricType, selectedTimeframe, summary, analytics, recentSummaries, userProfile)
    }

    var selectedIndex by remember(seriesData) {
        mutableStateOf(seriesData.points.lastIndex.coerceAtLeast(0))
    }
    val selectedPoint = seriesData.points.getOrNull(selectedIndex)

    val accentColor = when (metricType) {
        MetricType.RECOVERY, MetricType.HRV, MetricType.ENERGY_BANK -> BevelRecoveryEmerald
        MetricType.STRAIN, MetricType.CARDIO_LOAD, MetricType.ACTIVE_CALORIES, MetricType.STEPS, MetricType.ZONE_MINUTES -> BevelStrainAmber
        MetricType.SLEEP_PERFORMANCE, MetricType.SLEEP_CONSISTENCY, MetricType.DISTANCE -> BevelSleepCyan
        MetricType.RESTING_HR, MetricType.STRESS_MOVEMENT -> BevelStressRose
        MetricType.RESP_RATE, MetricType.SPO2 -> BevelSleepIndigo
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(BevelCanvas)
            .testTag("metric_detail_screen"),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Top Header with Back and (i) Info button
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("metric_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = metricType.displayTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                InfoIconButton(
                    onClick = { showInfoSheet = true },
                    contentDescription = "Info about ${metricType.displayTitle}",
                    testTag = "metric_detail_info_button",
                    tint = accentColor
                )
            }
        }

        // 1D | 3D | 7D | 30D Selector Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTimeframe.entries.forEach { tf ->
                    val isSelected = selectedTimeframe == tf
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedTimeframe = tf }
                            .testTag("timeframe_pill_${tf.label}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) accentColor.copy(alpha = 0.2f) else BevelCard,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) accentColor else BevelBorder
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tf.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) accentColor else TextSecondary
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Interactive Scrubbing Chart Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("metric_detail_chart_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BevelCard),
                border = BorderStroke(1.dp, BevelBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    // Tooltip readout banner synced with touch scrub
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = selectedPoint?.timestampLabel ?: "Current Reading",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = selectedPoint?.formattedValue ?: infoContent.currentValueFormatted,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (seriesData.unit.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = seriesData.unit,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BevelCardInner,
                            border = BorderStroke(1.dp, BevelBorder)
                        ) {
                            Text(
                                text = selectedPoint?.deltaVsBaseline ?: seriesData.baselineLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (seriesData.points.size >= 2) {
                        val pts = seriesData.points
                        val dataMin = min(pts.minOf { it.value }, seriesData.baselineMin)
                        val dataMax = max(pts.maxOf { it.value }, seriesData.baselineMax)
                        val pad = max(1.0, (dataMax - dataMin) * 0.15)
                        val yMin = dataMin - pad
                        val yMax = dataMax + pad
                        val ySpan = (yMax - yMin).coerceAtLeast(1.0)

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .pointerInput(pts) {
                                    detectTapGestures { offset ->
                                        if (size.width > 0 && pts.isNotEmpty()) {
                                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            selectedIndex = (ratio * (pts.size - 1)).roundToInt().coerceIn(0, pts.lastIndex)
                                        }
                                    }
                                }
                                .pointerInput(pts) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        if (size.width > 0 && pts.isNotEmpty()) {
                                            val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            selectedIndex = (ratio * (pts.size - 1)).roundToInt().coerceIn(0, pts.lastIndex)
                                        }
                                    }
                                }
                        ) {
                            if (size.width <= 0f || size.height <= 0f) return@Canvas
                            val padTop = 10.dp.toPx()
                            val padBottom = 10.dp.toPx()
                            val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                            fun toY(v: Double): Float {
                                val norm = ((yMax - v) / ySpan).toFloat().coerceIn(0f, 1f)
                                return padTop + norm * usableH
                            }

                            // Shaded Personal Baseline Band
                            val bandTopY = toY(seriesData.baselineMax)
                            val bandBottomY = toY(seriesData.baselineMin)
                            drawRect(
                                color = BevelRecoveryEmerald.copy(alpha = 0.12f),
                                topLeft = Offset(0f, bandTopY),
                                size = Size(size.width, (bandBottomY - bandTopY).coerceAtLeast(4f))
                            )

                            // Baseline upper/lower hairlines
                            drawLine(
                                color = BevelRecoveryEmerald.copy(alpha = 0.35f),
                                start = Offset(0f, bandTopY),
                                end = Offset(size.width, bandTopY),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = BevelRecoveryEmerald.copy(alpha = 0.35f),
                                start = Offset(0f, bandBottomY),
                                end = Offset(size.width, bandBottomY),
                                strokeWidth = 1.dp.toPx()
                            )

                            val coords = pts.mapIndexed { idx, pt ->
                                val x = (idx.toFloat() / max(1, pts.size - 1)) * size.width
                                Offset(x, toY(pt.value))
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
                                    colors = listOf(accentColor.copy(alpha = 0.25f), Color.Transparent)
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = accentColor,
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            )

                            val sel = coords.getOrNull(selectedIndex)
                            if (sel != null) {
                                drawLine(
                                    color = Color.White.copy(alpha = 0.45f),
                                    start = Offset(sel.x, 0f),
                                    end = Offset(sel.x, size.height),
                                    strokeWidth = 1.2.dp.toPx()
                                )
                                drawCircle(
                                    color = accentColor.copy(alpha = 0.28f),
                                    radius = 9.dp.toPx(),
                                    center = sel
                                )
                                drawCircle(
                                    color = accentColor,
                                    radius = 4.5.dp.toPx(),
                                    center = sel
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(pts.first().shortLabel, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                            Text("Shaded: ${seriesData.baselineLabel}", style = MaterialTheme.typography.labelSmall, color = BevelRecoveryEmerald)
                            Text(pts.last().shortLabel, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Current: ${infoContent.currentValueFormatted} • Sync additional days to build multi-day curves.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Summary Statistics Row: Period Average, Min, Max, Trend % vs Previous Period
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("metric_summary_stats_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = BevelCard),
                border = BorderStroke(1.dp, BevelBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatCell("Period Avg", seriesData.periodAvgFormatted, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    StatCell("Min", seriesData.minFormatted, BevelSleepCyan, Modifier.weight(1f))
                    StatCell("Max", seriesData.maxFormatted, accentColor, Modifier.weight(1f))
                    val trendColor = if (seriesData.trendPercent >= 0.0) BevelRecoveryEmerald else BevelStressRose
                    StatCell("Trend", seriesData.trendLabel, trendColor, Modifier.weight(1f))
                }
            }
        }

        // Personal Context & Actionable Advice Card
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = BevelCard),
                border = BorderStroke(1.dp, BevelBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Personal Context & Guidance",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = infoContent.plainEnglishExplanation,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    infoContent.actionableAdvice.forEach { bullet ->
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    if (showInfoSheet) {
        MetricInfoBottomSheet(
            info = infoContent,
            onDismiss = { showInfoSheet = false }
        )
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1
        )
    }
}
