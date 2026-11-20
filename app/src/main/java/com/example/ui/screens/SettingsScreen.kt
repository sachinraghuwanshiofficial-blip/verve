package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.example.data.model.SyncStatusFormatter
import com.example.ui.VerveViewModel
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceCard
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.YellowModerate

@Composable
fun SettingsScreen(
    viewModel: VerveViewModel,
    onNavigateBack: () -> Unit,
    onOpenOnboarding: (() -> Unit)? = null,
    onOpenHealthInspector: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hasPermissions by viewModel.hasPermissions.collectAsState()
    val isHealthConnectAvailable by viewModel.isHealthConnectAvailable.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val todaySummary by viewModel.todaySummary.collectAsState()
    val syncSummary by viewModel.syncSummary.collectAsState()
    val lastSyncMillis by viewModel.lastSyncTimestampMillis.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showManualEntryDialog by remember { mutableStateOf(false) }
    var exportedJsonPreview by remember { mutableStateOf<String?>(null) }
    var showUnavailableDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        viewModel.onPermissionsResult(granted.isNotEmpty())
    }

    val handlePermissionRequest = {
        try {
            if (viewModel.repository.healthConnectManager.isHealthConnectAvailable()) {
                permissionLauncher.launch(viewModel.repository.healthConnectManager.getPermissionsToRequest())
            } else {
                showUnavailableDialog = true
            }
        } catch (e: Throwable) {
            showUnavailableDialog = true
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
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
                    text = "Settings & Integrations",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Personal Profile & Calculated Physiological Baselines Card
        item {
            val heightStr = if (userProfile.preferImperialHeight) {
                val totalInches = kotlin.math.round(userProfile.heightCm / 2.54).toInt()
                "${totalInches / 12}' ${totalInches % 12}\""
            } else {
                "${userProfile.heightCm.toInt()} cm"
            }
            val weightStr = if (userProfile.preferImperialWeight) {
                "${kotlin.math.round(userProfile.weightKg * 2.20462).toInt()} lbs"
            } else {
                String.format(java.util.Locale.US, "%.1f kg", userProfile.weightKg)
            }
            val sleepNeedMins = userProfile.referenceNorms.sleepNeedMinutes
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("settings_profile_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Personal Profile & Baselines",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${userProfile.safeAge} yrs • ${userProfile.biologicalSex.label} • $heightStr • $weightStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(DarkSurfaceElevated)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Goal: ${userProfile.primaryGoal.label}  •  Max HR ${userProfile.estimatedMaxHeartRate} bpm  •  BMR ${userProfile.bmrKcal} kcal  •  Active Target ${userProfile.dailyActiveCalorieTarget} kcal  •  Sleep Need ${sleepNeedMins / 60}h ${sleepNeedMins % 60}m",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = RecoveryGreen
                        )
                    }

                    if (onOpenOnboarding != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onOpenOnboarding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_button")
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Personal Profile & Goals")
                        }
                    }
                }
            }
        }

        // Live Data Source & Health Connect Integration Card
        item {
            val isLive = todaySummary?.isLiveHealthConnect == true
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF3B82F6).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Health Connect",
                                    tint = Color(0xFF60A5FA),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Android Health Connect",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isLive) "Streaming Live Data" else if (hasPermissions) "Connected • Waiting for sync" else "Not Connected (Sample Mode)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isLive) RecoveryGreen else if (hasPermissions) YellowModerate else StrainOrange
                                )
                            }
                        }

                        if (isLive) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Active",
                                tint = RecoveryGreen,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Verve reads overnight HRV, resting HR, sleep sessions, and workout metrics directly from Health Connect. Any wearable synced to Health Connect (Fitbit, Pixel Watch, Samsung Galaxy Watch, Garmin, Whoop, Oura) syncs automatically.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (syncSummary != null && syncSummary?.message?.isNotBlank() == true) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val bgStatus = SyncStatusFormatter.formatRelativeSyncTime(
                            lastSyncMillis = lastSyncMillis,
                            isSyncing = isSyncing
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(DarkSurfaceElevated)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Background Sync: Every 30 min • $bgStatus\nStatus: ${syncSummary?.message}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 16.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (!hasPermissions) {
                        Button(
                            onClick = { handlePermissionRequest() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("connect_health_connect_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                        ) {
                            Text("Grant Health Connect Permissions")
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    viewModel.refreshData()
                                    Toast.makeText(context, "Syncing Health Connect...", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                            ) {
                                Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sync Now")
                            }

                            OutlinedButton(
                                onClick = { handlePermissionRequest() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Permissions")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showManualEntryDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Manual Entry")
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.openHealthConnectSettings(context)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open App")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onOpenHealthInspector,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_health_inspector_button")
                    ) {
                        Icon(imageVector = Icons.Default.HealthAndSafety, contentDescription = "Inspect Raw Data", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Inspect Raw Google Health Data (JSON)")
                    }
                }
            }
        }

        // Fitbit & Wearable Setup Guide Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "How to Sync Fitbit & Wearables",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "1. Open the Fitbit or Google Fit app on this device.\n2. Tap Profile -> Settings -> Health Connect.\n3. Allow all read & write permissions (HRV, RHR, Sleep, Steps, Distance, Calories, Workouts).\n4. Live activities tracked in Verve (Running, Walking, Cycling) also write back to Health Connect automatically.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Privacy & Local Storage
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = "Privacy",
                            tint = RecoveryGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Privacy & Local Data Architecture",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "• On-Device Storage: Your physiological metrics are stored strictly inside your phone's encrypted Room SQLite database and never sold to third-party ad brokers.\n• AI Processing: Biometrics used for the AI Coach are anonymized.\n• Right to Erasure: Permanently delete all local data at any time.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AI Coach Biometric Context",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = userProfile.aiDataSharingConsent,
                            onCheckedChange = { checked ->
                                viewModel.updateProfile(userProfile.copy(aiDataSharingConsent = checked))
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = RecoveryGreen)
                        )
                    }
                }
            }
        }

        // Medical Disclaimer Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceElevated)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.HealthAndSafety,
                        contentDescription = "Medical Disclaimer",
                        tint = StrainOrange,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Medical Disclaimer: Verve is a sports fitness and wellness companion. It is not a medical device, does not diagnose, treat, or prevent any illness, and should never substitute for professional medical care.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Data Management (Export & Erasure)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Data Management",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedButton(
                        onClick = {
                            viewModel.exportData { json ->
                                exportedJsonPreview = json
                                Toast.makeText(context, "Exported JSON generated!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Download, contentDescription = "Export")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Biometrics (JSON)")
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            viewModel.clearMockDataAndResync { summary ->
                                Toast.makeText(context, "Sample data cleared. Synced live data.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Clear Mock Data")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Sample Data & Resync Live")
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { showDeleteConfirmDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_data_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = StrainRed.copy(alpha = 0.85f))
                    ) {
                        Icon(imageVector = Icons.Default.DeleteForever, contentDescription = "Delete")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Delete All Stored Data")
                    }
                }
            }
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Permanently Delete Data?") },
            text = { Text("This will erase all cached recovery, strain, sleep history, and AI coach messages from this device. Fresh baseline calibration will restart.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAllData {
                            showDeleteConfirmDialog = false
                            Toast.makeText(context, "All local data erased", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Delete", color = StrainRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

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
            title = { Text("Health Connect Setup") },
            text = {
                Text(
                    text = "Health Connect allows Verve to sync with Fitbit, Google Fit, and other wearable devices.\n\nYou can install it from Google Play, or enter your wearable stats manually.",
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
                    Text("Get from Play Store")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showUnavailableDialog = false
                    showManualEntryDialog = true
                }) {
                    Text("Manual Entry")
                }
            }
        )
    }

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
                Text("Log Wearable Biometrics", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Enter your wearable device numbers to immediately calculate your Recovery, Strain, and Sleep scores:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = inputHrv,
                        onValueChange = { inputHrv = it },
                        label = { Text("Overnight HRV (ms)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = inputRhr,
                        onValueChange = { inputRhr = it },
                        label = { Text("Resting Heart Rate (bpm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = inputSleepHours,
                        onValueChange = { inputSleepHours = it },
                        label = { Text("Sleep Duration (hours, e.g. 7.5)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))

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

    if (exportedJsonPreview != null) {
        AlertDialog(
            onDismissRequest = { exportedJsonPreview = null },
            title = { Text("Exported Data") },
            text = {
                Text(
                    text = exportedJsonPreview?.take(500) + "...\n(Export complete)",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { exportedJsonPreview = null }) {
                    Text("Close")
                }
            }
        )
    }
}
