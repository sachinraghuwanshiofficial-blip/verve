package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.healthconnect.HealthConnectRawReport
import com.example.data.healthconnect.HealthSyncSummary
import com.example.data.model.AiChatMessage
import com.example.data.model.DailySummary
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutSession
import com.example.data.repository.HealthRepository
import com.example.service.ActiveWorkoutState
import com.example.service.ActivityKind
import com.example.service.ActivityTrackingService
import com.example.service.WorkoutTrackerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

class VerveViewModel(application: Application) : AndroidViewModel(application) {

    val repository = HealthRepository(application)

    val todaySummary: StateFlow<DailySummary?> = repository.getTodaySummary()
        .map { it ?: repository.getDefaultTodaySummary() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.getDefaultTodaySummary())

    val recentSummaries: StateFlow<List<DailySummary>> = repository.getRecentSummaries(30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayWorkouts: StateFlow<List<WorkoutSession>> = repository.getTodayWorkouts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<AiChatMessage>> = repository.getChatMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isCoachTyping = MutableStateFlow(false)
    val isCoachTyping: StateFlow<Boolean> = _isCoachTyping.asStateFlow()

    private val _hasPermissions = MutableStateFlow(false)
    val hasPermissions: StateFlow<Boolean> = _hasPermissions.asStateFlow()

    private val _isHealthConnectAvailable = MutableStateFlow(repository.healthConnectManager.isHealthConnectAvailable())
    val isHealthConnectAvailable: StateFlow<Boolean> = _isHealthConnectAvailable.asStateFlow()

    private val _syncSummary = MutableStateFlow<HealthSyncSummary?>(null)
    val syncSummary: StateFlow<HealthSyncSummary?> = _syncSummary.asStateFlow()

    private val _userProfile = MutableStateFlow(repository.userProfile)
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    val activeWorkoutState: StateFlow<ActiveWorkoutState> = WorkoutTrackerController.state

    val analyticsSnapshot: StateFlow<com.example.data.engine.VerveAnalyticsSnapshot> = repository.analyticsSnapshot

    private val _rawHealthReport = MutableStateFlow<HealthConnectRawReport?>(null)
    val rawHealthReport: StateFlow<HealthConnectRawReport?> = _rawHealthReport.asStateFlow()

    private val _isInspectingHealthData = MutableStateFlow(false)
    val isInspectingHealthData: StateFlow<Boolean> = _isInspectingHealthData.asStateFlow()

    init {
        checkPermissions()
        refreshData()
    }

    fun checkPermissions() {
        viewModelScope.launch {
            try {
                _isHealthConnectAvailable.value = repository.healthConnectManager.isHealthConnectAvailable()
                _hasPermissions.value = repository.healthConnectManager.hasAnyPermission()
            } catch (e: Exception) {
                _hasPermissions.value = false
            }
        }
    }

    fun onPermissionsResult(granted: Boolean) {
        viewModelScope.launch {
            try {
                _hasPermissions.value = repository.healthConnectManager.hasAnyPermission()
                refreshData()
            } catch (e: Exception) {
                _hasPermissions.value = false
            }
        }
    }

    fun refreshData() {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val result = repository.syncData()
                _syncSummary.value = result
                _hasPermissions.value = repository.healthConnectManager.hasAnyPermission()
            } catch (e: Exception) {
                _syncSummary.value = HealthSyncSummary(
                    isSuccess = false,
                    isLiveHealthConnect = false,
                    message = "Sync failed: ${e.localizedMessage ?: "Unknown error"}"
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun saveManualBiometrics(
        hrv: Double,
        rhr: Int,
        sleepHours: Double,
        steps: Int,
        activeCalories: Int,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                repository.saveManualBiometrics(
                    hrv = hrv,
                    rhr = rhr,
                    sleepHours = sleepHours,
                    steps = steps,
                    activeCalories = activeCalories
                )
                _syncSummary.value = HealthSyncSummary(
                    isSuccess = true,
                    steps = steps.toLong(),
                    totalSleepMinutes = (sleepHours * 60).toInt(),
                    restingHeartRate = rhr,
                    hrvRmssd = hrv,
                    activeCalories = activeCalories.toDouble(),
                    isLiveHealthConnect = true,
                    message = "Manual biometrics saved! Today's Recovery & Strain updated."
                )
                onComplete()
            } catch (e: Exception) {
                // Ignore
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun clearMockDataAndResync(onComplete: (HealthSyncSummary) -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val summary = repository.clearMockDataAndSync()
                _syncSummary.value = summary
                _hasPermissions.value = repository.healthConnectManager.hasAnyPermission()
                onComplete(summary)
            } catch (e: Exception) {
                val err = HealthSyncSummary(
                    isSuccess = false,
                    message = "Clear failed: ${e.message}"
                )
                _syncSummary.value = err
                onComplete(err)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun sendChatMessage(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _isCoachTyping.value = true
            try {
                repository.sendChatMessage(text)
            } catch (e: Exception) {
                // Handle silently
            } finally {
                _isCoachTyping.value = false
            }
        }
    }

    fun deleteAllData(onComplete: () -> Unit) {
        viewModelScope.launch {
            try {
                repository.deleteAllData()
                repository.seedInitialHistoricalData()
            } catch (e: Exception) {
                // Handle silently
            }
            onComplete()
        }
    }

    fun exportData(onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val json = repository.exportDataAsJson()
                onResult(json)
            } catch (e: Exception) {
                onResult("{\"error\": \"Export failed\"}")
            }
        }
    }

    fun updateProfile(newProfile: UserProfile) {
        repository.userProfile = newProfile
        _userProfile.value = newProfile
    }

    fun openHealthConnectSettings(ctx: Context) {
        repository.healthConnectManager.openHealthConnectSettings(ctx)
    }

    fun openHealthConnectPlayStore(ctx: Context) {
        repository.healthConnectManager.openHealthConnectPlayStore(ctx)
    }

    fun selectActivityKind(kind: ActivityKind) {
        WorkoutTrackerController.selectActivityKind(kind)
    }

    fun startTrackedActivity(context: Context, kind: ActivityKind, useGps: Boolean) {
        WorkoutTrackerController.startWorkout(
            kind = kind,
            useGps = useGps,
            weightKg = _userProfile.value.weightKg
        )
        if (useGps) {
            try {
                ActivityTrackingService.start(context)
            } catch (e: Exception) {
                // Fall back to timer + MET tracking if OS blocks background start
            }
        }
    }

    fun toggleWorkoutPause() {
        WorkoutTrackerController.togglePause()
    }

    fun finishTrackedActivity(
        context: Context,
        customTitle: String? = null,
        onComplete: (WorkoutSession?, Boolean) -> Unit
    ) {
        ActivityTrackingService.stop(context)
        val snapshot = WorkoutTrackerController.stopAndReset()
        if (!snapshot.isActive || snapshot.elapsedSeconds < 5L) {
            onComplete(null, false)
            return
        }
        viewModelScope.launch {
            try {
                val startTime = snapshot.startTime ?: Instant.now().minusSeconds(snapshot.elapsedSeconds)
                val endTime = Instant.now()
                val title = customTitle?.takeIf { it.isNotBlank() } ?: "${snapshot.activityKind.label} Session"
                val (workout, syncedToHc) = repository.saveTrackedActivity(
                    title = title,
                    exerciseTypeLabel = snapshot.activityKind.label,
                    exerciseTypeCode = snapshot.activityKind.exerciseTypeCode,
                    startTime = startTime,
                    endTime = endTime,
                    durationSeconds = snapshot.elapsedSeconds,
                    distanceKm = snapshot.distanceKm,
                    activeCalories = snapshot.estimatedActiveCalories,
                    avgSpeedMps = snapshot.avgSpeedMps
                )
                _syncSummary.value = HealthSyncSummary(
                    isSuccess = true,
                    distanceKm = workout.distanceKm,
                    activeCalories = workout.caloriesBurned.toDouble(),
                    workoutsCount = 1,
                    isLiveHealthConnect = syncedToHc,
                    message = if (syncedToHc) {
                        "Saved ${workout.title} (${String.format(java.util.Locale.US, "%.2f", workout.distanceKm)} km) and synced to Health Connect."
                    } else {
                        "Saved ${workout.title} locally to Verve."
                    }
                )
                onComplete(workout, syncedToHc)
            } catch (e: Exception) {
                onComplete(null, false)
            }
        }
    }

    fun discardTrackedActivity(context: Context) {
        ActivityTrackingService.stop(context)
        WorkoutTrackerController.stopAndReset()
    }

    fun loadHealthConnectRawReport() {
        viewModelScope.launch {
            _isInspectingHealthData.value = true
            try {
                _rawHealthReport.value = repository.inspectHealthConnectData()
            } catch (e: Exception) {
                _rawHealthReport.value = HealthConnectRawReport(
                    sdkStatus = "Inspection error: ${e.localizedMessage ?: "Unknown"}",
                    grantedPermissions = emptyList(),
                    missingPermissions = emptyList(),
                    sourceApps = emptyList(),
                    dataTypes = emptyList(),
                    rawJson = "{\"error\": \"${e.localizedMessage ?: "Unable to read Health Connect"}\"}"
                )
            } finally {
                _isInspectingHealthData.value = false
            }
        }
    }
}
