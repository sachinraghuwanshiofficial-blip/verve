package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HeartRateZoneDistribution
import com.example.ui.VerveViewModel
import com.example.ui.components.SingleRingGauge
import com.example.ui.components.TrainingStatusGaugeCard
import com.example.ui.components.ZoneBarChart
import com.example.ui.theme.BevelCanvas
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceCard
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.StrainContainer
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.YellowModerate
import java.util.Locale

@Composable
fun StrainDetailScreen(
    viewModel: VerveViewModel,
    onNavigateBack: () -> Unit,
    onOpenAiCoach: (String) -> Unit,
    onStartActivity: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val todaySummary by viewModel.todaySummary.collectAsState()
    val workouts by viewModel.todayWorkouts.collectAsState()
    val analytics by viewModel.analyticsSnapshot.collectAsState()
    var expandedWorkoutId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(BevelCanvas)
            .testTag("strain_detail_screen"),
        contentPadding = PaddingValues(bottom = 90.dp)
    ) {
        // App Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Strain & Workouts",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        val summary = todaySummary
        if (summary != null) {
            // Hero Strain Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SingleRingGauge(
                            score = summary.strainScore.toFloat(),
                            maxScore = 21f,
                            scoreText = String.format("%.1f", summary.strainScore),
                            subText = "OF 21.0 STRAIN",
                            color = StrainOrange,
                            trackColor = StrainContainer.copy(alpha = 0.5f),
                            size = 145.dp,
                            strokeWidth = 13.dp
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Target Strain Progress Box
                        val safeTargetMax = if (summary.targetStrainMax <= 0.0 || summary.targetStrainMax.isNaN()) 14.0f else summary.targetStrainMax.toFloat()
                        val rawProgress = summary.strainScore.toFloat() / safeTargetMax
                        val progress = if (rawProgress.isNaN() || rawProgress < 0f) 0f else rawProgress.coerceIn(0f, 1f)
                        Column(
                            modifier = Modifier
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
                                    text = "Target Strain Range",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${summary.targetStrainMin} - ${summary.targetStrainMax}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = StrainOrange
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = StrainOrange,
                                trackColor = DarkBorder
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            val statusText = when {
                                summary.strainScore < summary.targetStrainMin -> "Below Target • You can push harder if feeling strong"
                                summary.strainScore <= summary.targetStrainMax -> "Optimal Zone • Reached your recommended training load"
                                else -> "Overreaching • Exceeded target load; prioritize rest"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ACWR Training Status Gauge & Workout vs NEAT Split
            item {
                Spacer(modifier = Modifier.height(16.dp))
                TrainingStatusGaugeCard(
                    acwr = analytics.cardioAcwr,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Cardio Load & Distance / Calories Summary Card
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("cardio_load_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "Cardio Load",
                                    tint = StrainOrange,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Cardio Load Balance",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(statusColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = loadStatus,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = statusColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(DarkSurfaceElevated)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricColumn(
                                label = "Today's Load",
                                value = String.format(Locale.US, "%.1f", summary.cardioLoad)
                            )
                            MetricColumn(
                                label = "7d Acute",
                                value = String.format(Locale.US, "%.1f", summary.acuteCardioLoad)
                            )
                            MetricColumn(
                                label = "28d Chronic",
                                value = String.format(Locale.US, "%.1f", summary.chronicCardioLoad)
                            )
                            MetricColumn(
                                label = "Target",
                                value = "${summary.targetCardioLoadMin.toInt()}-${summary.targetCardioLoadMax.toInt()}"
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DarkSurfaceElevated)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Route,
                                    contentDescription = "Distance",
                                    tint = SleepCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Distance",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.2f km", summary.distanceKm),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DarkSurfaceElevated)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = "Calories",
                                    tint = StrainOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Active / Total",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${summary.activeCalories} / ${summary.totalCalories} kcal",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (summary.dataSourceNote.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Source: ${summary.dataSourceNote}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = onStartActivity,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("strain_start_activity_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StrainOrange)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Start Activity",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Start Live Workout (Run, Walk, Cycle)",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Heart Rate Zones Chart
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "HR Zones",
                                tint = StrainOrange,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Heart Rate Zone Distribution",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Real HR zone minutes from today's synced Health Connect data or workouts
                        val realZones = workouts.firstOrNull()?.zoneDistribution ?: HeartRateZoneDistribution(
                            restMinutes = summary.zoneRestMinutes,
                            zone1Minutes = summary.zone1Minutes,
                            zone2Minutes = summary.zone2Minutes,
                            zone3Minutes = summary.zone3Minutes,
                            zone4Minutes = summary.zone4Minutes,
                            zone5Minutes = summary.zone5Minutes
                        )
                        val totalZoneMins = realZones.zone1Minutes + realZones.zone2Minutes +
                            realZones.zone3Minutes + realZones.zone4Minutes + realZones.zone5Minutes
                        if (totalZoneMins > 0 || realZones.restMinutes > 0) {
                            ZoneBarChart(zones = realZones)
                        } else {
                            Text(
                                text = "No heart rate zone minutes recorded in Health Connect for today yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Workouts List
            item {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "WORKOUT HISTORY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }

            if (workouts.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard)
                    ) {
                        Text(
                            text = "No recorded workouts today. Strain was accumulated through daily activity and steps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(workouts, key = { it.id }) { workout ->
                    val isExpanded = expandedWorkoutId == workout.id || workouts.size == 1
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clickable {
                                expandedWorkoutId = if (expandedWorkoutId == workout.id) null else workout.id
                            }
                            .testTag("workout_history_card_${workout.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(StrainOrange.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                                            contentDescription = workout.title,
                                            tint = StrainOrange,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = workout.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val distLabel = if (workout.distanceKm > 0.0) {
                                            String.format(Locale.US, " • %.2f km", workout.distanceKm)
                                        } else {
                                            ""
                                        }
                                        Text(
                                            text = "${workout.exerciseType} • ${workout.durationMinutes} min$distLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(StrainOrange.copy(alpha = 0.15f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "Strain ${workout.strainScore}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = StrainOrange
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MetricColumn(label = "Avg / Peak HR", value = "${workout.avgHeartRate} / ${workout.maxHeartRate}")
                                if (workout.distanceKm > 0.0) {
                                    MetricColumn(label = "Distance", value = String.format(Locale.US, "%.2f km", workout.distanceKm))
                                    val pace = workout.avgPaceMinPerKm
                                    if (pace != null && pace in 1.0..60.0) {
                                        val totSec = (pace * 60.0).toInt()
                                        MetricColumn(
                                            label = "Pace",
                                            value = String.format(Locale.US, "%d:%02d /km", totSec / 60, totSec % 60)
                                        )
                                    } else {
                                        MetricColumn(label = "TRIMP", value = String.format(Locale.US, "%.1f", workout.trimp))
                                    }
                                } else {
                                    MetricColumn(label = "TRIMP", value = String.format(Locale.US, "%.1f", workout.trimp))
                                }
                                MetricColumn(label = "Calories", value = "${workout.caloriesBurned} kcal")
                            }

                            if (isExpanded) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Workout HR Zones (1–5)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = StrainOrange
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                ZoneBarChart(zones = workout.zoneDistribution)
                            }
                        }
                    }
                }
            }

            // Science Explanation
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "How it works",
                                tint = StrainOrange,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "How Strain is Calculated",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Verve calculates cardiovascular strain using Banister's TRIMP (Training Impulse) formula, measuring time spent in each heart rate zone relative to your personal Heart Rate Reserve (HRR).\n\nBecause physiological stress accumulates non-linearly with blood lactate, high-intensity minutes contribute exponentially more to your score than low-intensity minutes. The total TRIMP is asymptotically scaled on a 0 to 21 logarithmic curve.",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Ask Coach Button
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF8B5CF6).copy(alpha = 0.15f))
                        .clickable { onOpenAiCoach("How should I balance my strain of ${summary.strainScore} with my target today?") }
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Ask Coach",
                            tint = Color(0xFFA78BFA)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Ask AI: Should I push for more strain today?",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFA78BFA)
                        )
                    }
                }
            }
        } else {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = StrainOrange)
                }
            }
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
