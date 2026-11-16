package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.engine.VerveAnalyticsSnapshot
import com.example.data.model.DailySummary
import com.example.data.model.DashboardTileId
import com.example.data.model.DashboardViewDensity
import com.example.data.model.MetricType
import com.example.data.model.UserProfile
import com.example.ui.theme.BevelBorder
import com.example.ui.theme.BevelCard
import com.example.ui.theme.BevelCardInner
import com.example.ui.theme.BevelRecoveryEmerald
import com.example.ui.theme.BevelSleepCyan
import com.example.ui.theme.BevelSleepIndigo
import com.example.ui.theme.BevelStrainAmber
import com.example.ui.theme.BevelStressRose
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceCard
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.SleepStageAmber
import com.example.ui.theme.SleepStageBlue
import com.example.ui.theme.SleepStageCyan
import com.example.ui.theme.SleepStagePurple
import com.example.ui.theme.StrainContainer
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private data class SmallTilePresentation(
    val valueText: String,
    val unitText: String,
    val subText: String,
    val progressFraction: Float?,
    val sevenDayAvgText: String,
    val benchmarkText: String,
    val deltaLabel: String,
    val isDeltaPositive: Boolean,
    val sparklineValues: List<Float>,
    val accent: Color,
    val icon: ImageVector
)

@Composable
fun SmallMetricTileCard(
    tile: DashboardTileId,
    summary: DailySummary,
    recentSummaries: List<DailySummary>,
    userProfile: UserProfile,
    density: DashboardViewDensity,
    onTileClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val presentation = buildSmallTilePresentation(tile, summary, recentSummaries, userProfile)
    val isExpanded = density == DashboardViewDensity.EXPANDED

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .clickable(onClick = onTileClick)
            .testTag("today_tile_${tile.key}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BevelCard),
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // Header Row: Icon + Wrapping Title + (i) Button (Zero Truncation)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(presentation.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = presentation.icon,
                            contentDescription = tile.title,
                            tint = presentation.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tile.title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                InfoIconButton(
                    onClick = onInfoClick,
                    contentDescription = "${tile.title} Info",
                    testTag = "info_button_tile_${tile.key}"
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Primary KPI Value + Unit
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = presentation.valueText,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (presentation.unitText.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = presentation.unitText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = presentation.accent,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = presentation.subText,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = TextSecondary
            )

            if (presentation.progressFraction != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { presentation.progressFraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = presentation.accent,
                    trackColor = BevelCardInner
                )
            }

            // Expanded View Details: 7d Avg, Benchmark, Delta Pill & 7-Bar Micro-Sparkline
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = BevelCardInner,
                        border = BorderStroke(1.dp, BevelBorder)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "7d Avg ${presentation.sevenDayAvgText}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = TextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = (if (presentation.isDeltaPositive) BevelRecoveryEmerald else BevelStrainAmber).copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = presentation.deltaLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (presentation.isDeltaPositive) BevelRecoveryEmerald else BevelStrainAmber,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Norm: ${presentation.benchmarkText}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TextTertiary
                            )

                            if (presentation.sparklineValues.size >= 2) {
                                Spacer(modifier = Modifier.height(8.dp))
                                MiniSparklineBars(
                                    values = presentation.sparklineValues,
                                    accent = presentation.accent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniSparklineBars(
    values: List<Float>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.isEmpty() || size.width <= 0f || size.height <= 0f) return@Canvas
        val maxVal = max(1f, values.maxOrNull() ?: 1f)
        val count = values.size
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3f)
        values.forEachIndexed { idx, v ->
            val ratio = (v / maxVal).coerceIn(0.12f, 1f)
            val barH = size.height * ratio
            val x = idx * (barWidth + gap)
            val isLast = idx == values.lastIndex
            drawRoundRect(
                color = if (isLast) accent else accent.copy(alpha = 0.42f),
                topLeft = Offset(x, size.height - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
        }
    }
}

private fun buildSmallTilePresentation(
    tile: DashboardTileId,
    summary: DailySummary,
    recentSummaries: List<DailySummary>,
    profile: UserProfile
): SmallTilePresentation {
    val recent7 = recentSummaries.sortedBy { it.date }.takeLast(7).ifEmpty { listOf(summary) }
    val norms = profile.referenceNorms

    return when (tile) {
        DashboardTileId.STEPS -> {
            val avg = recent7.map { it.steps.toDouble() }.average()
            val deltaPct = if (avg > 1.0) (((summary.steps - avg) / avg) * 100.0).roundToInt() else 0
            val sign = if (deltaPct >= 0) "+" else ""
            SmallTilePresentation(
                valueText = "%,d".format(summary.steps),
                unitText = "steps",
                subText = "Goal 10,000 steps",
                progressFraction = summary.steps / 10000f,
                sevenDayAvgText = "%,d".format(avg.roundToInt()),
                benchmarkText = "7,000–12,000 /day",
                deltaLabel = "$sign$deltaPct% vs 7d",
                isDeltaPositive = deltaPct >= 0,
                sparklineValues = recent7.map { it.steps.toFloat() },
                accent = BevelRecoveryEmerald,
                icon = Icons.AutoMirrored.Filled.DirectionsWalk
            )
        }

        DashboardTileId.CAL_BURNED -> {
            val target = profile.dailyActiveCalorieTarget.coerceAtLeast(300)
            val avg = recent7.map { it.activeCalories.toDouble() }.average()
            val deltaPct = if (avg > 1.0) (((summary.activeCalories - avg) / avg) * 100.0).roundToInt() else 0
            val sign = if (deltaPct >= 0) "+" else ""
            SmallTilePresentation(
                valueText = "%,d".format(summary.activeCalories),
                unitText = "kcal",
                subText = "Target $target • Total ${summary.totalCalories} kcal",
                progressFraction = summary.activeCalories.toFloat() / target.toFloat(),
                sevenDayAvgText = "%,d kcal".format(avg.roundToInt()),
                benchmarkText = "$target kcal (${profile.bmrKcal} BMR)",
                deltaLabel = "$sign$deltaPct% vs 7d",
                isDeltaPositive = summary.activeCalories >= (target * 0.75),
                sparklineValues = recent7.map { it.activeCalories.toFloat() },
                accent = StrainOrange,
                icon = Icons.Default.LocalFireDepartment
            )
        }

        DashboardTileId.DISTANCE -> {
            val avg = recent7.map { it.distanceKm }.average()
            val deltaPct = if (avg > 0.1) (((summary.distanceKm - avg) / avg) * 100.0).roundToInt() else 0
            val sign = if (deltaPct >= 0) "+" else ""
            SmallTilePresentation(
                valueText = String.format(Locale.US, "%.2f", summary.distanceKm),
                unitText = "km",
                subText = "Daily locomotion",
                progressFraction = (summary.distanceKm / 8.0).toFloat(),
                sevenDayAvgText = "${String.format(Locale.US, "%.2f", avg)} km",
                benchmarkText = "5.0–12.0 km/day",
                deltaLabel = "$sign$deltaPct% vs 7d",
                isDeltaPositive = deltaPct >= 0,
                sparklineValues = recent7.map { it.distanceKm.toFloat() },
                accent = BevelSleepCyan,
                icon = Icons.Default.Route
            )
        }

        DashboardTileId.ZONE_MINUTES -> {
            val modMins = summary.zone2Minutes + summary.zone3Minutes
            val vigMins = summary.zone4Minutes + summary.zone5Minutes
            val totalZone = if (summary.activeMinutes > 0) summary.activeMinutes else (modMins + vigMins)
            val avg = recent7.map { it.activeMinutes.toDouble() }.average()
            val delta = (totalZone - avg).roundToInt()
            val sign = if (delta >= 0) "+" else ""
            SmallTilePresentation(
                valueText = "$totalZone",
                unitText = "min",
                subText = "Z2–3 ${modMins}m • Z4–5 ${vigMins}m",
                progressFraction = totalZone / 45f,
                sevenDayAvgText = "${avg.roundToInt()} min",
                benchmarkText = "22–60 min/day",
                deltaLabel = "$sign${delta}m vs 7d",
                isDeltaPositive = totalZone >= 22,
                sparklineValues = recent7.map { it.activeMinutes.toFloat() },
                accent = BevelStrainAmber,
                icon = Icons.Default.Timer
            )
        }

        DashboardTileId.VITALS_HRV -> {
            val avg = recent7.map { it.hrvRmssd }.filter { it > 0 }.ifEmpty { listOf(summary.hrvRmssd) }.average()
            val diff = (summary.hrvRmssd - avg).roundToInt()
            val sign = if (diff >= 0) "+" else ""
            SmallTilePresentation(
                valueText = String.format(Locale.US, "%.0f", summary.hrvRmssd),
                unitText = "ms",
                subText = "RHR ${summary.restingHeartRate} bpm • Parasympathetic",
                progressFraction = null,
                sevenDayAvgText = "${String.format(Locale.US, "%.1f", avg)} ms",
                benchmarkText = "${norms.hrvMinMs.toInt()}–${norms.hrvMaxMs.toInt()} ms",
                deltaLabel = "$sign${diff}ms vs 7d",
                isDeltaPositive = summary.hrvRmssd >= norms.hrvMinMs,
                sparklineValues = recent7.map { it.hrvRmssd.toFloat() },
                accent = BevelRecoveryEmerald,
                icon = Icons.Default.MonitorHeart
            )
        }

        DashboardTileId.RESTING_HR -> {
            val avg = recent7.map { it.restingHeartRate.toDouble() }.filter { it > 0 }.ifEmpty { listOf(summary.restingHeartRate.toDouble()) }.average()
            val diff = (summary.restingHeartRate - avg).roundToInt()
            val sign = if (diff >= 0) "+" else ""
            SmallTilePresentation(
                valueText = "${summary.restingHeartRate}",
                unitText = "bpm",
                subText = "Overnight resting pulse",
                progressFraction = null,
                sevenDayAvgText = "${avg.roundToInt()} bpm",
                benchmarkText = "${norms.rhrMinBpm}–${norms.rhrMaxBpm} bpm",
                deltaLabel = "$sign$diff bpm",
                isDeltaPositive = summary.restingHeartRate <= norms.rhrMaxBpm,
                sparklineValues = recent7.map { it.restingHeartRate.toFloat() },
                accent = BevelStressRose,
                icon = Icons.Default.Favorite
            )
        }

        DashboardTileId.RESP_RATE -> {
            val cur = if (summary.respiratoryRate > 0.0) summary.respiratoryRate else 14.6
            val avg = recent7.map { it.respiratoryRate }.filter { it > 0.0 }.ifEmpty { listOf(cur) }.average()
            val diff = cur - avg
            val sign = if (diff >= 0) "+" else ""
            SmallTilePresentation(
                valueText = String.format(Locale.US, "%.1f", cur),
                unitText = "brpm",
                subText = "Overnight breathing cadence",
                progressFraction = null,
                sevenDayAvgText = "${String.format(Locale.US, "%.1f", avg)} brpm",
                benchmarkText = "${norms.respiratoryMinBrpm.toInt()}–${norms.respiratoryMaxBrpm.toInt()} brpm",
                deltaLabel = "$sign${String.format(Locale.US, "%.1f", diff)}",
                isDeltaPositive = cur in norms.respiratoryMinBrpm..norms.respiratoryMaxBrpm,
                sparklineValues = recent7.map { (if (it.respiratoryRate > 0.0) it.respiratoryRate else cur).toFloat() },
                accent = BevelSleepIndigo,
                icon = Icons.Default.Air
            )
        }

        DashboardTileId.SPO2 -> {
            val cur = if (summary.spo2 > 0.0) summary.spo2 else 98.0
            val avg = recent7.map { it.spo2 }.filter { it > 0.0 }.ifEmpty { listOf(cur) }.average()
            SmallTilePresentation(
                valueText = String.format(Locale.US, "%.0f", cur),
                unitText = "%",
                subText = "Blood oxygen saturation",
                progressFraction = (cur / 100.0).toFloat(),
                sevenDayAvgText = "${String.format(Locale.US, "%.1f", avg)}%",
                benchmarkText = "95%–100%",
                deltaLabel = if (cur >= 95.0) "Optimal" else "Monitor",
                isDeltaPositive = cur >= 95.0,
                sparklineValues = recent7.map { (if (it.spo2 > 0.0) it.spo2 else cur).toFloat() },
                accent = BevelSleepCyan,
                icon = Icons.Default.Sensors
            )
        }

        else -> SmallTilePresentation(
            valueText = "%,d".format(summary.steps),
            unitText = "steps",
            subText = "Daily metric",
            progressFraction = null,
            sevenDayAvgText = "--",
            benchmarkText = "--",
            deltaLabel = "Optimal",
            isDeltaPositive = true,
            sparklineValues = emptyList(),
            accent = BevelSleepCyan,
            icon = Icons.Default.Bolt
        )
    }
}

@Composable
fun WeeklyCardioLoadTileCard(
    summary: DailySummary,
    analytics: VerveAnalyticsSnapshot,
    density: DashboardViewDensity,
    onTileClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isExpanded = density == DashboardViewDensity.EXPANDED
    val loadStatus = when {
        summary.cardioLoad < summary.targetCardioLoadMin -> "Recovering"
        summary.cardioLoad <= summary.targetCardioLoadMax -> "Productive"
        else -> "Overreaching"
    }
    val statusColor = when {
        summary.cardioLoad < summary.targetCardioLoadMin -> SleepCyan
        summary.cardioLoad <= summary.targetCardioLoadMax -> RecoveryGreen
        else -> StrainRed
    }
    val maxCeiling = max(summary.targetCardioLoadMax, summary.cardioLoad).coerceAtLeast(100.0).toFloat()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .clickable(onClick = onTileClick)
            .testTag("today_tile_weekly_cardio_load"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
        border = BorderStroke(1.dp, DarkBorder)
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
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "Weekly Cardio Load",
                        tint = StrainOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Weekly Cardio Load",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = loadStatus,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    InfoIconButton(
                        onClick = onInfoClick,
                        contentDescription = "Weekly Cardio Load Info",
                        testTag = "info_button_tile_weekly_cardio_load"
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SingleRingGauge(
                    score = summary.cardioLoad.toFloat(),
                    maxScore = maxCeiling,
                    scoreText = String.format(Locale.US, "%.1f", summary.cardioLoad),
                    subText = "TRIMP LOAD",
                    color = StrainOrange,
                    trackColor = StrainContainer.copy(alpha = 0.5f),
                    size = 104.dp,
                    strokeWidth = 10.dp
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TileStatPair(
                            label = "7d Acute",
                            value = String.format(Locale.US, "%.1f", summary.acuteCardioLoad),
                            modifier = Modifier.weight(1f)
                        )
                        TileStatPair(
                            label = "28d Chronic",
                            value = String.format(Locale.US, "%.1f", summary.chronicCardioLoad),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TileStatPair(
                            label = "Target Window",
                            value = "${summary.targetCardioLoadMin.toInt()}–${summary.targetCardioLoadMax.toInt()}",
                            valueColor = StrainOrange,
                            modifier = Modifier.weight(1f)
                        )
                        TileStatPair(
                            label = "Daily Strain",
                            value = "${summary.strainScore} / 21",
                            valueColor = BevelStrainAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                ) {
                    val acwr = analytics.cardioAcwr
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = DarkSurfaceElevated,
                        border = BorderStroke(1.dp, DarkBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TileStatPair(
                                label = "ACWR Ratio",
                                value = "${String.format(Locale.US, "%.2fx", acwr.acwr)} • ${acwr.status.label}",
                                valueColor = statusColor,
                                modifier = Modifier.weight(1.2f)
                            )
                            TileStatPair(
                                label = "Workout / NEAT",
                                value = "${acwr.workoutStrainTotal} / ${acwr.neatStrainTotal}",
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepSummaryHeroTileCard(
    summary: DailySummary,
    density: DashboardViewDensity,
    onTileClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isExpanded = density == DashboardViewDensity.EXPANDED
    val hrs = summary.totalSleepMinutes / 60
    val mins = summary.totalSleepMinutes % 60
    val needHrs = summary.sleepNeedMinutes / 60
    val needMins = summary.sleepNeedMinutes % 60
    val stageSum = max(1, summary.deepSleepMinutes + summary.remSleepMinutes + summary.lightSleepMinutes + summary.awakeMinutes)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .clickable(onClick = onTileClick)
            .testTag("today_tile_sleep_summary"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
        border = BorderStroke(1.dp, DarkBorder)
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
                        imageVector = Icons.Default.NightlightRound,
                        contentDescription = "Sleep Summary",
                        tint = SleepStageCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sleep Summary",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SleepStageCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SleepStageCyan.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${summary.sleepScore}% Score",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SleepStageCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    InfoIconButton(
                        onClick = onInfoClick,
                        contentDescription = "Sleep Summary Info",
                        testTag = "info_button_tile_sleep_summary"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = if (summary.totalSleepMinutes > 0) "${hrs}h ${mins}m" else "No sleep synced",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "vs ${needHrs}h ${needMins}m Sleep Need • ${summary.sleepEfficiencyPercent}% Efficiency",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Multi-segment Sleep Stages Proportional Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(BevelCardInner)
            ) {
                if (summary.deepSleepMinutes > 0) {
                    Box(
                        modifier = Modifier
                            .weight(summary.deepSleepMinutes.toFloat() / stageSum)
                            .fillMaxHeight()
                            .background(SleepStageBlue)
                    )
                }
                if (summary.remSleepMinutes > 0) {
                    Box(
                        modifier = Modifier
                            .weight(summary.remSleepMinutes.toFloat() / stageSum)
                            .fillMaxHeight()
                            .background(SleepStagePurple)
                    )
                }
                if (summary.lightSleepMinutes > 0) {
                    Box(
                        modifier = Modifier
                            .weight(summary.lightSleepMinutes.toFloat() / stageSum)
                            .fillMaxHeight()
                            .background(SleepStageCyan)
                    )
                }
                if (summary.awakeMinutes > 0) {
                    Box(
                        modifier = Modifier
                            .weight(summary.awakeMinutes.toFloat() / stageSum)
                            .fillMaxHeight()
                            .background(SleepStageAmber)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StageLegendItem("Deep", summary.deepSleepMinutes, SleepStageBlue)
                StageLegendItem("REM", summary.remSleepMinutes, SleepStagePurple)
                StageLegendItem("Light", summary.lightSleepMinutes, SleepStageCyan)
                StageLegendItem("Awake", summary.awakeMinutes, SleepStageAmber)
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    val timeFmt = DateTimeFormatter.ofPattern("h:mm a").withZone(ZoneId.systemDefault())
                    val windowText = if (summary.sleepStartTimeMillis > 0 && summary.sleepEndTimeMillis > 0) {
                        "${timeFmt.format(Instant.ofEpochMilli(summary.sleepStartTimeMillis))} – ${timeFmt.format(Instant.ofEpochMilli(summary.sleepEndTimeMillis))}"
                    } else {
                        "Overnight session"
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = DarkSurfaceElevated,
                        border = BorderStroke(1.dp, DarkBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TileStatPair(label = "Sleep Window", value = windowText, modifier = Modifier.weight(1.2f))
                            TileStatPair(
                                label = "HR Dip",
                                value = "${String.format(Locale.US, "%.1f", summary.overnightHrDipPercent)}%",
                                valueColor = BevelRecoveryEmerald,
                                modifier = Modifier.weight(0.7f)
                            )
                            TileStatPair(
                                label = "Sleep Debt",
                                value = "${summary.sleepDebtMinutes}m",
                                valueColor = if (summary.sleepDebtMinutes > 30) BevelStrainAmber else SleepStageCyan,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SleepConsistencyTileCard(
    analytics: VerveAnalyticsSnapshot,
    density: DashboardViewDensity,
    onTileClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val consistency = analytics.sleepConsistency
    val isExpanded = density == DashboardViewDensity.EXPANDED
    val statusColor = if (consistency.circadianAlignmentPercent >= 75) BevelRecoveryEmerald else BevelStrainAmber

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .clickable(onClick = onTileClick)
            .testTag("today_tile_sleep_consistency"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
        border = BorderStroke(1.dp, DarkBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Bedtime,
                        contentDescription = "Sleep Consistency",
                        tint = BevelSleepIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sleep Consistency",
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
                            text = "${consistency.circadianAlignmentPercent}% Aligned",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    InfoIconButton(
                        onClick = onInfoClick,
                        contentDescription = "Sleep Consistency Info",
                        testTag = "info_button_tile_sleep_consistency"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TileStatPair(
                    label = "Social Jetlag",
                    value = "±${consistency.socialJetlagMinutes} min",
                    modifier = Modifier.weight(1f)
                )
                TileStatPair(
                    label = "7d Sleep Debt",
                    value = "${consistency.cumulativeDebtMinutes} min",
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(visible = isExpanded && consistency.days.isNotEmpty()) {
                val dayFmt = remember { DateTimeFormatter.ofPattern("EE", Locale.US) }
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        consistency.days.takeLast(7).forEach { day ->
                            val metGoal = (day.totalSleepMinutes + day.napMinutes) >= 420
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (metGoal) BevelSleepCyan else BevelStrainAmber)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = day.date.format(dayFmt).take(2),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = TextTertiary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TileStatPair(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextTertiary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
    }
}

@Composable
private fun StageLegendItem(
    label: String,
    minutes: Int,
    color: Color
) {
    val h = minutes / 60
    val m = minutes % 60
    val formatted = if (h > 0) "${h}h ${m}m" else "${m}m"
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "$label $formatted",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = TextSecondary
        )
    }
}
