package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Timeline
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PostWorkoutSummaryData
import com.example.ui.VerveViewModel
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.BevelBorder
import com.example.ui.theme.BevelCanvas
import com.example.ui.theme.BevelCard
import com.example.ui.theme.BevelCardInner
import com.example.ui.theme.BevelRecoveryEmerald
import com.example.ui.theme.BevelSleepCyan
import com.example.ui.theme.BevelStrainAmber
import com.example.ui.theme.BevelStressRose
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PostWorkoutSummaryScreen(
    viewModel: VerveViewModel,
    onDone: () -> Unit,
    onAskAiCoach: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val summaryData by viewModel.postWorkoutSummary.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BevelCanvas)
            .testTag("post_workout_summary_screen")
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDone,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("post_workout_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = if (summaryData?.isAutoDetectedReview == true) "Review Detected Workout" else "Workout Summary",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (summaryData?.isAutoDetectedReview == true) {
                            "Auto-detected from cadence & heart rate • Confirm, edit, or discard"
                        } else {
                            "Splits, HR Zones & 30-Day Comparison"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            if (summaryData?.isAutoDetectedReview != true) {
                Surface(
                    onClick = onDone,
                    shape = RoundedCornerShape(50),
                    color = BevelRecoveryEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, BevelRecoveryEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier.testTag("post_workout_done_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Done",
                            tint = BevelRecoveryEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = BevelRecoveryEmerald
                        )
                    }
                }
            }
        }

        val data = summaryData
        if (data == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No completed workout summary loaded.",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(onClick = onDone) {
                        Text("Back to Cardio")
                    }
                }
            }
        } else {
            PostWorkoutSummaryContent(
                data = data,
                onConfirmDetected = { title, type, dist, cals ->
                    viewModel.confirmAutoDetectedWorkout(
                        editedTitle = title,
                        editedExerciseType = type,
                        editedDistanceKm = dist,
                        editedCalories = cals
                    ) { _, _ ->
                        onDone()
                    }
                },
                onDiscardDetected = {
                    viewModel.discardAutoDetectedWorkout {
                        onDone()
                    }
                },
                onDone = onDone,
                onAskAiCoach = onAskAiCoach
            )
        }
    }
}

@Composable
private fun PostWorkoutSummaryContent(
    data: PostWorkoutSummaryData,
    onConfirmDetected: (String, String, Double, Int) -> Unit,
    onDiscardDetected: () -> Unit,
    onDone: () -> Unit,
    onAskAiCoach: (String) -> Unit
) {
    val workout = data.workout
    var editedTitle by remember(data.detectedCandidateId, workout.id) { mutableStateOf(workout.title) }
    var editedExerciseType by remember(data.detectedCandidateId, workout.id) { mutableStateOf(workout.exerciseType) }
    var editedDistanceText by remember(data.detectedCandidateId, workout.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", workout.distanceKm))
    }
    var editedCaloriesText by remember(data.detectedCandidateId, workout.id) {
        mutableStateOf(workout.caloriesBurned.toString())
    }
    val timeFormatter = remember {
        DateTimeFormatter.ofPattern("EEE, MMM d • h:mm a").withZone(ZoneId.systemDefault())
    }
    val durationFormatted = remember(data.durationSeconds) {
        formatDurationClock(data.durationSeconds)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("post_workout_summary_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (data.isAutoDetectedReview) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("aar_review_edit_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = BevelCard),
                    border = BorderStroke(1.dp, BevelStrainAmber.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Auto-Detected Review",
                                    tint = BevelStrainAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Auto-Detected Activity Review",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = BevelStrainAmber
                                )
                            }
                            data.detectedCadenceSpm?.let { cad ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = BevelStrainAmber.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${cad.toInt()} spm",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = BevelStrainAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                append("Detected from sustained cadence > 110 steps/min & elevated HR")
                                data.detectedSteps?.let { append(" ($it steps)") }
                                append(". Edit details below before saving.")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = editedTitle,
                            onValueChange = { editedTitle = it },
                            label = { Text("Workout Title") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("aar_edit_title_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Activity Type",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Walking", "Running", "Hiking", "Cycling").forEach { option ->
                                val selected = editedExerciseType.equals(option, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { editedExerciseType = option },
                                    label = { Text(option, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BevelStrainAmber.copy(alpha = 0.22f),
                                        selectedLabelColor = BevelStrainAmber
                                    ),
                                    modifier = Modifier.testTag("aar_type_chip_${option.lowercase()}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = editedDistanceText,
                                onValueChange = { editedDistanceText = it },
                                label = { Text("Distance (km)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("aar_edit_distance_input")
                            )
                            OutlinedTextField(
                                value = editedCaloriesText,
                                onValueChange = { editedCaloriesText = it },
                                label = { Text("Active Calories") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("aar_edit_calories_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDiscardDetected,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("aar_discard_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BevelStressRose.copy(alpha = 0.6f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Discard activity",
                                    tint = BevelStressRose,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Discard", color = BevelStressRose, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    val dist = editedDistanceText.toDoubleOrNull() ?: workout.distanceKm
                                    val cals = editedCaloriesText.toIntOrNull() ?: workout.caloriesBurned
                                    onConfirmDetected(editedTitle, editedExerciseType, dist, cals)
                                },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("aar_confirm_save_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BevelRecoveryEmerald)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Confirm and save",
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Confirm & Save", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }

        // 1. Summary Header Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_workout_header_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BevelCard),
                border = BorderStroke(1.dp, BevelBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(BevelStrainAmber.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = workoutIcon(workout.exerciseType),
                                    contentDescription = workout.exerciseType,
                                    tint = BevelStrainAmber,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = workout.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${workout.exerciseType} • ${timeFormatter.format(workout.startTime)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Health Connect Sync Status Pill
                    val syncColor = if (data.syncedToHealthConnect) BevelRecoveryEmerald else TextSecondary
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = syncColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, syncColor.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("post_workout_hc_sync_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (data.syncedToHealthConnect) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = "Health Connect sync status",
                                tint = syncColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (data.syncedToHealthConnect) {
                                    "Synced to Health Connect (Session, Distance, Calories)"
                                } else {
                                    "Saved Locally in Verve"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = syncColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 2x2 Primary Hero Metrics
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryHeroTile(
                            label = "DISTANCE",
                            value = String.format(Locale.US, "%.2f", workout.distanceKm),
                            unit = "km",
                            accent = BevelSleepCyan,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryHeroTile(
                            label = "DURATION",
                            value = durationFormatted,
                            unit = "total time",
                            accent = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryHeroTile(
                            label = "ACTIVE CALORIES",
                            value = "%,d".format(workout.caloriesBurned),
                            unit = "kcal",
                            accent = StrainOrange,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryHeroTile(
                            label = "CARDIO LOAD",
                            value = String.format(Locale.US, "%.1f", workout.trimp),
                            unit = "TRIMP • Strain ${workout.strainScore}",
                            accent = BevelStrainAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Secondary Strip: Avg Pace, Avg HR, Elevation Gain
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(BevelCardInner)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SecondaryMetricCol(
                            label = "Avg Pace",
                            value = formatPaceString(workout.avgPaceMinPerKm) + " /km"
                        )
                        SecondaryMetricCol(
                            label = "Avg / Max HR",
                            value = "${workout.avgHeartRate} / ${workout.maxHeartRate} bpm"
                        )
                        SecondaryMetricCol(
                            label = "Elev Gain",
                            value = "${workout.elevationGainMeters.roundToInt()} m"
                        )
                    }
                }
            }
        }

        // 2. Kilometer Splits Table & Fastest Lap
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_workout_splits_card"),
                shape = RoundedCornerShape(22.dp),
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
                                imageVector = Icons.Default.Timeline,
                                contentDescription = "Kilometer Splits",
                                tint = BevelSleepCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Kilometer Splits",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${workout.splits.size} completed km",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (workout.splits.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = BevelCardInner
                        ) {
                            Text(
                                text = "Complete at least 1.00 km during an outdoor Run, Walk, or Cycle to unlock kilometer lap splits and Fastest Lap tracking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        // Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("KM", style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.weight(0.9f))
                            Text("PACE", style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.weight(1.1f))
                            Text("TIME", style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.weight(1.0f))
                            Text("AVG HR", style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.weight(1.0f), textAlign = TextAlign.End)
                            Text("ELEV", style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                        }
                        HorizontalDivider(color = BevelBorder)

                        workout.splits.forEach { split ->
                            val isFastest = split.splitIndex == data.fastestSplitIndex
                            val rowBg = if (isFastest) BevelRecoveryEmerald.copy(alpha = 0.12f) else Color.Transparent
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(rowBg)
                                    .padding(horizontal = 8.dp, vertical = 9.dp)
                                    .testTag("post_workout_split_row_${split.splitIndex}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Km ${split.splitIndex}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (isFastest) BevelRecoveryEmerald else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                    Text(
                                        text = "${formatPaceString(split.paceMinPerKm)} /km",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (isFastest) BevelRecoveryEmerald else BevelSleepCyan,
                                        modifier = Modifier.weight(1.1f)
                                    )
                                    Text(
                                        text = formatDurationClock(split.splitDurationSeconds),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = TextSecondary,
                                        modifier = Modifier.weight(1.0f)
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
                                if (isFastest) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = BevelRecoveryEmerald.copy(alpha = 0.2f),
                                        modifier = Modifier.testTag("fastest_lap_badge")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.EmojiEvents,
                                                contentDescription = "Fastest Lap",
                                                tint = BevelRecoveryEmerald,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Fastest Lap",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                ),
                                                color = BevelRecoveryEmerald
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = BevelBorder.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }

        // 3. Heart Rate Zone Breakdown (Zones 1 to 5)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_workout_hr_zones_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BevelCard),
                border = BorderStroke(1.dp, BevelBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Heart Rate Zones",
                            tint = BevelStressRose,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Heart Rate Zone Breakdown",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val zDist = workout.zoneDistribution
                    val zoneItems = listOf(
                        ZoneBreakdownSpec(1, "Zone 1 • Active Recovery", zDist.zone1Minutes, Color(0xFF38BDF8)),
                        ZoneBreakdownSpec(2, "Zone 2 • Aerobic", zDist.zone2Minutes, Color(0xFF10B981)),
                        ZoneBreakdownSpec(3, "Zone 3 • Tempo", zDist.zone3Minutes, Color(0xFFF59E0B)),
                        ZoneBreakdownSpec(4, "Zone 4 • Threshold", zDist.zone4Minutes, Color(0xFFFF9100)),
                        ZoneBreakdownSpec(5, "Zone 5 • Peak", zDist.zone5Minutes, Color(0xFFF43F5E))
                    )
                    val totalZoneMins = zoneItems.sumOf { it.minutes }.coerceAtLeast(1)

                    // Stacked distribution bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(BevelCardInner)
                    ) {
                        val hasAnyZone = zoneItems.any { it.minutes > 0 }
                        if (!hasAnyZone) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight()
                                    .background(Color(0xFF38BDF8).copy(alpha = 0.45f))
                            )
                        } else {
                            zoneItems.filter { it.minutes > 0 }.forEach { z ->
                                Box(
                                    modifier = Modifier
                                        .weight(z.minutes.toFloat())
                                        .fillMaxHeight()
                                        .background(z.color)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    zoneItems.forEach { z ->
                        val bound = data.hrZoneBounds.firstOrNull { it.zoneNumber == z.zoneNumber }
                        val bpmLabel = bound?.let { "${it.minBpm}–${it.maxBpm} bpm" } ?: ""
                        val pct = ((z.minutes.toDouble() / totalZoneMins) * 100.0).roundToInt()
                        val fraction = (z.minutes.toFloat() / totalZoneMins.toFloat()).coerceIn(0f, 1f)

                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(z.color)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = z.label,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (bpmLabel.isNotEmpty()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "($bpmLabel)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextTertiary
                                        )
                                    }
                                }
                                Text(
                                    text = "${z.minutes}m ($pct%)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = z.color
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(BevelCardInner)
                            ) {
                                if (fraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(z.color)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Historical Activity Comparison (30-Day Same-Activity Baseline)
        item {
            val comp = data.comparison
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_workout_comparison_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BevelCard),
                border = BorderStroke(1.dp, BevelBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Terrain,
                            contentDescription = "30-Day Comparison",
                            tint = AccentPurple,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "30-Day ${comp.exerciseType} Comparison",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = AccentPurple.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.30f))
                    ) {
                        Text(
                            text = comp.headlineSummary,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(14.dp)
                                .testTag("comparison_headline_text")
                        )
                    }

                    if (comp.comparableSessionCount > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val distDeltaText = comp.distanceDeltaKm?.let { d ->
                                val sign = if (d >= 0) "+" else "-"
                                "$sign${String.format(Locale.US, "%.2f", abs(d))} km"
                            } ?: "--"
                            ComparisonDeltaTile(
                                label = "vs 30d Distance",
                                deltaValue = distDeltaText,
                                baselineValue = comp.avg30dDistanceKm?.let { String.format(Locale.US, "Avg %.2f km", it) } ?: "--",
                                positive = (comp.distanceDeltaKm ?: 0.0) >= 0.0,
                                modifier = Modifier.weight(1f)
                            )

                            val paceDeltaText = comp.paceDeltaSecondsPerKm?.let { s ->
                                if (s < 0) "${abs(s)}s/km faster" else if (s > 0) "${abs(s)}s/km slower" else "On pace"
                            } ?: "--"
                            ComparisonDeltaTile(
                                label = "vs 30d Pace",
                                deltaValue = paceDeltaText,
                                baselineValue = comp.avg30dPaceMinPerKm?.let { "Avg ${formatPaceString(it)} /km" } ?: "--",
                                positive = (comp.paceDeltaSecondsPerKm ?: 0) <= 0,
                                modifier = Modifier.weight(1f)
                            )

                            val hrDeltaText = comp.heartRateDeltaBpm?.let { h ->
                                val sign = if (h >= 0) "+" else ""
                                "$sign$h bpm"
                            } ?: "--"
                            ComparisonDeltaTile(
                                label = "vs 30d Avg HR",
                                deltaValue = hrDeltaText,
                                baselineValue = comp.avg30dHeartRate?.let { "Avg $it bpm" } ?: "--",
                                positive = (comp.heartRateDeltaBpm ?: 0) <= 0,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Bottom CTAs
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onAskAiCoach(
                            "Review my ${workout.title} (${String.format(Locale.US, "%.2f", workout.distanceKm)} km in ${durationFormatted}, avg HR ${workout.avgHeartRate} bpm, TRIMP ${workout.trimp}). ${data.comparison.headlineSummary} How should I recover tomorrow?"
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("post_workout_ask_coach_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "Ask Coach", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Coach Debrief")
                }

                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("post_workout_finish_cta"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BevelRecoveryEmerald)
                ) {
                    Text(
                        text = "Back to Cardio",
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

private data class ZoneBreakdownSpec(
    val zoneNumber: Int,
    val label: String,
    val minutes: Int,
    val color: Color
)

@Composable
private fun SummaryHeroTile(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = BevelCardInner,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.8.sp),
                color = TextTertiary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                color = accent
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun SecondaryMetricCol(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ComparisonDeltaTile(
    label: String,
    deltaValue: String,
    baselineValue: String,
    positive: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = if (positive) BevelRecoveryEmerald else BevelStrainAmber
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = BevelCardInner,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextTertiary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = deltaValue,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = tint
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = baselineValue,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextSecondary
            )
        }
    }
}

private fun formatDurationClock(totalSec: Long): String {
    val safe = totalSec.coerceAtLeast(0L)
    val hrs = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

private fun formatPaceString(paceMinPerKm: Double?): String {
    if (paceMinPerKm == null || paceMinPerKm.isNaN() || paceMinPerKm <= 0.0 || paceMinPerKm > 60.0) return "--:--"
    val totalSec = (paceMinPerKm * 60.0).roundToInt().coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", totalSec / 60, totalSec % 60)
}

private fun workoutIcon(exerciseType: String): ImageVector = when {
    exerciseType.contains("run", ignoreCase = true) -> Icons.AutoMirrored.Filled.DirectionsRun
    exerciseType.contains("walk", ignoreCase = true) -> Icons.AutoMirrored.Filled.DirectionsWalk
    exerciseType.contains("cycl", ignoreCase = true) || exerciseType.contains("bik", ignoreCase = true) -> Icons.AutoMirrored.Filled.DirectionsBike
    exerciseType.contains("hiit", ignoreCase = true) -> Icons.Default.Bolt
    else -> Icons.Default.FitnessCenter
}
