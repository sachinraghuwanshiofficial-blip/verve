package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.service.ActivityKind
import com.example.ui.VerveViewModel
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceCard
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.YellowModerate
import java.util.Locale

@Composable
fun ActivityTrackerScreen(
    viewModel: VerveViewModel,
    onNavigateBack: () -> Unit,
    onWorkoutSaved: () -> Unit = onNavigateBack,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val workoutState by viewModel.activeWorkoutState.collectAsState()
    val hasHealthPerms by viewModel.hasPermissions.collectAsState()

    var useGpsToggle by remember(workoutState.activityKind) {
        mutableStateOf(workoutState.activityKind.isOutdoorDefault)
    }
    var customTitle by remember { mutableStateOf("") }
    var lastSavedBanner by remember { mutableStateOf<String?>(null) }

    fun checkLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val grantedGps = fineGranted || coarseGranted
        if (!grantedGps && useGpsToggle) {
            Toast.makeText(
                context,
                "Location permission denied — tracking with Indoor MET timer",
                Toast.LENGTH_SHORT
            ).show()
        }
        viewModel.startTrackedActivity(
            context = context,
            kind = workoutState.activityKind,
            useGps = useGpsToggle && grantedGps
        )
    }

    val launchWorkoutStart = {
        lastSavedBanner = null
        if (!useGpsToggle) {
            viewModel.startTrackedActivity(context, workoutState.activityKind, useGps = false)
        } else {
            val permsToRequest = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()

            if (checkLocationPermission()) {
                viewModel.startTrackedActivity(context, workoutState.activityKind, useGps = true)
            } else {
                runtimePermissionLauncher.launch(permsToRequest)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("activity_tracker_screen"),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        // Top Bar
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
                Column {
                    Text(
                        text = "Live Activity Tracker",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "GPS distance, pace, calories & cardio load",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Activity Selector Chips
        item {
            Text(
                text = "ACTIVITY TYPE",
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
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActivityKind.entries.forEach { kind ->
                    val selected = workoutState.activityKind == kind
                    FilterChip(
                        selected = selected,
                        enabled = !workoutState.isActive,
                        onClick = {
                            viewModel.selectActivityKind(kind)
                            useGpsToggle = kind.isOutdoorDefault
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = activityIcon(kind),
                                contentDescription = kind.label,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = {
                            Text(
                                text = kind.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StrainOrange.copy(alpha = 0.22f),
                            selectedLabelColor = StrainOrange,
                            selectedLeadingIconColor = StrainOrange
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("activity_chip_${kind.name.lowercase()}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Live Stopwatch & Telemetry Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(DarkBorder))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // GPS / Mode Status Pill
                    val statusColor = when {
                        workoutState.isActive && workoutState.isPaused -> YellowModerate
                        workoutState.isActive && workoutState.isGpsEnabled -> RecoveryGreen
                        workoutState.isActive -> SleepCyan
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val statusIcon = if (
                        (workoutState.isActive && workoutState.isGpsEnabled) ||
                        (!workoutState.isActive && useGpsToggle)
                    ) {
                        Icons.Default.GpsFixed
                    } else {
                        Icons.Default.GpsOff
                    }
                    val accNote = workoutState.lastAccuracyMeters?.let { " ±${it.toInt()}m" } ?: ""
                    val statusText = when {
                        workoutState.isActive && workoutState.isPaused -> "PAUSED"
                        workoutState.isActive && workoutState.isGpsEnabled ->
                            if (workoutState.gpsPointsCount > 0) "GPS LOCKED (${workoutState.gpsPointsCount} pts$accNote)" else "ACQUIRING GPS..."
                        workoutState.isActive -> "INDOOR MET MODE"
                        useGpsToggle -> "READY • GPS OUTDOOR"
                        else -> "READY • INDOOR TIMER"
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = statusText,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    val hrs = workoutState.elapsedSeconds / 3600
                    val mins = (workoutState.elapsedSeconds % 3600) / 60
                    val secs = workoutState.elapsedSeconds % 60
                    val timerFormatted = if (hrs > 0) {
                        String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
                    } else {
                        String.format(Locale.US, "%02d:%02d", mins, secs)
                    }

                    Text(
                        text = timerFormatted,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 52.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("workout_timer_text")
                    )

                    Text(
                        text = workoutState.activityKind.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = StrainOrange
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    // Telemetry Row: Distance | Live Pace | Avg Pace | Calories
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(DarkSurfaceElevated)
                            .padding(vertical = 16.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LiveStatCell(
                            label = "DISTANCE",
                            value = String.format(Locale.US, "%.2f", workoutState.distanceKm),
                            unit = "km",
                            accent = SleepCyan
                        )
                        LiveStatCell(
                            label = "LIVE PACE",
                            value = formatPace(workoutState.paceMinPerKm),
                            unit = "/km",
                            accent = RecoveryGreen
                        )
                        LiveStatCell(
                            label = "AVG PACE",
                            value = formatPace(workoutState.avgPaceMinPerKm),
                            unit = "/km",
                            accent = RecoveryGreen.copy(alpha = 0.85f)
                        )
                        LiveStatCell(
                            label = "CALORIES",
                            value = "${workoutState.estimatedActiveCalories}",
                            unit = "kcal",
                            accent = StrainOrange
                        )
                    }

                    if (workoutState.isActive && workoutState.currentSpeedKmh > 0.2) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = String.format(Locale.US, "Current Speed: %.1f km/h", workoutState.currentSpeedKmh),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SleepCyan
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // GPS Tracking Toggle (editable before workout starts)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DarkSurfaceElevated)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GPS Route & Distance Tracking",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Uses foreground GPS only while workout runs",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = if (workoutState.isActive) workoutState.isGpsEnabled else useGpsToggle,
                            enabled = !workoutState.isActive,
                            onCheckedChange = { useGpsToggle = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = RecoveryGreen)
                        )
                    }

                    if (!workoutState.isActive) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = customTitle,
                            onValueChange = { customTitle = it },
                            label = { Text("Workout Name (optional)") },
                            placeholder = { Text("${workoutState.activityKind.label} Session") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Action Controls
        item {
            Spacer(modifier = Modifier.height(18.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!workoutState.isActive) {
                    Button(
                        onClick = launchWorkoutStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("start_activity_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RecoveryGreen)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Start Activity",
                            tint = Color.Black
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Start ${workoutState.activityKind.label}",
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.toggleWorkoutPause() },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("pause_resume_activity_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = if (workoutState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (workoutState.isPaused) "Resume" else "Pause"
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (workoutState.isPaused) "Resume" else "Pause")
                        }

                        Button(
                            onClick = {
                                val minDurationOk = workoutState.elapsedSeconds >= 5L
                                viewModel.finishTrackedActivity(
                                    context = context,
                                    customTitle = customTitle
                                ) { savedWorkout, syncedToHc ->
                                    if (!minDurationOk || savedWorkout == null) {
                                        Toast.makeText(
                                            context,
                                            "Workout too short (< 5s). Discarded.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        val hcNote = if (syncedToHc) " & synced to Health Connect" else " (saved locally)"
                                        val msg = "Saved ${savedWorkout.title} • Strain ${savedWorkout.strainScore}$hcNote"
                                        lastSavedBanner = msg
                                        customTitle = ""
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        onWorkoutSaved()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("finish_activity_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StrainOrange)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Finish & Save",
                                tint = Color.Black
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Finish & Save",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.discardTrackedActivity(context)
                            Toast.makeText(context, "Workout discarded", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("discard_activity_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Discard",
                            tint = StrainRed
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Discard Session", color = StrainRed)
                    }
                }

                if (lastSavedBanner != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = RecoveryGreen.copy(alpha = 0.14f))
                    ) {
                        Text(
                            text = lastSavedBanner ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = RecoveryGreen,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                Text(
                    text = if (hasHealthPerms) {
                        "Finished sessions are saved locally to Verve and written to Health Connect (Exercise, Distance & Calories)."
                    } else {
                        "Finished sessions save locally to Verve. Grant Health Connect write permissions in Settings to sync back to Google Health."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveStatCell(
    label: String,
    value: String,
    unit: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp
            ),
            color = accent
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatPace(paceMinPerKm: Double?): String {
    if (paceMinPerKm == null || paceMinPerKm.isNaN() || paceMinPerKm <= 0.0 || paceMinPerKm > 60.0) return "--:--"
    val totalSec = (paceMinPerKm * 60.0).toInt().coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}

private fun activityIcon(kind: ActivityKind): ImageVector = when (kind) {
    ActivityKind.RUNNING -> Icons.AutoMirrored.Filled.DirectionsRun
    ActivityKind.WALKING -> Icons.AutoMirrored.Filled.DirectionsWalk
    ActivityKind.CYCLING -> Icons.AutoMirrored.Filled.DirectionsBike
    ActivityKind.HIIT -> Icons.Default.Bolt
    ActivityKind.STRENGTH -> Icons.Default.FitnessCenter
}
