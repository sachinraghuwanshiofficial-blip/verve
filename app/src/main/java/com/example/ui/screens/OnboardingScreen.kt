package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.example.R
import com.example.data.model.BiologicalSex
import com.example.data.model.PrimaryGoal
import com.example.ui.VerveViewModel
import com.example.ui.theme.BevelBorder
import com.example.ui.theme.BevelCanvas
import com.example.ui.theme.BevelCard
import com.example.ui.theme.BevelCardInner
import com.example.ui.theme.BevelRecoveryEmerald
import com.example.ui.theme.BevelSleepCyan
import com.example.ui.theme.BevelSleepIndigo
import com.example.ui.theme.BevelStrainAmber
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun OnboardingScreen(
    viewModel: VerveViewModel,
    onCompleteOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isHealthConnectAvailable by viewModel.isHealthConnectAvailable.collectAsState()
    val hasPermissions by viewModel.hasPermissions.collectAsState()
    val existingProfile by viewModel.userProfile.collectAsState()

    var currentStep by remember { mutableIntStateOf(0) } // 0, 1, 2
    var age by remember(existingProfile) { mutableIntStateOf(existingProfile.safeAge) }
    var sex by remember(existingProfile) { mutableStateOf(existingProfile.biologicalSex) }
    var heightCm by remember(existingProfile) { mutableDoubleStateOf(existingProfile.heightCm) }
    var weightKg by remember(existingProfile) { mutableDoubleStateOf(existingProfile.weightKg) }
    var preferImperialHeight by remember(existingProfile) { mutableStateOf(existingProfile.preferImperialHeight) }
    var preferImperialWeight by remember(existingProfile) { mutableStateOf(existingProfile.preferImperialWeight) }
    var selectedGoal by remember(existingProfile) { mutableStateOf(existingProfile.primaryGoal) }

    val draftProfile = remember(age, sex, heightCm, weightKg, selectedGoal, preferImperialHeight, preferImperialWeight) {
        existingProfile.copy(
            age = age,
            biologicalSex = sex,
            heightCm = heightCm,
            weightKg = weightKg,
            primaryGoal = selectedGoal,
            targetSleepNeedMinutes = (selectedGoal.recommendedSleepHours * 60).roundToInt(),
            preferImperialHeight = preferImperialHeight,
            preferImperialWeight = preferImperialWeight,
            hasCompletedOnboarding = true
        )
    }

    val saveProfileAndContinue = {
        viewModel.updateProfile(draftProfile)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        saveProfileAndContinue()
        viewModel.onPermissionsResult(granted.isNotEmpty())
        onCompleteOnboarding()
    }

    val finishAndConnect = {
        saveProfileAndContinue()
        try {
            if (isHealthConnectAvailable && !hasPermissions) {
                permissionLauncher.launch(viewModel.repository.healthConnectManager.permissions)
            } else {
                onCompleteOnboarding()
            }
        } catch (e: Exception) {
            onCompleteOnboarding()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BevelCanvas)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .testTag("onboarding_screen"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            // Top Header + Progress Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentStep > 0) {
                    IconButton(
                        onClick = { currentStep-- },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("onboarding_back_step")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous Step",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "STEP ${currentStep + 1} OF 3",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = BevelSleepCyan
                    )
                    Text(
                        text = "Personalize Verve",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (existingProfile.hasCompletedOnboarding) {
                    TextButton(
                        onClick = onCompleteOnboarding,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Close", color = TextSecondary)
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { (currentStep + 1) / 3f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = BevelSleepCyan,
                trackColor = BevelBorder
            )

            Spacer(modifier = Modifier.height(22.dp))

            when (currentStep) {
                0 -> {
                    // Step 1: Age & Biological Sex
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(BevelCard),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_app_foreground),
                                contentDescription = "Verve Logo",
                                modifier = Modifier.size(60.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Tell us about your physiology",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Used to compute your personalized Max HR, HR Zones, HRV norms, and resting metabolism.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Age selector card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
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
                                Text(
                                    text = "Age",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$age years",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = BevelSleepCyan,
                                    modifier = Modifier.testTag("onboarding_age_value")
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Slider(
                                value = age.toFloat(),
                                onValueChange = { age = it.roundToInt().coerceIn(13, 95) },
                                valueRange = 13f..95f,
                                colors = SliderDefaults.colors(
                                    thumbColor = BevelSleepCyan,
                                    activeTrackColor = BevelSleepCyan,
                                    inactiveTrackColor = BevelBorder
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                OutlinedButton(
                                    onClick = { age = (age - 1).coerceAtLeast(13) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("onboarding_age_minus")
                                ) { Text("-1 yr") }
                                Text(
                                    text = "Est. Max HR: ${draftProfile.estimatedMaxHeartRate} bpm",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = BevelStrainAmber,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                OutlinedButton(
                                    onClick = { age = (age + 1).coerceAtMost(95) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("onboarding_age_plus")
                                ) { Text("+1 yr") }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Biological Sex cards
                    Text(
                        text = "BIOLOGICAL SEX",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.1.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BiologicalSex.entries.forEach { option ->
                            val isSelected = sex == option
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { sex = option }
                                    .testTag("onboarding_sex_${option.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) BevelRecoveryEmerald.copy(alpha = 0.18f) else BevelCard,
                                border = BorderStroke(1.dp, if (isSelected) BevelRecoveryEmerald else BevelBorder)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) BevelRecoveryEmerald else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Step 2: Height (cm or ft/in) & Weight (kg or lbs)
                    Text(
                        text = "Body Measurements",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Powers Mifflin-St Jeor Basal Metabolic Rate (BMR) and accurate calorie targets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Height Card with cm vs ft/in toggle
                    Card(
                        modifier = Modifier.fillMaxWidth(),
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
                                Text(
                                    text = "Height",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                UnitToggleRow(
                                    leftLabel = "cm",
                                    rightLabel = "ft / in",
                                    isRightSelected = preferImperialHeight,
                                    onSelectRight = { preferImperialHeight = it },
                                    testTagPrefix = "height_unit"
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val heightDisplay = if (preferImperialHeight) {
                                val totalInches = (heightCm / 2.54).roundToInt()
                                "${totalInches / 12}' ${totalInches % 12}\""
                            } else {
                                "${heightCm.roundToInt()} cm"
                            }
                            Text(
                                text = heightDisplay,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = BevelSleepCyan
                            )
                            Slider(
                                value = heightCm.toFloat(),
                                onValueChange = { heightCm = it.roundToInt().toDouble().coerceIn(120.0, 225.0) },
                                valueRange = 120f..225f,
                                colors = SliderDefaults.colors(
                                    thumbColor = BevelSleepCyan,
                                    activeTrackColor = BevelSleepCyan,
                                    inactiveTrackColor = BevelBorder
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Weight Card with kg vs lbs toggle
                    Card(
                        modifier = Modifier.fillMaxWidth(),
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
                                Text(
                                    text = "Weight",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                UnitToggleRow(
                                    leftLabel = "kg",
                                    rightLabel = "lbs",
                                    isRightSelected = preferImperialWeight,
                                    onSelectRight = { preferImperialWeight = it },
                                    testTagPrefix = "weight_unit"
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val weightDisplay = if (preferImperialWeight) {
                                "${(weightKg * 2.20462).roundToInt()} lbs"
                            } else {
                                String.format(Locale.US, "%.1f kg", weightKg)
                            }
                            Text(
                                text = weightDisplay,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = BevelRecoveryEmerald
                            )
                            Slider(
                                value = weightKg.toFloat(),
                                onValueChange = { weightKg = ((it * 2).roundToInt() / 2.0).coerceIn(35.0, 200.0) },
                                valueRange = 35f..200f,
                                colors = SliderDefaults.colors(
                                    thumbColor = BevelRecoveryEmerald,
                                    activeTrackColor = BevelRecoveryEmerald,
                                    inactiveTrackColor = BevelBorder
                                )
                            )
                        }
                    }
                }

                else -> {
                    // Step 3: Primary Goal + Personalized Physiological Summary
                    Text(
                        text = "Primary Goal",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tailors your sleep target, active calorie goal, and AI Coach guidance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    PrimaryGoal.entries.forEach { goal ->
                        val isSelected = selectedGoal == goal
                        val goalIcon = when (goal) {
                            PrimaryGoal.BUILD_FITNESS -> Icons.Default.FitnessCenter
                            PrimaryGoal.IMPROVE_SLEEP -> Icons.Default.NightlightRound
                            PrimaryGoal.DAILY_WELLNESS -> Icons.Default.Favorite
                            PrimaryGoal.WEIGHT_MANAGEMENT -> Icons.Default.LocalFireDepartment
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedGoal = goal }
                                .testTag("onboarding_goal_${goal.name.lowercase()}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) BevelSleepIndigo.copy(alpha = 0.16f) else BevelCard,
                            border = BorderStroke(1.dp, if (isSelected) BevelSleepIndigo else BevelBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = goalIcon,
                                    contentDescription = goal.label,
                                    tint = if (isSelected) BevelSleepIndigo else TextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = goal.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = goal.subtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = TextSecondary
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = BevelSleepIndigo,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Personalized Baselines Preview Card
                    val norms = draftProfile.referenceNorms
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_baselines_preview"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = BevelCard),
                        border = BorderStroke(1.dp, BevelRecoveryEmerald.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = BevelRecoveryEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Your Calculated Baselines",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = BevelRecoveryEmerald
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BaselinePill("Max HR", "${draftProfile.estimatedMaxHeartRate} bpm", Modifier.weight(1f))
                                BaselinePill("BMR", "${draftProfile.bmrKcal} kcal", Modifier.weight(1f))
                                BaselinePill("Active Target", "${draftProfile.dailyActiveCalorieTarget} kcal", Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BaselinePill("HRV Norm", "${norms.hrvMinMs.toInt()}–${norms.hrvMaxMs.toInt()} ms", Modifier.weight(1f))
                                BaselinePill("RHR Norm", "${norms.rhrMinBpm}–${norms.rhrMaxBpm} bpm", Modifier.weight(1f))
                                BaselinePill("Sleep Need", "${norms.sleepNeedMinutes / 60}h ${norms.sleepNeedMinutes % 60}m", Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Bottom Action Buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (currentStep < 2) {
                Button(
                    onClick = { currentStep++ },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("onboarding_next_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BevelSleepCyan)
                ) {
                    Text(
                        text = "Continue",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.Black
                    )
                }
            } else {
                Button(
                    onClick = { finishAndConnect() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("onboarding_connect_health_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BevelRecoveryEmerald)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasPermissions) "Save Profile & Continue" else "Save & Connect Health Connect",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.Black
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                TextButton(
                    onClick = {
                        saveProfileAndContinue()
                        onCompleteOnboarding()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("onboarding_explore_demo_button")
                ) {
                    Text(
                        text = "Save Profile & Explore App",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Verve is for fitness and wellness tracking only, not a medical device.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = TextTertiary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun UnitToggleRow(
    leftLabel: String,
    rightLabel: String,
    isRightSelected: Boolean,
    onSelectRight: (Boolean) -> Unit,
    testTagPrefix: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BevelCardInner)
            .padding(3.dp)
    ) {
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onSelectRight(false) }
                .testTag("${testTagPrefix}_left"),
            color = if (!isRightSelected) BevelSleepCyan else Color.Transparent
        ) {
            Text(
                text = leftLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (!isRightSelected) Color.Black else TextSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onSelectRight(true) }
                .testTag("${testTagPrefix}_right"),
            color = if (isRightSelected) BevelSleepCyan else Color.Transparent
        ) {
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isRightSelected) Color.Black else TextSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun BaselinePill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(end = 6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextTertiary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
