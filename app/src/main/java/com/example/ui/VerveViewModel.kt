package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.healthconnect.HealthConnectRawReport
import com.example.data.healthconnect.HealthSyncSummary
import com.example.data.model.AiChatMessage
import com.example.data.model.DailySummary
import com.example.data.model.DashboardTileId
import com.example.data.model.DashboardViewDensity
import com.example.data.model.DetectedActivityCandidate
import com.example.data.model.MetricCatalog
import com.example.data.model.MetricInfoContent
import com.example.data.model.MetricType
import com.example.data.model.PostWorkoutSummaryData
import com.example.data.model.TodayDashboardConfig
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutSession
import com.example.data.repository.HealthRepository
import com.example.service.ActiveWorkoutState
import com.example.service.ActivityKind
import com.example.service.ActivityTrackingService
import com.example.service.WorkoutTrackerController
import com.example.worker.HealthSyncScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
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

    private val _dashboardConfig = MutableStateFlow(repository.loadDashboardConfig())
    val dashboardConfig: StateFlow<TodayDashboardConfig> = _dashboardConfig.asStateFlow()

    val activeWorkoutState: StateFlow<ActiveWorkoutState> = WorkoutTrackerController.state

    val analyticsSnapshot: StateFlow<com.example.data.engine.VerveAnalyticsSnapshot> = repository.analyticsSnapshot

    private val _rawHealthReport = MutableStateFlow<HealthConnectRawReport?>(null)
    val rawHealthReport: StateFlow<HealthConnectRawReport?> = _rawHealthReport.asStateFlow()

    private val _isInspectingHealthData = MutableStateFlow(false)
    val isInspectingHealthData: StateFlow<Boolean> = _isInspectingHealthData.asStateFlow()

    private val _postWorkoutSummary = MutableStateFlow<PostWorkoutSummaryData?>(null)
    val postWorkoutSummary: StateFlow<PostWorkoutSummaryData?> = _postWorkoutSummary.asStateFlow()

    val lastSyncTimestampMillis: StateFlow<Long?> = repository.lastSyncTimestampMillis
    val pendingDetectedActivity: StateFlow<DetectedActivityCandidate?> = repository.pendingDetectedActivity

    private var liveHrPollJob: Job? = null
    private var realtimeAarMonitorJob: Job? = null

    init {
        HealthSyncScheduler.schedulePeriodicSync(application)
        checkPermissions()
        refreshData()
        startRealtimeAarMonitor()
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
                val hasPerms = repository.healthConnectManager.hasAnyPermission()
                _hasPermissions.value = hasPerms
                if (hasPerms || granted) {
                    HealthSyncScheduler.schedulePeriodicSync(getApplication())
                    startRealtimeAarMonitor()
                }
                refreshData()
            } catch (e: Exception) {
                _hasPermissions.value = false
            }
        }
    }

    private fun startRealtimeAarMonitor() {
        if (realtimeAarMonitorJob?.isActive == true) return
        realtimeAarMonitorJob = viewModelScope.launch {
            while (isActive) {
                if (_hasPermissions.value && !activeWorkoutState.value.isActive) {
                    try {
                        repository.evaluateRealtimeCadenceAndHeartRate(triggerNotification = true)
                    } catch (_: Exception) {
                        // Safe no-op if background read isn't available yet
                    }
                }
                delay(60_000L)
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
        refreshData()
    }

    fun setDashboardViewDensity(density: DashboardViewDensity) {
        val updated = _dashboardConfig.value.copy(viewDensity = density)
        _dashboardConfig.value = updated
        repository.saveDashboardConfig(updated)
    }

    fun addDashboardTile(tile: DashboardTileId) {
        val updated = _dashboardConfig.value.withTileAdded(tile)
        _dashboardConfig.value = updated
        repository.saveDashboardConfig(updated)
    }

    fun removeDashboardTile(tile: DashboardTileId) {
        val updated = _dashboardConfig.value.withTileRemoved(tile)
        _dashboardConfig.value = updated
        repository.saveDashboardConfig(updated)
    }

    fun moveDashboardTile(fromIndex: Int, toIndex: Int) {
        val updated = _dashboardConfig.value.withTileMoved(fromIndex, toIndex)
        _dashboardConfig.value = updated
        repository.saveDashboardConfig(updated)
    }

    fun resetDashboardDefaults() {
        val updated = TodayDashboardConfig()
        _dashboardConfig.value = updated
        repository.saveDashboardConfig(updated)
    }

    fun buildMetricInfo(type: MetricType): MetricInfoContent {
        val current = todaySummary.value ?: repository.getDefaultTodaySummary()
        return MetricCatalog.buildInfo(
            type = type,
            summary = current,
            analytics = analyticsSnapshot.value,
            history = recentSummaries.value,
            profile = userProfile.value
        )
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
        val profile = _userProfile.value
        val rhr = todaySummary.value?.restingHeartRate ?: profile.baselineRestingHeartRate
        WorkoutTrackerController.startWorkout(
            kind = kind,
            useGps = useGps,
            weightKg = profile.weightKg,
            restingHeartRate = rhr,
            maxHeartRate = profile.estimatedMaxHeartRate,
            biologicalSex = profile.biologicalSex
        )
        startLiveHrPolling()
        if (useGps) {
            try {
                ActivityTrackingService.start(context)
            } catch (e: Exception) {
                // Fall back to timer + MET tracking if OS blocks background start
            }
        }
    }

    private fun startLiveHrPolling() {
        liveHrPollJob?.cancel()
        liveHrPollJob = viewModelScope.launch {
            while (isActive) {
                val st = activeWorkoutState.value
                if (!st.isActive) break
                if (!st.isPaused && _hasPermissions.value) {
                    val bpm = repository.pollLatestHeartRateBpm()
                    if (bpm != null) {
                        WorkoutTrackerController.onLiveHeartRateSample(bpm)
                    }
                }
                delay(12_000L)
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
        liveHrPollJob?.cancel()
        liveHrPollJob = null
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
                    avgSpeedMps = snapshot.avgSpeedMps,
                    elevationGainMeters = snapshot.elevationGainMeters,
                    splits = snapshot.kmSplits,
                    recordedZoneDistribution = snapshot.zoneDistributionMinutes,
                    recordedAvgHr = snapshot.currentHeartRateBpm.takeIf { it > 45 },
                    recordedTrimp = snapshot.liveTrimp
                )
                val postSummary = repository.buildPostWorkoutSummary(
                    workout = workout,
                    durationSeconds = snapshot.elapsedSeconds,
                    syncedToHealthConnect = syncedToHc
                )
                _postWorkoutSummary.value = postSummary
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

    fun openSavedWorkoutSummary(workout: WorkoutSession, onReady: () -> Unit) {
        viewModelScope.launch {
            val durSec = java.time.temporal.ChronoUnit.SECONDS.between(workout.startTime, workout.endTime)
                .coerceAtLeast((workout.durationMinutes * 60).toLong())
            _postWorkoutSummary.value = repository.buildPostWorkoutSummary(
                workout = workout,
                durationSeconds = durSec,
                syncedToHealthConnect = workout.id.startsWith("hc_")
            )
            onReady()
        }
    }

    fun discardTrackedActivity(context: Context) {
        liveHrPollJob?.cancel()
        liveHrPollJob = null
        ActivityTrackingService.stop(context)
        WorkoutTrackerController.stopAndReset()
    }

    fun openDetectedActivityReview(candidateId: String? = null, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val candidate = repository.loadPendingCandidateById(candidateId)
                ?: repository.pendingDetectedActivity.value
                ?: return@launch
            _postWorkoutSummary.value = repository.buildPostWorkoutReviewSummary(candidate)
            onReady(candidate.id)
        }
    }

    fun confirmAutoDetectedWorkout(
        editedTitle: String,
        editedExerciseType: String,
        editedDistanceKm: Double,
        editedCalories: Int,
        onComplete: (WorkoutSession?, Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val candidate = repository.pendingDetectedActivity.value
                ?: repository.loadPendingCandidateById(_postWorkoutSummary.value?.detectedCandidateId)
            if (candidate == null) {
                onComplete(null, false)
                return@launch
            }
            try {
                val (saved, syncedToHc) = repository.confirmDetectedActivity(
                    candidate = candidate,
                    editedTitle = editedTitle,
                    editedExerciseType = editedExerciseType,
                    editedDistanceKm = editedDistanceKm,
                    editedCalories = editedCalories
                )
                _postWorkoutSummary.value = repository.buildPostWorkoutSummary(
                    workout = saved,
                    durationSeconds = candidate.durationSeconds,
                    syncedToHealthConnect = syncedToHc
                )
                _syncSummary.value = HealthSyncSummary(
                    isSuccess = true,
                    distanceKm = saved.distanceKm,
                    activeCalories = saved.caloriesBurned.toDouble(),
                    workoutsCount = 1,
                    isLiveHealthConnect = syncedToHc,
                    message = "Confirmed ${saved.title} (${saved.durationMinutes}m)."
                )
                onComplete(saved, syncedToHc)
            } catch (e: Exception) {
                onComplete(null, false)
            }
        }
    }

    fun discardAutoDetectedWorkout(onComplete: () -> Unit) {
        viewModelScope.launch {
            val candidate = repository.pendingDetectedActivity.value
                ?: repository.loadPendingCandidateById(_postWorkoutSummary.value?.detectedCandidateId)
            if (candidate != null) {
                repository.discardDetectedActivity(candidate)
            }
            if (_postWorkoutSummary.value?.isAutoDetectedReview == true) {
                _postWorkoutSummary.value = null
            }
            onComplete()
        }
    }

    fun triggerPreviewDetectedActivity(candidate: DetectedActivityCandidate, postNotification: Boolean = false) {
        repository.triggerDetectedActivityCandidateForPreview(candidate, postNotification)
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
