package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.example.data.model.RecoveryState
import com.example.ui.VerveViewModel
import com.example.ui.components.ConcentricRingsIndicator
import com.example.ui.components.EnergyBankChartCard
import com.example.ui.components.HealthMonitorGridCard
import com.example.ui.components.MetricCard
import com.example.ui.components.OptionalHealthModulesCard
import com.example.ui.components.StressMovementTimelineCard
import com.example.ui.navigation.Screen
import com.example.ui.theme.BevelCanvas
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceCard
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.YellowModerate
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(
    viewModel: VerveViewModel,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todaySummary by viewModel.todaySummary.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val workouts by viewModel.todayWorkouts.collectAsState()
    val hasPermissions by viewModel.hasPermissions.collectAsState()
    val syncSummary by viewModel.syncSummary.collectAsState()
    val activeWorkout by viewModel.activeWorkoutState.collectAsState()
    val analytics by viewModel.analyticsSnapshot.collectAsState()

    var showUnavailableDialog by remember { mutableStateOf(false) }
    var showManualEntryDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        viewModel.onPermissionsResult(granted.isNotEmpty())
    }

    val handleConnectClick = {
        try {
            if (viewModel.repository.healthConnectManager.isHealthConnectAvailable()) {
                permissionLauncher.launch(viewModel.repository.healthConnectManager.permissions)
            } else {
                showUnavailableDialog = true
            }
        } catch (e: Throwable) {
            showUnavailableDialog = true
        }
    }

    val rotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isSyncing) 360f else 0f,
        animationSpec = if (isSyncing) {
            infiniteRepeatable(animation = tween(1000, easing = LinearEasing))
        } else {
            tween(0)
        },
        label = "rotation"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(BevelCanvas)
            .testTag("today_screen"),
        contentPadding = PaddingValues(bottom = 90.dp)
    ) {
        // 1. Top Bar & Date Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    val dateFormatted = todaySummary?.date?.format(DateTimeFormatter.ofPattern("EEEE, MMM d")) ?: "Today"
                    Text(
                        text = dateFormatted.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Verve Daily",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showManualEntryDialog = true },
                        modifier = Modifier.testTag("manual_entry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Log Wearable Stats",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.refreshData()
                            Toast.makeText(context, "Checking Health Connect for fresh data...", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync Data",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = if (isSyncing) Modifier.rotate(rotation) else Modifier
                        )
                    }
                    IconButton(
                        onClick = { onNavigate(Screen.Settings) },
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 1b. Live Data Status Chip
        item {
            val isLive = todaySummary?.isLiveHealthConnect == true
            val isConnected = isLive || hasPermissions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isConnected) RecoveryGreen.copy(alpha = 0.15f) else YellowModerate.copy(alpha = 0.15f))
                        .clickable {
                            if (isConnected) {
                                viewModel.refreshData()
                                Toast.makeText(context, "Checking Google Health & Fitbit for updates...", Toast.LENGTH_SHORT).show()
                            } else {
                                handleConnectClick()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) RecoveryGreen else YellowModerate)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isLive) "Live Wearable Data" else if (hasPermissions) "Google Health Connected • Tap to Sync" else "Sample Mode • Tap to Sync",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isConnected) RecoveryGreen else YellowModerate
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(SleepCyan.copy(alpha = 0.14f))
                        .clickable { onNavigate(Screen.HealthInspector) }
                        .testTag("inspect_health_data_chip")
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.HealthAndSafety,
                        contentDescription = "Inspect Health Data",
                        tint = SleepCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Inspect Raw Data",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = SleepCyan
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // 1c. Health Connect Connection Banner (If not yet authorized)
        if (!hasPermissions) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { handleConnectClick() }
                        .testTag("today_connect_health_banner"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(Color(0xFF3B82F6).copy(alpha = 0.6f)))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF3B82F6).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Google Health",
                                    tint = Color(0xFF60A5FA),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Connect Google Health & Fitbit",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Text(
                                    text = "Tap to sync live HRV, resting HR & sleep",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF3B82F6))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Connect",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // 2. Triple Rings Hero Dashboard
        item {
            val summary = todaySummary
            if (summary != null) {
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
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ConcentricRingsIndicator(
                            recoveryScore = summary.recoveryScore,
                            recoveryState = summary.recoveryState,
                            strainScore = summary.strainScore,
                            sleepScore = summary.sleepScore
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Target Strain Progress (safe calculation)
                        val safeTargetMax = if (summary.targetStrainMax <= 0.0 || summary.targetStrainMax.isNaN()) 14.0f else summary.targetStrainMax.toFloat()
                        val rawProgress = summary.strainScore.toFloat() / safeTargetMax
                        val strainProgress = if (rawProgress.isNaN() || rawProgress < 0f) 0f else rawProgress.coerceIn(0f, 1f)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(DarkSurfaceElevated)
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Speed,
                                        contentDescription = "Target Strain",
                                        tint = StrainOrange,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Target Strain",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "${summary.targetStrainMin} - ${summary.targetStrainMax}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = StrainOrange
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { strainProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = StrainOrange,
                                trackColor = DarkBorder
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Current Strain: ${summary.strainScore} / 21.0 (${(strainProgress * 100).toInt()}% of target reached)",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Ring Legend Chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            LegendChip(
                                label = "Recovery",
                                value = "${summary.recoveryScore}%",
                                color = when (summary.recoveryState) {
                                    RecoveryState.GREEN -> RecoveryGreen
                                    RecoveryState.YELLOW -> YellowModerate
                                    RecoveryState.RED -> StrainRed
                                },
                                onClick = { onNavigate(Screen.Recovery) }
                            )
                            LegendChip(
                                label = "Strain",
                                value = "${summary.strainScore}",
                                color = StrainOrange,
                                onClick = { onNavigate(Screen.Strain) }
                            )
                            LegendChip(
                                label = "Sleep",
                                value = "${summary.sleepScore}%",
                                color = SleepCyan,
                                onClick = { onNavigate(Screen.Sleep) }
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = RecoveryGreen)
                }
            }
        }

        // 2b. Bevel Command Center: Real-Time Energy Bank, Health Monitor Radar & Stress Timeline
        item {
            Spacer(modifier = Modifier.height(14.dp))
            EnergyBankChartCard(
                points = analytics.energyTrajectory,
                workoutMarkers = analytics.workoutMarkers,
                currentEnergyPercent = analytics.currentEnergyPercent,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item {
            Spacer(modifier = Modifier.height(14.dp))
            HealthMonitorGridCard(
                vitals = analytics.healthMonitorVitals,
                onTileClick = { onNavigate(Screen.Recovery) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item {
            Spacer(modifier = Modifier.height(14.dp))
            StressMovementTimelineCard(
                breakdown = analytics.stressBreakdown,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 3. AI Coach Morning Briefing Chip
        item {
            val summary = todaySummary
            if (summary != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("ai_coach_card")
                        .clickable { onNavigate(Screen.Coach) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF8B5CF6).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "AI Coach",
                                tint = Color(0xFFA78BFA),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI Coach Insight",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFA78BFA)
                            )
                            Text(
                                text = when (summary.recoveryState) {
                                    RecoveryState.GREEN -> "Overnight HRV is elevated (${summary.hrvRmssd.toInt()} ms). Optimal day for high strain!"
                                    RecoveryState.YELLOW -> "Baseline capacity maintained. Moderate aerobic volume recommended today."
                                    RecoveryState.RED -> "Nervous system under strain. Prioritize active recovery and sleep debt reduction."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 3b. Quick Start Activity Card
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("start_activity_card")
                    .clickable { onNavigate(Screen.TrackActivity) },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (activeWorkout.isActive) StrainOrange.copy(alpha = 0.16f) else DarkSurfaceCard
                ),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = androidx.compose.ui.graphics.SolidColor(
                        if (activeWorkout.isActive) StrainOrange else DarkBorder
                    )
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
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
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(StrainOrange.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                                    contentDescription = "Start Activity",
                                    tint = StrainOrange,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (activeWorkout.isActive) {
                                        "${activeWorkout.activityKind.label} in Progress"
                                    } else {
                                        "Start an Activity"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (activeWorkout.isActive) {
                                        val mins = activeWorkout.elapsedSeconds / 60
                                        val secs = activeWorkout.elapsedSeconds % 60
                                        String.format(
                                            java.util.Locale.US,
                                            "%02d:%02d • %.2f km • %d kcal",
                                            mins, secs, activeWorkout.distanceKm, activeWorkout.estimatedActiveCalories
                                        )
                                    } else {
                                        "Track Running, Walking, Cycling & Workouts live"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StrainOrange)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Open Tracker",
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (activeWorkout.isActive) "Open" else "Track",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.Black
                                )
                            }
                        }
                    }

                    if (!activeWorkout.isActive) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickSportChip(
                                label = "Run",
                                icon = Icons.AutoMirrored.Filled.DirectionsRun,
                                onClick = {
                                    viewModel.selectActivityKind(com.example.service.ActivityKind.RUNNING)
                                    onNavigate(Screen.TrackActivity)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            QuickSportChip(
                                label = "Walk",
                                icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                                onClick = {
                                    viewModel.selectActivityKind(com.example.service.ActivityKind.WALKING)
                                    onNavigate(Screen.TrackActivity)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            QuickSportChip(
                                label = "Cycle",
                                icon = Icons.AutoMirrored.Filled.DirectionsBike,
                                onClick = {
                                    viewModel.selectActivityKind(com.example.service.ActivityKind.CYCLING)
                                    onNavigate(Screen.TrackActivity)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 4. Quick Vitals Grid
        item {
            val summary = todaySummary
            if (summary != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "KEY BIOMETRICS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    val hrvDelta = (summary.hrvRmssd - summary.hrvBaselineMean).toInt()
                    MetricCard(
                        title = "Overnight HRV",
                        value = "${summary.hrvRmssd.toInt()}",
                        unit = "ms",
                        icon = Icons.Default.Favorite,
                        iconTint = RecoveryGreen,
                        deltaText = if (hrvDelta >= 0) "+$hrvDelta ms" else "$hrvDelta ms",
                        isDeltaPositive = hrvDelta >= 0,
                        onClick = { onNavigate(Screen.Recovery) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    val rhrDelta = (summary.restingHeartRate - summary.rhrBaselineMean).toInt()
                    MetricCard(
                        title = "Resting HR",
                        value = "${summary.restingHeartRate}",
                        unit = "bpm",
                        icon = Icons.Default.Speed,
                        iconTint = StrainRed,
                        deltaText = if (rhrDelta <= 0) "$rhrDelta bpm" else "+$rhrDelta bpm",
                        isDeltaPositive = rhrDelta <= 0,
                        onClick = { onNavigate(Screen.Recovery) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    MetricCard(
                        title = "Sleep Duration",
                        value = "${summary.totalSleepMinutes / 60}h ${summary.totalSleepMinutes % 60}m",
                        unit = "",
                        icon = Icons.Default.Bedtime,
                        iconTint = SleepCyan,
                        deltaText = if (summary.sleepDebtMinutes > 0) "${summary.sleepDebtMinutes}m debt" else "Optimal",
                        isDeltaPositive = summary.sleepDebtMinutes == 0,
                        onClick = { onNavigate(Screen.Sleep) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    val hasRr = summary.respiratoryRate > 0.0
                    MetricCard(
                        title = "Respiratory Rate",
                        value = if (hasRr) "${summary.respiratoryRate}" else "--",
                        unit = if (hasRr) "brpm" else "",
                        icon = Icons.Default.Air,
                        iconTint = Color(0xFF38BDF8),
                        deltaText = when {
                            !hasRr -> "No HC rec"
                            summary.respiratoryRate > 15.5 -> "Elevated"
                            else -> "Stable"
                        },
                        isDeltaPositive = !hasRr || summary.respiratoryRate <= 15.5,
                        onClick = { onNavigate(Screen.Recovery) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    MetricCard(
                        title = "Daily Steps",
                        value = "%,d".format(summary.steps),
                        unit = "steps",
                        icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                        iconTint = YellowModerate,
                        deltaText = "${String.format(java.util.Locale.US, "%.1f", summary.distanceKm)} km",
                        isDeltaPositive = true,
                        onClick = { onNavigate(Screen.Strain) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    MetricCard(
                        title = "Distance",
                        value = String.format(java.util.Locale.US, "%.2f", summary.distanceKm),
                        unit = "km",
                        icon = Icons.Default.Route,
                        iconTint = SleepCyan,
                        deltaText = if (summary.distanceKm >= 5.0) "Goal Met" else "Active",
                        isDeltaPositive = true,
                        onClick = { onNavigate(Screen.Strain) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    MetricCard(
                        title = "Calories Burned",
                        value = "%,d".format(summary.activeCalories),
                        unit = "kcal",
                        icon = Icons.Default.LocalFireDepartment,
                        iconTint = StrainOrange,
                        deltaText = "%,d tot".format(summary.totalCalories),
                        isDeltaPositive = true,
                        onClick = { onNavigate(Screen.Strain) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    val loadStatus = when {
                        summary.cardioLoad < summary.targetCardioLoadMin -> "Recovering"
                        summary.cardioLoad <= summary.targetCardioLoadMax -> "Optimal"
                        else -> "High Load"
                    }
                    MetricCard(
                        title = "Cardio Load",
                        value = String.format(java.util.Locale.US, "%.1f", summary.cardioLoad),
                        unit = "load",
                        icon = Icons.Default.Bolt,
                        iconTint = StrainOrange,
                        deltaText = loadStatus,
                        isDeltaPositive = summary.cardioLoad <= summary.targetCardioLoadMax,
                        onClick = { onNavigate(Screen.Strain) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    val hasSpo2 = summary.spo2 > 0.0
                    MetricCard(
                        title = "Blood Oxygen",
                        value = if (hasSpo2) "${summary.spo2}" else "--",
                        unit = if (hasSpo2) "%" else "",
                        icon = Icons.Default.Favorite,
                        iconTint = Color(0xFFEC4899),
                        deltaText = if (hasSpo2) "Optimal" else "No HC rec",
                        isDeltaPositive = true,
                        onClick = { onNavigate(Screen.Recovery) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // 5. Today's Workouts Section
        item {
            if (workouts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "TODAY'S WORKOUTS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )

                for (workout in workouts) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clickable { onNavigate(Screen.Strain) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(StrainOrange.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                                        contentDescription = workout.title,
                                        tint = StrainOrange,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = workout.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val distPart = if (workout.distanceKm > 0.0) {
                                        String.format(java.util.Locale.US, " • %.2f km", workout.distanceKm)
                                    } else {
                                        ""
                                    }
                                    Text(
                                        text = "${workout.durationMinutes} mins$distPart • ${workout.caloriesBurned} kcal • Avg ${workout.avgHeartRate} bpm",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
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
                    }
                }
            }
        }

        // 6. Future-Ready Optional Health Connect Sensors Adapter
        item {
            Spacer(modifier = Modifier.height(14.dp))
            OptionalHealthModulesCard(
                optional = analytics.optionalBiometrics,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }

    // Health Connect Not Available or Provider Update Required Dialog
    if (showUnavailableDialog) {
        AlertDialog(
            onDismissRequest = { showUnavailableDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.HealthAndSafety,
                    contentDescription = null,
                    tint = Color(0xFF3B82F6),
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Health Connect Setup",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "To sync live data from your Fitbit, Google Fit, or wearable, Health Connect needs to be enabled or installed on this device.\n\nYou can install it from Google Play, open System Settings, or enter your wearable biometrics directly.",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnavailableDialog = false
                        viewModel.openHealthConnectPlayStore(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                ) {
                    Text("Get Health Connect")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUnavailableDialog = false
                        showManualEntryDialog = true
                    }
                ) {
                    Text("Enter Manually")
                }
            }
        )
    }

    // Manual Wearable Biometrics Entry Dialog
    if (showManualEntryDialog) {
        val currentSummary = todaySummary
        var inputHrv by remember { mutableStateOf(currentSummary?.hrvRmssd?.toInt()?.toString() ?: "55") }
        var inputRhr by remember { mutableStateOf(currentSummary?.restingHeartRate?.toString() ?: "58") }
        var inputSleepHours by remember {
            mutableStateOf(
                currentSummary?.let { String.format(java.util.Locale.US, "%.1f", it.totalSleepMinutes / 60.0) } ?: "7.5"
            )
        }
        var inputSteps by remember { mutableStateOf(currentSummary?.steps?.toString() ?: "8500") }
        var inputCalories by remember { mutableStateOf(currentSummary?.activeCalories?.toString() ?: "420") }

        AlertDialog(
            onDismissRequest = { showManualEntryDialog = false },
            title = {
                Text("Log Today's Biometrics", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Enter the readings from your Fitbit or fitness tracker to instantly calculate your Recovery, Strain, and Sleep scores:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = inputHrv,
                        onValueChange = { inputHrv = it },
                        label = { Text("Overnight HRV (ms)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = inputRhr,
                        onValueChange = { inputRhr = it },
                        label = { Text("Resting Heart Rate (bpm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = inputSleepHours,
                        onValueChange = { inputSleepHours = it },
                        label = { Text("Sleep Duration (hours, e.g. 7.5)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = inputSteps,
                        onValueChange = { inputSteps = it },
                        label = { Text("Daily Steps") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val hrv = inputHrv.toDoubleOrNull() ?: 55.0
                        val rhr = inputRhr.toIntOrNull() ?: 58
                        val sleepHours = inputSleepHours.toDoubleOrNull() ?: 7.5
                        val steps = inputSteps.toIntOrNull() ?: 8500
                        val cals = inputCalories.toIntOrNull() ?: 420

                        viewModel.saveManualBiometrics(
                            hrv = hrv,
                            rhr = rhr,
                            sleepHours = sleepHours,
                            steps = steps,
                            activeCalories = cals
                        ) {
                            showManualEntryDialog = false
                            Toast.makeText(context, "Biometrics updated! Recovery recalculated.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RecoveryGreen)
                ) {
                    Text("Save & Calculate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualEntryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LegendChip(
    label: String,
    value: String,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.12f))
            .testTag("legend_chip_${label.lowercase()}")
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$label ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun QuickSportChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DarkSurfaceElevated)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = StrainOrange,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
