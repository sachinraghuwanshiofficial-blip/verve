package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.service.ActiveWorkoutState
import com.example.service.ActivityKind
import com.example.ui.VerveViewModel
import com.example.ui.theme.BevelBorder
import com.example.ui.theme.BevelCanvas
import com.example.ui.theme.BevelCard
import com.example.ui.theme.BevelCardInner
import com.example.ui.theme.BevelRecoveryEmerald
import com.example.ui.theme.BevelSleepCyan
import com.example.ui.theme.BevelStrainAmber
import com.example.ui.theme.BevelStressRose
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceCard
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.YellowModerate
import java.util.Locale
import kotlin.math.roundToInt

private enum class LiveTrackerMode {
    COMPACT,
    EXPANDED
}

@Composable
fun ActivityTrackerScreen(
    viewModel: VerveViewModel,
    onNavigateBack: () -> Unit,
    onWorkoutSaved: (String) -> Unit = { onNavigateBack() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val workoutState by viewModel.activeWorkoutState.collectAsState()
    val hasHealthPerms by viewModel.hasPermissions.collectAsState()

    var useGpsToggle by remember(workoutState.activityKind) {
        mutableStateOf(workoutState.activityKind.isOutdoorDefault)
    }
    var customTitle by remember { mutableStateOf("") }
    // Default to Compact Mode when an activity starts (ideal for Running/Walking)
    var liveMode by remember(workoutState.isActive) {
        mutableStateOf(LiveTrackerMode.COMPACT)
    }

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
            .background(BevelCanvas)
            .testTag("activity_tracker_screen"),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        // Top Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Live Activity Tracker",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (workoutState.isActive) {
                                "${workoutState.activityKind.label} • Swipe or toggle view"
                            } else {
                                "GPS distance, pace smoothing, zones & splits"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        if (!workoutState.isActive) {
            // Pre-start Activity Setup
            item {
                Text(
                    text = "ACTIVITY TYPE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = TextSecondary,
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

            item {
                PreStartCard(
                    workoutState = workoutState,
                    useGpsToggle = useGpsToggle,
                    customTitle = customTitle,
                    onGpsToggle = { useGpsToggle = it },
                    onTitleChange = { customTitle = it }
                )
            }

            item {
                Spacer(modifier = Modifier.height(18.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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

                    Text(
                        text = if (hasHealthPerms) {
                            "Finished sessions save locally to Verve and write Exercise, Distance & Active Calories to Health Connect."
                        } else {
                            "Finished sessions save locally to Verve. Grant Health Connect write permissions in Settings to sync to Google Health."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        } else {
            // Dual-Mode Switcher (Compact vs Expanded) + Swipe Support
            item {
                DualModeToggleHeader(
                    mode = liveMode,
                    onSelectMode = { liveMode = it },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            item {
                var dragAccum by remember { mutableStateOf(0f) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(liveMode) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragAccum < -60f) {
                                        liveMode = LiveTrackerMode.EXPANDED
                                    } else if (dragAccum > 60f) {
                                        liveMode = LiveTrackerMode.COMPACT
                                    }
                                    dragAccum = 0f
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    dragAccum += dragAmount
                                }
                            )
                        }
                ) {
                    AnimatedContent(
                        targetState = liveMode,
                        label = "live_tracker_dual_mode"
                    ) { currentMode ->
                        when (currentMode) {
                            LiveTrackerMode.COMPACT -> LiveCompactModeView(
                                state = workoutState,
                                onExpandClick = { liveMode = LiveTrackerMode.EXPANDED }
                            )
                            LiveTrackerMode.EXPANDED -> LiveExpandedModeView(
                                state = workoutState,
                                onCompactClick = { liveMode = LiveTrackerMode.COMPACT }
                            )
                        }
                    }
                }
            }

            // Persistent Quick-Access Thumb Controls (Pause/Resume, Finish & Save, Discard)
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.toggleWorkoutPause() },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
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
                                ) { savedWorkout, _ ->
                                    if (!minDurationOk || savedWorkout == null) {
                                        Toast.makeText(
                                            context,
                                            "Workout too short (< 5s). Discarded.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        customTitle = ""
                                        onWorkoutSaved(savedWorkout.id)
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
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
                                fontWeight = FontWeight.ExtraBold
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
            }
        }
    }
}

@Composable
private fun DualModeToggleHeader(
    mode: LiveTrackerMode,
    onSelectMode: (LiveTrackerMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = BevelCard,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val compactSelected = mode == LiveTrackerMode.COMPACT
            Surface(
                onClick = { onSelectMode(LiveTrackerMode.COMPACT) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("mode_toggle_compact"),
                shape = RoundedCornerShape(10.dp),
                color = if (compactSelected) BevelSleepCyan.copy(alpha = 0.2f) else Color.Transparent,
                border = if (compactSelected) BorderStroke(1.dp, BevelSleepCyan.copy(alpha = 0.5f)) else null
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Compact View",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (compactSelected) BevelSleepCyan else TextSecondary
                    )
                }
            }

            val expandedSelected = mode == LiveTrackerMode.EXPANDED
            Surface(
                onClick = { onSelectMode(LiveTrackerMode.EXPANDED) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("mode_toggle_expanded"),
                shape = RoundedCornerShape(10.dp),
                color = if (expandedSelected) BevelStrainAmber.copy(alpha = 0.2f) else Color.Transparent,
                border = if (expandedSelected) BorderStroke(1.dp, BevelStrainAmber.copy(alpha = 0.5f)) else null
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Expanded Splits",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (expandedSelected) BevelStrainAmber else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveCompactModeView(
    state: ActiveWorkoutState,
    onExpandClick: () -> Unit
) {
    val zoneColor = zoneAccentColor(state.currentHrZone)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("live_mode_compact"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = BevelCard),
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiveStatusPill(state = state)

            Spacer(modifier = Modifier.height(14.dp))

            // Large Central Stopwatch Timer
            Text(
                text = formatStopwatch(state.elapsedSeconds),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 54.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("workout_timer_text")
            )

            Text(
                text = state.activityKind.label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = StrainOrange
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Prominent Heart Rate (BPM) with Glowing HR Zone Ring (1-5)
            GlowingHrZoneRing(
                bpm = state.currentHeartRateBpm,
                maxHr = state.maxHeartRate,
                zoneNumber = state.currentHrZone,
                zoneLabel = state.currentHrZoneLabel,
                isLiveSensor = state.isLiveSensorHeartRate,
                zoneColor = zoneColor,
                modifier = Modifier.testTag("hr_zone_glow_ring")
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Bold Current Pace (min/km) & Total Distance (km)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = BevelCardInner,
                    border = BorderStroke(1.dp, BevelBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "CURRENT PACE",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = TextTertiary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = formatPace(state.paceMinPerKm),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum"
                            ),
                            color = BevelRecoveryEmerald,
                            modifier = Modifier.testTag("live_pace_value")
                        )
                        Text(
                            text = if (state.isPaceStable) "min/km" else "stabilizing (10s/10m)",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextSecondary
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = BevelCardInner,
                    border = BorderStroke(1.dp, BevelBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "DISTANCE",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = TextTertiary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = String.format(Locale.US, "%.2f", state.distanceKm),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum"
                            ),
                            color = BevelSleepCyan,
                            modifier = Modifier.testTag("live_distance_value")
                        )
                        Text(
                            text = "km",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tap to Expand CTA
            Surface(
                onClick = onExpandClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("expand_mode_banner"),
                shape = RoundedCornerShape(14.dp),
                color = BevelCardInner,
                border = BorderStroke(1.dp, BevelBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Tap or swipe for Expanded Telemetry & KM Splits",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${state.estimatedActiveCalories} kcal • Strain ${state.liveStrainScore} • ${state.kmSplits.size} splits",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = "Expand Live Telemetry",
                        tint = BevelStrainAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveExpandedModeView(
    state: ActiveWorkoutState,
    onCompactClick: () -> Unit
) {
    val zoneColor = zoneAccentColor(state.currentHrZone)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("live_mode_expanded"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compact Top Summary Strip
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = BevelCard),
            border = BorderStroke(1.dp, BevelBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    LiveStatusPill(state = state)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formatStopwatch(state.elapsedSeconds),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("workout_timer_text")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = zoneColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, zoneColor.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Heart Rate",
                            tint = zoneColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "${state.currentHeartRateBpm} bpm",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = zoneColor
                            )
                            Text(
                                text = "Zone ${state.currentHrZone}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Full 8-Metric Expanded Data Grid
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("expanded_telemetry_grid"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = BevelCard),
            border = BorderStroke(1.dp, BevelBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE TELEMETRY DASHBOARD",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp
                        ),
                        color = TextTertiary
                    )
                    Surface(
                        onClick = onCompactClick,
                        shape = RoundedCornerShape(50),
                        color = BevelCardInner
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ExpandLess, contentDescription = "Compact Mode", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compact", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpandedMetricCell("DISTANCE", String.format(Locale.US, "%.2f", state.distanceKm), "km", BevelSleepCyan, Modifier.weight(1f))
                    ExpandedMetricCell("LIVE PACE", formatPace(state.paceMinPerKm), "/km", BevelRecoveryEmerald, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpandedMetricCell("AVG PACE", formatPace(state.avgPaceMinPerKm), "/km", BevelRecoveryEmerald.copy(alpha = 0.85f), Modifier.weight(1f))
                    ExpandedMetricCell("SPEED", String.format(Locale.US, "%.1f", state.currentSpeedKmh), "km/h", BevelSleepCyan, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpandedMetricCell("ELEVATION GAIN", "+${state.elevationGainMeters.roundToInt()}", "m", AccentPurpleLightColor, Modifier.weight(1f))
                    ExpandedMetricCell("ACTIVE CAL", "${state.estimatedActiveCalories}", "kcal", StrainOrange, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpandedMetricCell("LIVE STRAIN", String.format(Locale.US, "%.1f", state.liveStrainScore), "/ 21.0", BevelStrainAmber, Modifier.weight(1f))
                    ExpandedMetricCell("CARDIO LOAD", String.format(Locale.US, "%.1f", state.liveTrimp), "TRIMP", BevelStrainAmber, Modifier.weight(1f))
                }
            }
        }

        // Live Kilometer Splits Table
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_splits_table"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = BevelCard),
            border = BorderStroke(1.dp, BevelBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                val nextKmRem = (1.0 - (state.distanceKm % 1.0)).coerceIn(0.0, 1.0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Live Kilometer Splits",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format(Locale.US, "Next km in %.2f km", nextKmRem),
                        style = MaterialTheme.typography.labelSmall,
                        color = BevelSleepCyan
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (state.kmSplits.isEmpty()) {
                    Text(
                        text = "Split rows appear automatically as you pass 1.0 km, 2.0 km, and beyond.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Text("KM", style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.weight(0.8f))
                        Text("PACE", style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.weight(1.2f))
                        Text("AVG HR", style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.weight(1.0f), textAlign = TextAlign.End)
                        Text("ELEV", style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                    }
                    HorizontalDivider(color = BevelBorder)
                    state.kmSplits.forEach { split ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .testTag("live_split_row_${split.splitIndex}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Km ${split.splitIndex}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(0.8f)
                            )
                            Text(
                                text = "${formatPace(split.paceMinPerKm)} /km",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = BevelRecoveryEmerald,
                                modifier = Modifier.weight(1.2f)
                            )
                            Text(
                                text = "${split.avgHeartRate} bpm",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1.0f),
                                textAlign = TextAlign.End
                            )
                            Text(
                                text = "+${split.elevationGainMeters.roundToInt()}m",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = TextSecondary,
                                modifier = Modifier.weight(0.8f),
                                textAlign = TextAlign.End
                            )
                        }
                        HorizontalDivider(color = BevelBorder.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

private val AccentPurpleLightColor = Color(0xFFA78BFA)

@Composable
private fun GlowingHrZoneRing(
    bpm: Int,
    maxHr: Int,
    zoneNumber: Int,
    zoneLabel: String,
    isLiveSensor: Boolean,
    zoneColor: Color,
    modifier: Modifier = Modifier
) {
    val progress = (bpm.toFloat() / maxHr.coerceAtLeast(140).toFloat()).coerceIn(0.25f, 1.0f)

    Box(
        modifier = modifier.size(164.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 12.dp.toPx()
            val inset = strokePx + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Radial Zone Glow Halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        zoneColor.copy(alpha = 0.24f),
                        zoneColor.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )

            // Outer soft glow ring
            drawArc(
                color = zoneColor.copy(alpha = 0.22f),
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx + 8.dp.toPx(), cap = StrokeCap.Round)
            )

            // Base Track
            drawArc(
                color = BevelBorder,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active Zone Arc
            drawArc(
                color = zoneColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Heart Rate Zone $zoneNumber",
                    tint = zoneColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isLiveSensor) "LIVE HR" else "EST. HR",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                    color = TextSecondary
                )
            }
            Text(
                text = "$bpm",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = zoneLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = zoneColor
            )
        }
    }
}

@Composable
private fun ExpandedMetricCell(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = BevelCardInner,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
                color = TextTertiary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accent
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveStatusPill(state: ActiveWorkoutState) {
    val statusColor = when {
        state.isPaused -> YellowModerate
        state.isGpsEnabled && !state.isPaceStable -> BevelStrainAmber
        state.isGpsEnabled -> RecoveryGreen
        else -> SleepCyan
    }
    val statusIcon = if (state.isGpsEnabled) Icons.Default.GpsFixed else Icons.Default.GpsOff
    val accNote = state.lastAccuracyMeters?.let { " ±${it.toInt()}m" } ?: ""
    val statusText = when {
        state.isPaused -> "PAUSED"
        state.isGpsEnabled && !state.isPaceStable -> "GPS WARMUP (< 10s / 10m)$accNote"
        state.isGpsEnabled -> if (state.gpsPointsCount > 0) "GPS LOCKED (${state.gpsPointsCount} pts$accNote)" else "ACQUIRING GPS..."
        else -> "INDOOR MET MODE"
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
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = statusColor
        )
    }
}

@Composable
private fun PreStartCard(
    workoutState: ActiveWorkoutState,
    useGpsToggle: Boolean,
    customTitle: String,
    onGpsToggle: (Boolean) -> Unit,
    onTitleChange: (String) -> Unit
) {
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
            val statusColor = if (useGpsToggle) RecoveryGreen else SleepCyan
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(statusColor.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (useGpsToggle) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                    contentDescription = "Tracking Mode",
                    tint = statusColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (useGpsToggle) "READY • GPS OUTDOOR" else "READY • INDOOR TIMER",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "00:00",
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

            Spacer(modifier = Modifier.height(18.dp))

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
                        text = "GPS Route & Pace Smoothing",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "10s/10m warmup filter, elevation & live 1km splits",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = useGpsToggle,
                    onCheckedChange = onGpsToggle,
                    colors = SwitchDefaults.colors(checkedThumbColor = RecoveryGreen)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = customTitle,
                onValueChange = onTitleChange,
                label = { Text("Workout Name (optional)") },
                placeholder = { Text("${workoutState.activityKind.label} Session") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun zoneAccentColor(zone: Int): Color = when (zone) {
    1 -> Color(0xFF38BDF8)
    2 -> Color(0xFF10B981)
    3 -> Color(0xFFF59E0B)
    4 -> Color(0xFFFF9100)
    else -> Color(0xFFF43F5E)
}

private fun formatStopwatch(elapsedSeconds: Long): String {
    val hrs = elapsedSeconds / 3600
    val mins = (elapsedSeconds % 3600) / 60
    val secs = elapsedSeconds % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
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
