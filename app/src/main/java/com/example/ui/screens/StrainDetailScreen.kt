package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HeartRateZoneDistribution
import com.example.data.model.MetricType
import com.example.data.model.WorkoutSession
import com.example.ui.VerveViewModel
import com.example.ui.components.InfoIconButton
import com.example.ui.components.MetricInfoBottomSheet
import com.example.ui.components.SingleRingGauge
import com.example.ui.components.TrainingStatusGaugeCard
import com.example.ui.components.ZoneBarChart
import com.example.ui.theme.BevelBorder
import com.example.ui.theme.BevelCanvas
import com.example.ui.theme.BevelCard
import com.example.ui.theme.BevelCardInner
import com.example.ui.theme.BevelRecoveryEmerald
import com.example.ui.theme.BevelSleepCyan
import com.example.ui.theme.BevelStrainAmber
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceCard
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.StrainContainer
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.util.Locale

private enum class CardioFilter(val label: String, val tagSuffix: String) {
    OVERVIEW("Overview", "overview"),
    WORKOUTS("Workouts", "workouts"),
    HR_ZONES("HR Zones", "hr_zones"),
    ACTIVITY("Activity", "activity")
}

@Composable
fun StrainDetailScreen(
    viewModel: VerveViewModel,
    onNavigateBack: () -> Unit,
    onOpenAiCoach: (String) -> Unit,
    onStartActivity: () -> Unit = {},
    onOpenMetricDetail: (MetricType) -> Unit = {},
    onOpenWorkoutSummary: (WorkoutSession) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val todaySummary by viewModel.todaySummary.collectAsState()
    val workouts by viewModel.todayWorkouts.collectAsState()
    val analytics by viewModel.analyticsSnapshot.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    var expandedWorkoutId by remember { mutableStateOf<String?>(null) }
    var selectedFilter by remember { mutableStateOf(CardioFilter.OVERVIEW) }
    var activeInfoMetric by remember { mutableStateOf<MetricType?>(null) }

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
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Cardio",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Strain • Max HR ${userProfile.estimatedMaxHeartRate} bpm",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Sub-filter Chips (Overview | Workouts | HR Zones | Activity)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CardioFilter.entries.forEach { filter ->
                    val isSelected = selectedFilter == filter
                    Surface(
                        onClick = { selectedFilter = filter },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("cardio_filter_${filter.tagSuffix}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) BevelStrainAmber.copy(alpha = 0.2f) else BevelCard,
                        border = BorderStroke(1.dp, if (isSelected) BevelStrainAmber else BevelBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) BevelStrainAmber else TextSecondary
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        val summary = todaySummary
        if (summary != null) {
            // OVERVIEW: Hero Strain Card + ACWR + Cardio Load Balance
            if (selectedFilter == CardioFilter.OVERVIEW) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable { onOpenMetricDetail(MetricType.STRAIN) }
                            .testTag("strain_hero_card"),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                        border = BorderStroke(1.dp, DarkBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Daily Cardiovascular Strain",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = TextSecondary
                                )
                                InfoIconButton(
                                    onClick = { activeInfoMetric = MetricType.STRAIN },
                                    contentDescription = "Strain Info",
                                    testTag = "info_button_strain_hero"
                                )
                            }

                            SingleRingGauge(
                                score = summary.strainScore.toFloat(),
                                maxScore = 21f,
                                scoreText = String.format(Locale.US, "%.1f", summary.strainScore),
                                subText = "OF 21.0 STRAIN",
                                color = StrainOrange,
                                trackColor = StrainContainer.copy(alpha = 0.5f),
                                size = 145.dp,
                                strokeWidth = 13.dp
                            )

                            Spacer(modifier = Modifier.height(18.dp))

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
                        onCardClick = { onOpenMetricDetail(MetricType.CARDIO_LOAD) },
                        onInfoClick = { activeInfoMetric = MetricType.CARDIO_LOAD },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Cardio Load Balance Card (OVERVIEW + ACTIVITY)
            if (selectedFilter == CardioFilter.OVERVIEW || selectedFilter == CardioFilter.ACTIVITY) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable { onOpenMetricDetail(MetricType.CARDIO_LOAD) }
                            .testTag("cardio_load_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                        border = BorderStroke(1.dp, DarkBorder)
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
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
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

                                Row(verticalAlignment = Alignment.CenterVertically) {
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
                                    InfoIconButton(
                                        onClick = { activeInfoMetric = MetricType.CARDIO_LOAD },
                                        contentDescription = "Cardio Load Info",
                                        testTag = "info_button_cardio_load"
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
                                    .height(48.dp)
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

                // Activity Metrics 2x2 Clickable Grid (Steps, Distance, Active Cal, Cardio Load)
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = "DAILY ACTIVITY OUTPUT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            ),
                            color = TextSecondary,
                            modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ActivityTileCard(
                                label = "Steps",
                                value = "%,d".format(summary.steps),
                                subtitle = "Target 7k–12k",
                                icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                                accent = BevelRecoveryEmerald,
                                onClick = { onOpenMetricDetail(MetricType.STEPS) },
                                onInfoClick = { activeInfoMetric = MetricType.STEPS },
                                tagPrefix = "steps",
                                modifier = Modifier.weight(1f)
                            )
                            ActivityTileCard(
                                label = "Distance",
                                value = "${String.format(Locale.US, "%.2f", summary.distanceKm)} km",
                                subtitle = "Daily locomotion",
                                icon = Icons.Default.Route,
                                accent = BevelSleepCyan,
                                onClick = { onOpenMetricDetail(MetricType.DISTANCE) },
                                onInfoClick = { activeInfoMetric = MetricType.DISTANCE },
                                tagPrefix = "distance",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ActivityTileCard(
                                label = "Active Cal",
                                value = "%,d kcal".format(summary.activeCalories),
                                subtitle = "Target ${userProfile.dailyActiveCalorieTarget} kcal",
                                icon = Icons.Default.LocalFireDepartment,
                                accent = BevelStrainAmber,
                                onClick = { onOpenMetricDetail(MetricType.ACTIVE_CALORIES) },
                                onInfoClick = { activeInfoMetric = MetricType.ACTIVE_CALORIES },
                                tagPrefix = "active_calories",
                                modifier = Modifier.weight(1f)
                            )
                            ActivityTileCard(
                                label = "Cardio Load",
                                value = String.format(Locale.US, "%.1f", summary.cardioLoad),
                                subtitle = "Total ${summary.totalCalories} kcal",
                                icon = Icons.Default.Bolt,
                                accent = StrainOrange,
                                onClick = { onOpenMetricDetail(MetricType.CARDIO_LOAD) },
                                onInfoClick = { activeInfoMetric = MetricType.CARDIO_LOAD },
                                tagPrefix = "cardio_load",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Heart Rate Zones Chart (OVERVIEW + HR_ZONES)
            if (selectedFilter == CardioFilter.OVERVIEW || selectedFilter == CardioFilter.HR_ZONES) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("hr_zones_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                        border = BorderStroke(1.dp, DarkBorder)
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
                                InfoIconButton(
                                    onClick = { activeInfoMetric = MetricType.STRAIN },
                                    contentDescription = "HR Zones Strain Info",
                                    testTag = "info_button_hr_zones"
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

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

                            Spacer(modifier = Modifier.height(14.dp))

                            // Personalized Zone Thresholds from Tanaka Max HR
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BevelCardInner)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "YOUR PERSONALIZED HR ZONES (MAX ${userProfile.estimatedMaxHeartRate} BPM)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = TextTertiary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                userProfile.hrZoneBounds.forEach { z ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(z.name, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        Text(
                                            text = "${z.minBpm}–${z.maxBpm} bpm",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Workouts List (OVERVIEW + WORKOUTS)
            if (selectedFilter == CardioFilter.OVERVIEW || selectedFilter == CardioFilter.WORKOUTS) {
                if (selectedFilter == CardioFilter.WORKOUTS) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Button(
                                onClick = onStartActivity,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("workouts_start_activity_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StrainOrange)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Start Activity", tint = Color.Black)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start Live Workout (Run, Walk, Cycle)", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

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
                            border = BorderStroke(1.dp, DarkBorder)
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
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedButton(
                                        onClick = { onOpenWorkoutSummary(workout) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("view_workout_summary_${workout.id}"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, StrainOrange.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "View Full Summary & Splits",
                                            color = StrainOrange,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Science Explanation (OVERVIEW + HR_ZONES)
            if (selectedFilter == CardioFilter.OVERVIEW || selectedFilter == CardioFilter.HR_ZONES) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                        border = BorderStroke(1.dp, DarkBorder)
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
                                text = "Verve calculates cardiovascular strain using Banister's TRIMP (Training Impulse) formula, weighting heart rate duration against your Heart Rate Reserve and personalized Max HR (${userProfile.estimatedMaxHeartRate} bpm). Sparse background gaps are capped at 5 minutes and isolated non-workout sensor spikes are filtered out.",
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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

    activeInfoMetric?.let { metricType ->
        MetricInfoBottomSheet(
            info = viewModel.buildMetricInfo(metricType),
            onDismiss = { activeInfoMetric = null },
            onOpenTrendDetail = { onOpenMetricDetail(metricType) }
        )
    }
}

@Composable
private fun ActivityTileCard(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    onInfoClick: () -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.testTag("activity_tile_$tagPrefix"),
        shape = RoundedCornerShape(16.dp),
        color = BevelCard,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
                InfoIconButton(
                    onClick = onInfoClick,
                    contentDescription = "$label Info",
                    testTag = "info_button_$tagPrefix",
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextTertiary,
                maxLines = 1
            )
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
