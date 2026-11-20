package com.example.data.repository

import android.content.Context
import androidx.health.connect.client.records.SleepSessionRecord
import com.example.data.ai.GeminiCoachService
import com.example.data.engine.ActivityRecognitionEngine
import com.example.data.engine.HealthConnectAnalyticsEngine
import com.example.data.engine.RecoveryEngine
import com.example.data.engine.SleepEngine
import com.example.data.engine.StrainEngine
import com.example.data.engine.VerveAnalyticsSnapshot
import com.example.data.healthconnect.HealthConnectManager
import com.example.data.healthconnect.HealthConnectRawReport
import com.example.data.healthconnect.HealthSyncSummary
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DailySummaryEntity
import com.example.data.local.VerveDatabase
import com.example.data.local.WorkoutEntity
import com.example.data.model.AiChatMessage
import com.example.data.model.BiologicalSex
import com.example.data.model.DailySummary
import com.example.data.model.DashboardTileId
import com.example.data.model.DashboardViewDensity
import com.example.data.model.DetectedActivityCandidate
import com.example.data.model.DetectedActivitySerializer
import com.example.data.model.HeartRateZoneDistribution
import com.example.data.model.KilometerSplit
import com.example.data.model.MessageSender
import com.example.data.model.PostWorkoutSummaryData
import com.example.data.model.PrimaryGoal
import com.example.data.model.SleepTimelineSerializer
import com.example.data.model.TodayDashboardConfig
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutHistoricalComparison
import com.example.data.model.WorkoutSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.random.Random

class HealthRepository(
    private val context: Context,
    val database: VerveDatabase = VerveDatabase.getInstance(context),
    val healthConnectManager: HealthConnectManager = HealthConnectManager(context),
    val geminiCoachService: GeminiCoachService = GeminiCoachService()
) {
    private val dailySummaryDao = database.dailySummaryDao()
    private val workoutDao = database.workoutDao()
    private val chatMessageDao = database.chatMessageDao()

    private val prefs = context.getSharedPreferences("verve_user_prefs", Context.MODE_PRIVATE)

    init {
        refreshPersistedSyncState()
    }

    val lastSyncTimestampMillis: StateFlow<Long?> = SyncStateBus.lastSyncMillis.asStateFlow()
    val pendingDetectedActivity: StateFlow<DetectedActivityCandidate?> = SyncStateBus.pendingCandidate.asStateFlow()

    fun refreshPersistedSyncState() {
        val ts = prefs.getLong(KEY_LAST_SYNC_MILLIS, 0L).takeIf { it > 0L }
        SyncStateBus.lastSyncMillis.value = ts
        val rawCandidate = prefs.getString(KEY_PENDING_AAR_JSON, null)
        SyncStateBus.pendingCandidate.value = DetectedActivitySerializer.decode(rawCandidate)
    }

    fun recordSyncTimestamp(timestampMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_SYNC_MILLIS, timestampMillis).apply()
        SyncStateBus.lastSyncMillis.value = timestampMillis
    }

    private fun setPendingDetectedActivity(candidate: DetectedActivityCandidate?) {
        if (candidate == null) {
            prefs.edit().remove(KEY_PENDING_AAR_JSON).apply()
        } else {
            prefs.edit().putString(KEY_PENDING_AAR_JSON, DetectedActivitySerializer.encode(candidate)).apply()
        }
        SyncStateBus.pendingCandidate.value = candidate
    }

    fun loadPendingCandidateById(candidateId: String?): DetectedActivityCandidate? {
        refreshPersistedSyncState()
        val current = SyncStateBus.pendingCandidate.value
        return if (candidateId == null || current?.id == candidateId) current else null
    }

    private fun getDismissedAarStartSeconds(): Set<Long> {
        val raw = prefs.getStringSet(KEY_DISMISSED_AAR_STARTS, emptySet()) ?: emptySet()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    private fun markAarWindowHandled(startEpochSecond: Long) {
        val existing = prefs.getStringSet(KEY_DISMISSED_AAR_STARTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        existing.add(startEpochSecond.toString())
        // Keep last 40 entries bounded
        val bounded = existing.mapNotNull { it.toLongOrNull() }.sortedDescending().take(40).map { it.toString() }.toSet()
        prefs.edit().putStringSet(KEY_DISMISSED_AAR_STARTS, bounded).apply()
    }

    var userProfile: UserProfile = loadUserProfile()
        set(value) {
            field = value
            saveUserProfile(value)
        }

    private fun loadUserProfile(): UserProfile {
        val sexStr = prefs.getString("biological_sex", BiologicalSex.MALE.name) ?: BiologicalSex.MALE.name
        val goalStr = prefs.getString("primary_goal", PrimaryGoal.DAILY_WELLNESS.name) ?: PrimaryGoal.DAILY_WELLNESS.name
        val sex = runCatching { BiologicalSex.valueOf(sexStr) }.getOrDefault(BiologicalSex.MALE)
        val goal = runCatching { PrimaryGoal.valueOf(goalStr) }.getOrDefault(PrimaryGoal.DAILY_WELLNESS)
        val hasOnboarded = prefs.getBoolean("has_completed_onboarding", false)
        return UserProfile(
            age = prefs.getInt("age", 29).coerceIn(13, 100),
            biologicalSex = sex,
            weightKg = prefs.getFloat("weight_kg", 72.0f).toDouble().coerceIn(30.0, 250.0),
            heightCm = prefs.getFloat("height_cm", 178.0f).toDouble().coerceIn(100.0, 240.0),
            primaryGoal = goal,
            targetSleepNeedMinutes = prefs.getInt("sleep_need_mins", (goal.recommendedSleepHours * 60).toInt()),
            hasCompletedOnboarding = hasOnboarded,
            preferImperialHeight = prefs.getBoolean("prefer_imperial_height", false),
            preferImperialWeight = prefs.getBoolean("prefer_imperial_weight", false),
            aiDataSharingConsent = prefs.getBoolean("ai_data_sharing_consent", true)
        )
    }

    private fun saveUserProfile(profile: UserProfile) {
        prefs.edit()
            .putInt("age", profile.safeAge)
            .putString("biological_sex", profile.biologicalSex.name)
            .putFloat("weight_kg", profile.weightKg.toFloat())
            .putFloat("height_cm", profile.heightCm.toFloat())
            .putString("primary_goal", profile.primaryGoal.name)
            .putInt("sleep_need_mins", profile.referenceNorms.sleepNeedMinutes)
            .putBoolean("has_completed_onboarding", profile.hasCompletedOnboarding)
            .putBoolean("prefer_imperial_height", profile.preferImperialHeight)
            .putBoolean("prefer_imperial_weight", profile.preferImperialWeight)
            .putBoolean("ai_data_sharing_consent", profile.aiDataSharingConsent)
            .apply()
    }

    fun loadDashboardConfig(): TodayDashboardConfig {
        val rawTiles = prefs.getString("today_dashboard_tiles", null)
        val densityName = prefs.getString("today_dashboard_density", DashboardViewDensity.STANDARD.name)
        val density = runCatching {
            DashboardViewDensity.valueOf(densityName ?: DashboardViewDensity.STANDARD.name)
        }.getOrDefault(DashboardViewDensity.STANDARD)
        return TodayDashboardConfig(
            activeTiles = TodayDashboardConfig.decodeTileKeys(rawTiles),
            viewDensity = density
        )
    }

    fun saveDashboardConfig(config: TodayDashboardConfig) {
        prefs.edit()
            .putString("today_dashboard_tiles", TodayDashboardConfig.encodeTileKeys(config.activeTiles))
            .putString("today_dashboard_density", config.viewDensity.name)
            .apply()
    }

    private val _analyticsSnapshot = MutableStateFlow(buildStarterAnalytics(LocalDate.now()))
    val analyticsSnapshot: StateFlow<VerveAnalyticsSnapshot> = _analyticsSnapshot.asStateFlow()

    fun getDefaultTodaySummary(): DailySummary {
        val today = LocalDate.now()
        return generateStarterDay(today, 0, userProfile)
    }

    private fun buildStarterAnalytics(date: LocalDate): VerveAnalyticsSnapshot {
        val preview = HealthConnectAnalyticsEngine.generateVerifiedPreviewBundle(date, userProfile.estimatedMaxHeartRate)
        val starterSummaries = (6 downTo 0).map { offset ->
            generateStarterDay(date.minusDays(offset.toLong()), offset, userProfile)
        }
        val todayStarter = starterSummaries.last()
        val (energyCurve, workoutMarkers) = HealthConnectAnalyticsEngine.computeEnergyBankTrajectory(
            startRecoveryPercent = todayStarter.recoveryScore,
            date = date,
            hrSamples = preview.hrSamples,
            workouts = preview.workouts,
            restingHeartRate = preview.restingHr,
            maxHeartRate = userProfile.estimatedMaxHeartRate,
            activeCalories = preview.activeCalories
        )
        val healthMonitor = HealthConnectAnalyticsEngine.computeHealthMonitor(
            currentHrv = preview.hrvRmssd,
            currentRhr = preview.restingHr,
            currentRr = preview.respiratoryRate,
            currentSpo2 = preview.spo2,
            history7d = starterSummaries
        )
        val stressBreakdown = HealthConnectAnalyticsEngine.classifyStressAndMovement(
            date = date,
            hrSamples = preview.hrSamples,
            timedSteps = preview.timedSteps,
            workouts = preview.workouts,
            sleepStartMillis = preview.sleepSession.startTime.toEpochMilli(),
            sleepEndMillis = preview.sleepSession.endTime.toEpochMilli(),
            restingHeartRate = preview.restingHr
        )
        val sleepConsistency = HealthConnectAnalyticsEngine.computeSleepConsistency(
            summaries7d = starterSummaries,
            sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes
        )
        val cardioAcwr = HealthConnectAnalyticsEngine.computeTrainingStatus(
            acute7dLoad = todayStarter.acuteCardioLoad,
            chronic28dLoad = todayStarter.chronicCardioLoad,
            workouts = preview.workouts,
            totalDailyStrain = todayStarter.strainScore
        )
        return VerveAnalyticsSnapshot(
            date = date,
            energyTrajectory = energyCurve,
            workoutMarkers = workoutMarkers,
            currentEnergyPercent = energyCurve.lastOrNull()?.energyPercent ?: todayStarter.recoveryScore,
            healthMonitorVitals = healthMonitor,
            stressBreakdown = stressBreakdown,
            sleepConsistency = sleepConsistency,
            cardioAcwr = cardioAcwr,
            isSampleSeeded = true,
            todayHrSamples = preview.hrSamples
        )
    }

    fun getTodaySummary(): Flow<DailySummary?> {
        val today = LocalDate.now()
        return dailySummaryDao.getSummaryForDate(today).map { it?.toDomain() }
    }

    fun getRecentSummaries(limit: Int = 30): Flow<List<DailySummary>> {
        return dailySummaryDao.getRecentSummaries(limit).map { list -> list.map { it.toDomain() } }
    }

    fun getTodayWorkouts(): Flow<List<WorkoutSession>> {
        val today = LocalDate.now()
        return workoutDao.getWorkoutsForDate(today).map { list -> list.map { it.toDomain() } }
    }

    fun getChatMessages(): Flow<List<AiChatMessage>> {
        return chatMessageDao.getAllMessages().map { list -> list.map { it.toDomain() } }
    }

    suspend fun sendChatMessage(userText: String): AiChatMessage = withContext(Dispatchers.IO) {
        val userMsg = AiChatMessage(sender = MessageSender.USER, text = userText)
        try {
            chatMessageDao.insertMessage(ChatMessageEntity.fromDomain(userMsg))
        } catch (e: Exception) {
            // Log error
        }

        val today = LocalDate.now()
        val currentSummary = try {
            dailySummaryDao.getSummaryForDateSync(today)?.toDomain()
                ?: generateStarterDay(today, 0, userProfile)
        } catch (e: Exception) {
            generateStarterDay(today, 0, userProfile)
        }

        val recentSummaries = try {
            dailySummaryDao.getRecentSummariesSync(14).map { it.toDomain() }
        } catch (e: Exception) {
            emptyList()
        }

        val coachText = try {
            geminiCoachService.askCoach(userText, currentSummary, userProfile, recentSummaries)
        } catch (e: Exception) {
            "I'm currently unable to connect to the cloud AI service. Your today's recovery score is ${currentSummary.recoveryScore}% (${currentSummary.recoveryState}). Focus on maintaining steady hydration and active recovery."
        }

        val coachMsg = AiChatMessage(
            sender = MessageSender.COACH,
            text = coachText,
            suggestedPrompts = listOf(
                "How does my sleep affect my recovery?",
                "What's my optimal workout today?",
                "Analyze my 7-day HRV trend"
            )
        )
        try {
            chatMessageDao.insertMessage(ChatMessageEntity.fromDomain(coachMsg))
        } catch (e: Exception) {
            // Continue
        }
        coachMsg
    }

    suspend fun syncData(): HealthSyncSummary = withContext(Dispatchers.IO) {
        val hasAny = healthConnectManager.hasAnyPermission()
        val today = LocalDate.now()

        if (hasAny) {
            try {
                // Remove seeded mock data so sample numbers don't pollute baselines or UI
                dailySummaryDao.deleteSampleSummaries()
                workoutDao.deleteSampleWorkouts()

                // Sync past 28 days history from Health Connect for true 7d Acute & 28d Chronic Cardio Load
                syncHistoryFromHealthConnect(days = 28)
                // Sync today's live data
                val summaryResult = syncFromHealthConnect(today)
                if (summaryResult.isSuccess) {
                    recordSyncTimestamp()
                }
                return@withContext summaryResult
            } catch (e: Exception) {
                return@withContext HealthSyncSummary(
                    isSuccess = false,
                    isLiveHealthConnect = false,
                    message = "Sync encounter: ${e.localizedMessage ?: "Unknown Health Connect read error"}"
                )
            }
        } else {
            // Seed sample data if DB is empty so user can explore features before granting permissions
            val existing = dailySummaryDao.getRecentSummariesSync(1)
            if (existing.isEmpty()) {
                seedInitialHistoricalData()
            }
            val todaySummary = dailySummaryDao.getSummaryForDateSync(today)
            return@withContext HealthSyncSummary(
                isSuccess = true,
                steps = todaySummary?.steps?.toLong() ?: 0L,
                totalSleepMinutes = todaySummary?.totalSleepMinutes ?: 0,
                restingHeartRate = todaySummary?.restingHeartRate,
                hrvRmssd = todaySummary?.hrvRmssd,
                isLiveHealthConnect = todaySummary?.isLiveHealthConnect ?: false,
                message = "Sample data active. Grant Health Connect permissions to stream real biometrics."
            )
        }
    }

    private suspend fun syncFromHealthConnect(today: LocalDate): HealthSyncSummary {
        val zoneId = java.time.ZoneId.systemDefault()
        val startOfDay = today.atStartOfDay(zoneId).toInstant()
        val now = Instant.now()
        val endOfDay = if (now.isAfter(startOfDay)) now else startOfDay.plusSeconds(3600)
        val sleepWindowStart = startOfDay.minus(36, ChronoUnit.HOURS)

        val livePastSummaries = dailySummaryDao.getRecentSummariesSync(30).filter { it.isLiveHealthConnect && it.date != today }
        val defaultHrv = if (livePastSummaries.isNotEmpty()) livePastSummaries.map { it.hrvRmssd }.average() else 52.0
        val defaultRhr = if (livePastSummaries.isNotEmpty()) livePastSummaries.map { it.restingHeartRate }.average().toInt() else 58

        // 1. Live readings from Health Connect
        val liveHrv = healthConnectManager.readNightlyHrv(sleepWindowStart, endOfDay)
        val liveRhr = healthConnectManager.readRestingHeartRate(sleepWindowStart, endOfDay)
        val liveRr = healthConnectManager.readRespiratoryRate(sleepWindowStart, endOfDay)
        val liveSpo2 = healthConnectManager.readOxygenSaturation(sleepWindowStart, endOfDay)
        val liveSteps = healthConnectManager.readSteps(startOfDay, endOfDay)
        val liveDistanceKm = healthConnectManager.readDistanceKm(startOfDay, endOfDay)
        val liveActiveCals = healthConnectManager.readActiveCalories(startOfDay, endOfDay)
        val liveTotalCals = healthConnectManager.readTotalCalories(startOfDay, endOfDay)
        val liveSleepRecords = healthConnectManager.readSleepSessions(sleepWindowStart, endOfDay)
        val liveWorkoutRecords = healthConnectManager.readWorkoutRecordsWithMetadata(startOfDay, endOfDay)
        val workoutWindows = liveWorkoutRecords.map { it.startTime to it.endTime }
        val hrSamples = healthConnectManager.readHeartRateSamples(startOfDay, endOfDay, workoutWindows)
        val timestampedHrSamples = healthConnectManager.readTimestampedHeartRateSamples(startOfDay, endOfDay)
        val timedSteps = healthConnectManager.readTimedSteps(startOfDay, endOfDay)
        val optionalBiometrics = healthConnectManager.readOptionalBiometrics(startOfDay, endOfDay)

        val todaySleepSessions = liveSleepRecords.filter {
            it.endTime.isAfter(startOfDay.minus(4, ChronoUnit.HOURS))
        }.ifEmpty {
            liveSleepRecords.filter { it.endTime.isAfter(startOfDay.minus(24, ChronoUnit.HOURS)) }.take(1)
        }

        val hasAnyRealData = liveSteps > 0 ||
            liveDistanceKm > 0.0 ||
            todaySleepSessions.isNotEmpty() ||
            liveRhr != null ||
            liveHrv != null ||
            liveWorkoutRecords.isNotEmpty() ||
            hrSamples.isNotEmpty() ||
            liveActiveCals > 0.0 ||
            liveTotalCals > 0.0 ||
            liveRr != null ||
            liveSpo2 != null

        // If Health Connect has no records today yet, keep existing manual/tracked biometrics if present
        val existingLive = dailySummaryDao.getSummaryForDateSync(today)?.takeIf { it.isLiveHealthConnect }
        if (!hasAnyRealData && existingLive != null) {
            return HealthSyncSummary(
                isSuccess = true,
                steps = existingLive.steps.toLong(),
                distanceKm = existingLive.distanceKm,
                totalSleepMinutes = existingLive.totalSleepMinutes,
                restingHeartRate = existingLive.restingHeartRate,
                hrvRmssd = existingLive.hrvRmssd,
                activeCalories = existingLive.activeCalories.toDouble(),
                totalCalories = existingLive.totalCalories.toDouble(),
                isLiveHealthConnect = true,
                message = "Health Connect connected. Displaying saved metrics while awaiting new wearable sync."
            )
        }

        val hrv = liveHrv ?: defaultHrv
        val rhr = liveRhr ?: defaultRhr
        val rr = liveRr ?: 0.0
        val spo2 = liveSpo2 ?: 0.0
        val steps = liveSteps.toInt()
        val distanceKm = if (liveDistanceKm > 0.0) liveDistanceKm else (steps * 0.00075)
        val activeCalories = liveActiveCals
        val totalCalories = if (liveTotalCals > 0.0) liveTotalCals.toInt() else activeCalories.toInt()

        // 2. Sleep Architecture processing from Health Connect sessions (main sleep vs naps + HR/HRV window correlation)
        val mainSleepCandidate = todaySleepSessions.maxByOrNull {
            ChronoUnit.MINUTES.between(it.startTime, it.endTime)
        }
        val sleepHrCurve = if (mainSleepCandidate != null) {
            healthConnectManager.readSleepHeartRateCurve(mainSleepCandidate.startTime, mainSleepCandidate.endTime)
        } else {
            emptyList()
        }
        val overnightSessionHrv = if (mainSleepCandidate != null) {
            healthConnectManager.readNightlyHrv(mainSleepCandidate.startTime, mainSleepCandidate.endTime) ?: liveHrv
        } else {
            liveHrv
        }
        val resolvedHrv = overnightSessionHrv ?: defaultHrv
        val parsedSleep = SleepEngine.parseSleepSessions(
            sessions = todaySleepSessions,
            hrCurve = sleepHrCurve,
            daytimeRhr = rhr
        )
        val mainSleep = parsedSleep.mainSession
        val totalSleepMinutes = mainSleep?.totalSleepMinutes ?: 0
        val deepMinutes = mainSleep?.deepMinutes ?: 0
        val remMinutes = mainSleep?.remMinutes ?: 0
        val lightMinutes = mainSleep?.lightMinutes ?: 0
        val awakeMinutes = mainSleep?.awakeMinutes ?: 0
        val timeInBedMinutes = mainSleep?.timeInBedMinutes ?: 0

        // 3. Heart rate & strain
        val strainResult = StrainEngine.calculateStrain(
            heartRateSamples = hrSamples,
            restingHeartRate = rhr,
            maxHeartRate = userProfile.estimatedMaxHeartRate,
            sex = userProfile.biologicalSex,
            activeCalories = activeCalories,
            steps = steps
        )

        // 4. Ingest external workouts (Fitbit, Google Fit, etc.) and deduplicate against local sessions
        val existingTodayWorkouts = workoutDao.getWorkoutsForDateSync(today).map { it.toDomain() }
        val externalImported = mutableListOf<WorkoutSession>()
        for (session in liveWorkoutRecords) {
            val isOwnVerveRecord = session.sourcePackage == context.packageName ||
                session.clientRecordId?.startsWith("verve_") == true ||
                session.clientRecordId?.startsWith("aar_") == true
            if (isOwnVerveRecord) continue

            val duration = ChronoUnit.MINUTES.between(session.startTime, session.endTime).toInt().coerceAtLeast(1)
            val sessionTitle = session.title?.takeIf { it.isNotBlank() }
                ?: session.notes?.takeIf { it.isNotBlank() }
                ?: mapExerciseTypeLabel(session.exerciseType)

            val workoutHrSamples = healthConnectManager.readHeartRateSamples(
                session.startTime,
                session.endTime,
                listOf(session.startTime to session.endTime)
            )
            val workoutCals = healthConnectManager.readActiveCalories(session.startTime, session.endTime)
            val workoutDistKm = healthConnectManager.readDistanceKm(session.startTime, session.endTime)
            val workoutStrainResult = StrainEngine.calculateStrain(
                heartRateSamples = workoutHrSamples,
                restingHeartRate = rhr,
                maxHeartRate = userProfile.estimatedMaxHeartRate,
                sex = userProfile.biologicalSex,
                activeCalories = workoutCals,
                steps = 0
            )
            val avgHr = if (workoutHrSamples.isNotEmpty()) workoutHrSamples.map { it.first }.average().toInt() else rhr + 45
            val maxHr = if (workoutHrSamples.isNotEmpty()) workoutHrSamples.maxOf { it.first } else avgHr + 20
            val caloriesInt = if (workoutCals > 0.0) workoutCals.toInt() else (duration * 7.0).toInt()
            val avgPace = if (workoutDistKm > 0.05) duration / workoutDistKm else null

            externalImported.add(
                WorkoutSession(
                    id = "hc_${session.hcId.ifBlank { session.startTime.toEpochMilli().toString() }}",
                    title = sessionTitle,
                    exerciseType = mapExerciseTypeLabel(session.exerciseType),
                    startTime = session.startTime,
                    endTime = session.endTime,
                    durationMinutes = duration,
                    avgHeartRate = avgHr,
                    maxHeartRate = maxHr,
                    caloriesBurned = caloriesInt,
                    distanceKm = workoutDistKm,
                    avgPaceMinPerKm = avgPace,
                    strainScore = workoutStrainResult.strainScore,
                    trimp = workoutStrainResult.totalTrimp,
                    zoneDistribution = workoutStrainResult.zoneDistribution
                )
            )
        }
        val dedupeResult = ActivityRecognitionEngine.deduplicateWorkouts(existingTodayWorkouts + externalImported)
        if (dedupeResult.duplicateIdsToDelete.isNotEmpty()) {
            workoutDao.deleteWorkoutsByIds(dedupeResult.duplicateIdsToDelete)
        }
        val mergedWorkoutsToSave = dedupeResult.kept.map { WorkoutEntity.fromDomain(it, today) }
        if (mergedWorkoutsToSave.isNotEmpty()) {
            workoutDao.insertWorkouts(mergedWorkoutsToSave)
        }
        val workoutsList = mergedWorkoutsToSave

        // 4b. Evaluate Automatic Activity Recognition (cadence > 110 spm for > 3 min + elevated HR)
        evaluateAarCandidates(
            timedSteps = timedSteps,
            hrSamples = timestampedHrSamples,
            restingHeartRate = rhr,
            existingWorkouts = dedupeResult.kept,
            triggerNotification = true
        )

        // 5. Calculate Upgraded Composite Sleep Performance (50/25/15/10 + Nap Debt Credit)
        val sleepResult = SleepEngine.calculateSleepPerformance(
            totalAsleepMinutes = totalSleepMinutes,
            timeInBedMinutes = timeInBedMinutes,
            sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes,
            deepMinutes = deepMinutes,
            remMinutes = remMinutes,
            lightMinutes = lightMinutes,
            awakeMinutes = awakeMinutes,
            fullInterruptionsCount = mainSleep?.continuity?.fullInterruptionsCount ?: 0,
            briefWakeUpsCount = mainSleep?.continuity?.briefWakeUpsCount ?: 0,
            napMinutes = parsedSleep.napMinutes
        )

        // 6. Calculate Recovery against historical live baseline
        val pastHrv = livePastSummaries.map { it.hrvRmssd }
        val pastRhr = livePastSummaries.map { it.restingHeartRate }

        val recoveryResult = RecoveryEngine.calculateRecovery(
            todayRmssd = resolvedHrv,
            historicalRmssdList = pastHrv,
            todayRhr = rhr,
            historicalRhrList = pastRhr,
            todaySleepMinutes = totalSleepMinutes + parsedSleep.napMinutes,
            sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes,
            todayRespiratoryRate = rr
        )

        val computedActiveCals = if (activeCalories > 0.0) {
            activeCalories.toInt()
        } else {
            0
        }

        // 7. Compute Cardio Load (Daily TRIMP, 7-day Acute, 28-day Chronic, and Target Window)
        val todayCardioLoad = kotlin.math.round(strainResult.totalTrimp * 10.0) / 10.0
        val (acuteLoad, chronicLoad, targetLoadRange) = computeCardioLoadMetrics(
            todayLoad = todayCardioLoad,
            pastSummaries = livePastSummaries.map { it.toDomain() },
            recoveryState = recoveryResult.state
        )

        val calSourceTag = buildString {
            append(if (liveTotalCals > 0.0 || liveActiveCals > 0.0) "HC Calories" else "No HC Calories")
            append(" • ")
            append(if (liveDistanceKm > 0.0) "HC Distance" else "Step-est Distance")
            append(" • ")
            append(if (hrSamples.isNotEmpty()) "${hrSamples.size} HR pts" else "No HR pts")
        }

        val summary = DailySummary(
            date = today,
            recoveryScore = recoveryResult.score,
            recoveryState = recoveryResult.state,
            strainScore = strainResult.strainScore,
            targetStrainMin = recoveryResult.targetStrainMin,
            targetStrainMax = recoveryResult.targetStrainMax,
            sleepScore = sleepResult.sleepScore,
            hrvRmssd = resolvedHrv,
            hrvBaselineMean = recoveryResult.hrvBaselineMean,
            hrvBaselineStdDev = recoveryResult.hrvBaselineStdDev,
            restingHeartRate = rhr,
            rhrBaselineMean = recoveryResult.rhrBaselineMean,
            respiratoryRate = rr,
            spo2 = spo2,
            skinTempDeltaCelsius = 0.0,
            steps = steps,
            distanceKm = kotlin.math.round(distanceKm * 100.0) / 100.0,
            activeCalories = computedActiveCals,
            totalCalories = if (hasAnyRealData) totalCalories else 0,
            activeMinutes = (strainResult.zoneDistribution.zone2Minutes + strainResult.zoneDistribution.zone3Minutes + strainResult.zoneDistribution.zone4Minutes + strainResult.zoneDistribution.zone5Minutes),
            cardioLoad = todayCardioLoad,
            acuteCardioLoad = acuteLoad,
            chronicCardioLoad = chronicLoad,
            targetCardioLoadMin = targetLoadRange.first,
            targetCardioLoadMax = targetLoadRange.second,
            zoneRestMinutes = strainResult.zoneDistribution.restMinutes,
            zone1Minutes = strainResult.zoneDistribution.zone1Minutes,
            zone2Minutes = strainResult.zoneDistribution.zone2Minutes,
            zone3Minutes = strainResult.zoneDistribution.zone3Minutes,
            zone4Minutes = strainResult.zoneDistribution.zone4Minutes,
            zone5Minutes = strainResult.zoneDistribution.zone5Minutes,
            totalSleepMinutes = totalSleepMinutes,
            sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes,
            sleepEfficiencyPercent = sleepResult.efficiencyPercent,
            deepSleepMinutes = deepMinutes,
            remSleepMinutes = remMinutes,
            lightSleepMinutes = lightMinutes,
            awakeMinutes = awakeMinutes,
            sleepDebtMinutes = sleepResult.sleepDebtMinutes,
            sleepStartTimeMillis = mainSleep?.startTime?.toEpochMilli() ?: 0L,
            sleepEndTimeMillis = mainSleep?.endTime?.toEpochMilli() ?: 0L,
            napSleepMinutes = parsedSleep.napMinutes,
            napCount = parsedSleep.napCount,
            sleepLatencyMinutes = mainSleep?.continuity?.latencyMinutes ?: 0,
            wasoMinutes = mainSleep?.continuity?.wasoMinutes ?: 0,
            fullInterruptionsCount = mainSleep?.continuity?.fullInterruptionsCount ?: 0,
            fullInterruptionsMinutes = mainSleep?.continuity?.fullInterruptionsMinutes ?: 0,
            briefWakeUpsCount = mainSleep?.continuity?.briefWakeUpsCount ?: 0,
            briefWakeUpsMinutes = mainSleep?.continuity?.briefWakeUpsMinutes ?: 0,
            lowestOvernightHr = mainSleep?.lowestOvernightHr ?: 0,
            avgSleepingHr = mainSleep?.avgSleepingHr ?: 0,
            overnightHrDipPercent = mainSleep?.overnightHrDipPercent ?: 0.0,
            sleepStagesJson = mainSleep?.let { SleepTimelineSerializer.encodeStages(it.stages) } ?: "",
            sleepHrCurveJson = mainSleep?.let { SleepTimelineSerializer.encodeHrCurve(it.hrCurve) } ?: "",
            isCalibrated = livePastSummaries.size >= 7,
            calibrationDaysCount = livePastSummaries.size.coerceAtMost(30),
            isLiveHealthConnect = true,
            dataSourceNote = calSourceTag
        )

        dailySummaryDao.insertOrUpdate(DailySummaryEntity.fromDomain(summary))

        val domainWorkouts = workoutsList.map { it.toDomain() }
        val recent7Summaries = (livePastSummaries.takeLast(6).map { it.toDomain() } + summary)
        val (energyCurve, workoutMarkers) = HealthConnectAnalyticsEngine.computeEnergyBankTrajectory(
            startRecoveryPercent = summary.recoveryScore,
            date = today,
            hrSamples = timestampedHrSamples,
            workouts = domainWorkouts,
            restingHeartRate = rhr,
            maxHeartRate = userProfile.estimatedMaxHeartRate,
            activeCalories = computedActiveCals
        )
        val healthMonitor = HealthConnectAnalyticsEngine.computeHealthMonitor(
            currentHrv = resolvedHrv,
            currentRhr = rhr,
            currentRr = rr,
            currentSpo2 = spo2,
            history7d = recent7Summaries
        )
        val stressBreakdown = HealthConnectAnalyticsEngine.classifyStressAndMovement(
            date = today,
            hrSamples = timestampedHrSamples,
            timedSteps = timedSteps,
            workouts = domainWorkouts,
            sleepStartMillis = summary.sleepStartTimeMillis,
            sleepEndMillis = summary.sleepEndTimeMillis,
            restingHeartRate = rhr
        )
        val sleepConsistency = HealthConnectAnalyticsEngine.computeSleepConsistency(
            summaries7d = recent7Summaries,
            sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes
        )
        val cardioAcwr = HealthConnectAnalyticsEngine.computeTrainingStatus(
            acute7dLoad = acuteLoad,
            chronic28dLoad = chronicLoad,
            workouts = domainWorkouts,
            totalDailyStrain = strainResult.strainScore
        )
        _analyticsSnapshot.value = VerveAnalyticsSnapshot(
            date = today,
            energyTrajectory = energyCurve,
            workoutMarkers = workoutMarkers,
            currentEnergyPercent = energyCurve.lastOrNull()?.energyPercent ?: summary.recoveryScore,
            healthMonitorVitals = healthMonitor,
            stressBreakdown = stressBreakdown,
            sleepConsistency = sleepConsistency,
            cardioAcwr = cardioAcwr,
            optionalBiometrics = optionalBiometrics,
            isSampleSeeded = !hasAnyRealData,
            todayHrSamples = timestampedHrSamples
        )

        val distFormatted = String.format(java.util.Locale.US, "%.2f", summary.distanceKm)
        val message = if (hasAnyRealData) {
            "Live Health Connect Sync: $steps steps ($distFormatted km), $computedActiveCals/${summary.totalCalories} kcal, $rhr bpm RHR"
        } else {
            "Health Connect connected. Waiting for today's wearable data sync."
        }

        return HealthSyncSummary(
            isSuccess = true,
            steps = liveSteps,
            distanceKm = summary.distanceKm,
            totalSleepMinutes = totalSleepMinutes,
            restingHeartRate = liveRhr,
            hrvRmssd = overnightSessionHrv,
            activeCalories = computedActiveCals.toDouble(),
            totalCalories = summary.totalCalories.toDouble(),
            workoutsCount = workoutsList.size,
            isLiveHealthConnect = hasAnyRealData,
            message = message
        )
    }

    private suspend fun syncHistoryFromHealthConnect(days: Int) {
        val zoneId = java.time.ZoneId.systemDefault()
        val today = LocalDate.now()
        val existingLiveDates = dailySummaryDao.getRecentSummariesSync(30)
            .filter { it.isLiveHealthConnect }
            .map { it.date }
            .toSet()

        for (i in days downTo 1) {
            val date = today.minusDays(i.toLong())
            if (i >= 8 && date in existingLiveDates) continue
            val dayStart = date.atStartOfDay(zoneId).toInstant()
            val dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant()
            val sleepStart = dayStart.minus(12, ChronoUnit.HOURS)

            try {
                val steps = healthConnectManager.readSteps(dayStart, dayEnd).toInt()
                val distKm = healthConnectManager.readDistanceKm(dayStart, dayEnd)
                val liveHrv = healthConnectManager.readNightlyHrv(sleepStart, dayEnd)
                val liveRhr = healthConnectManager.readRestingHeartRate(sleepStart, dayEnd)
                val activeCals = healthConnectManager.readActiveCalories(dayStart, dayEnd)
                val totalCals = healthConnectManager.readTotalCalories(dayStart, dayEnd)
                val sleepSessions = healthConnectManager.readSleepSessions(sleepStart, dayEnd)
                    .filter { it.endTime.isAfter(dayStart.minus(4, ChronoUnit.HOURS)) && !it.endTime.isAfter(dayEnd.plus(6, ChronoUnit.HOURS)) }
                val dayWorkouts = healthConnectManager.readWorkouts(dayStart, dayEnd)
                val dayWorkoutWindows = dayWorkouts.map { it.startTime to it.endTime }
                val hrSamples = healthConnectManager.readHeartRateSamples(dayStart, dayEnd, dayWorkoutWindows)

                val hasDayData = steps > 0 || distKm > 0.0 || liveHrv != null || liveRhr != null || activeCals > 0.0 || sleepSessions.isNotEmpty() || hrSamples.isNotEmpty()
                if (hasDayData) {
                    val resting = liveRhr ?: 58
                    val hr = liveHrv ?: 52.0
                    val parsedSleep = SleepEngine.parseSleepSessions(
                        sessions = sleepSessions,
                        daytimeRhr = resting
                    )
                    val mainSleep = parsedSleep.mainSession
                    val sleepMins = mainSleep?.totalSleepMinutes ?: 0
                    val deep = mainSleep?.deepMinutes ?: 0
                    val rem = mainSleep?.remMinutes ?: 0
                    val light = mainSleep?.lightMinutes ?: 0
                    val awake = mainSleep?.awakeMinutes ?: 0
                    val timeInBed = mainSleep?.timeInBedMinutes ?: (sleepMins + awake)

                    val strain = StrainEngine.calculateStrain(
                        heartRateSamples = hrSamples,
                        restingHeartRate = resting,
                        maxHeartRate = userProfile.estimatedMaxHeartRate,
                        sex = userProfile.biologicalSex,
                        activeCalories = activeCals,
                        steps = steps
                    )

                    val sleepPerf = SleepEngine.calculateSleepPerformance(
                        totalAsleepMinutes = sleepMins,
                        timeInBedMinutes = timeInBed,
                        sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes,
                        deepMinutes = deep,
                        remMinutes = rem,
                        lightMinutes = light,
                        awakeMinutes = awake,
                        fullInterruptionsCount = mainSleep?.continuity?.fullInterruptionsCount ?: 0,
                        briefWakeUpsCount = mainSleep?.continuity?.briefWakeUpsCount ?: 0,
                        napMinutes = parsedSleep.napMinutes
                    )

                    val recovery = RecoveryEngine.calculateRecovery(
                        todayRmssd = hr,
                        historicalRmssdList = listOf(50.0, 52.0, 54.0),
                        todayRhr = resting,
                        historicalRhrList = listOf(58, 57, 59),
                        todaySleepMinutes = sleepMins + parsedSleep.napMinutes,
                        sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes,
                        todayRespiratoryRate = 14.5
                    )

                    val resolvedDistKm = if (distKm > 0.0) distKm else (steps * 0.00075)
                    val dayLoad = kotlin.math.round(strain.totalTrimp * 10.0) / 10.0

                    val historicalSummary = DailySummary(
                        date = date,
                        recoveryScore = recovery.score,
                        recoveryState = recovery.state,
                        strainScore = strain.strainScore,
                        targetStrainMin = recovery.targetStrainMin,
                        targetStrainMax = recovery.targetStrainMax,
                        sleepScore = sleepPerf.sleepScore,
                        hrvRmssd = hr,
                        hrvBaselineMean = hr,
                        hrvBaselineStdDev = 6.5,
                        restingHeartRate = resting,
                        rhrBaselineMean = resting.toDouble(),
                        respiratoryRate = 0.0,
                        spo2 = 0.0,
                        skinTempDeltaCelsius = 0.0,
                        steps = steps,
                        distanceKm = kotlin.math.round(resolvedDistKm * 100.0) / 100.0,
                        activeCalories = activeCals.toInt(),
                        totalCalories = totalCals.toInt(),
                        activeMinutes = (strain.zoneDistribution.zone2Minutes + strain.zoneDistribution.zone3Minutes + strain.zoneDistribution.zone4Minutes + strain.zoneDistribution.zone5Minutes),
                        cardioLoad = dayLoad,
                        acuteCardioLoad = dayLoad,
                        chronicCardioLoad = dayLoad,
                        zoneRestMinutes = strain.zoneDistribution.restMinutes,
                        zone1Minutes = strain.zoneDistribution.zone1Minutes,
                        zone2Minutes = strain.zoneDistribution.zone2Minutes,
                        zone3Minutes = strain.zoneDistribution.zone3Minutes,
                        zone4Minutes = strain.zoneDistribution.zone4Minutes,
                        zone5Minutes = strain.zoneDistribution.zone5Minutes,
                        totalSleepMinutes = sleepMins,
                        sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes,
                        sleepEfficiencyPercent = sleepPerf.efficiencyPercent,
                        deepSleepMinutes = deep,
                        remSleepMinutes = rem,
                        lightSleepMinutes = light,
                        awakeMinutes = awake,
                        sleepDebtMinutes = sleepPerf.sleepDebtMinutes,
                        sleepStartTimeMillis = mainSleep?.startTime?.toEpochMilli() ?: 0L,
                        sleepEndTimeMillis = mainSleep?.endTime?.toEpochMilli() ?: 0L,
                        napSleepMinutes = parsedSleep.napMinutes,
                        napCount = parsedSleep.napCount,
                        sleepLatencyMinutes = mainSleep?.continuity?.latencyMinutes ?: 0,
                        wasoMinutes = mainSleep?.continuity?.wasoMinutes ?: 0,
                        fullInterruptionsCount = mainSleep?.continuity?.fullInterruptionsCount ?: 0,
                        fullInterruptionsMinutes = mainSleep?.continuity?.fullInterruptionsMinutes ?: 0,
                        briefWakeUpsCount = mainSleep?.continuity?.briefWakeUpsCount ?: 0,
                        briefWakeUpsMinutes = mainSleep?.continuity?.briefWakeUpsMinutes ?: 0,
                        isCalibrated = true,
                        calibrationDaysCount = 28,
                        isLiveHealthConnect = true,
                        dataSourceNote = "Health Connect History"
                    )
                    dailySummaryDao.insertOrUpdate(DailySummaryEntity.fromDomain(historicalSummary))
                }
            } catch (e: Exception) {
                // Ignore day exception
            }
        }
    }

    suspend fun inspectHealthConnectData(): HealthConnectRawReport = withContext(Dispatchers.IO) {
        healthConnectManager.inspectAllHealthConnectData()
    }

    suspend fun pollLatestHeartRateBpm(): Int? = withContext(Dispatchers.IO) {
        try {
            val now = Instant.now()
            val samples = healthConnectManager.readTimestampedHeartRateSamples(now.minusSeconds(120), now)
            samples.lastOrNull()?.second
        } catch (e: Exception) {
            null
        }
    }

    suspend fun saveTrackedActivity(
        title: String,
        exerciseTypeLabel: String,
        exerciseTypeCode: Int,
        startTime: Instant,
        endTime: Instant,
        durationSeconds: Long,
        distanceKm: Double,
        activeCalories: Int,
        avgSpeedMps: Double,
        elevationGainMeters: Double = 0.0,
        splits: List<KilometerSplit> = emptyList(),
        recordedZoneDistribution: HeartRateZoneDistribution? = null,
        recordedAvgHr: Int? = null,
        recordedTrimp: Double? = null
    ): Pair<WorkoutSession, Boolean> = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val durationMins = (durationSeconds / 60.0).toInt().coerceAtLeast(1)
        val existingToday = dailySummaryDao.getSummaryForDateSync(today)?.toDomain()
            ?: generateStarterDay(today, 0, userProfile)

        val rhr = existingToday.restingHeartRate.coerceIn(45, 90)
        val maxHr = userProfile.estimatedMaxHeartRate
        val intensityFrac = when (exerciseTypeLabel.lowercase()) {
            "running" -> if (avgSpeedMps > 3.1) 0.78 else 0.68
            "cycling" -> 0.66
            "hiit / cardio" -> 0.76
            "strength training" -> 0.56
            else -> 0.45 // walking
        }
        val estimatedAvgHr = recordedAvgHr?.takeIf { it in 55..maxHr }
            ?: (rhr + (maxHr - rhr) * intensityFrac).toInt().coerceIn(85, maxHr)
        val estimatedMaxHr = maxOf(
            (estimatedAvgHr + 18).coerceAtMost(maxHr),
            splits.maxOfOrNull { it.avgHeartRate + 8 }?.coerceAtMost(maxHr) ?: 0
        )

        val syntheticHrSamples = listOf(Pair(estimatedAvgHr, durationSeconds.toInt().coerceAtLeast(60)))
        val computedStrain = StrainEngine.calculateStrain(
            heartRateSamples = syntheticHrSamples,
            restingHeartRate = rhr,
            maxHeartRate = maxHr,
            sex = userProfile.biologicalSex,
            activeCalories = activeCalories.toDouble(),
            steps = if (exerciseTypeLabel == "Running" || exerciseTypeLabel == "Walking") (distanceKm * 1300).toInt() else 0
        )
        val hasRecordedZones = recordedZoneDistribution != null && (
            recordedZoneDistribution.zone1Minutes +
                recordedZoneDistribution.zone2Minutes +
                recordedZoneDistribution.zone3Minutes +
                recordedZoneDistribution.zone4Minutes +
                recordedZoneDistribution.zone5Minutes > 0
            )
        val finalZones = if (hasRecordedZones) recordedZoneDistribution!! else computedStrain.zoneDistribution
        val finalTrimp = maxOf(computedStrain.totalTrimp, recordedTrimp ?: 0.0)
        val finalStrain = kotlin.math.round((21.0 * (1.0 - kotlin.math.exp(-finalTrimp / 90.0))) * 10.0) / 10.0

        val roundedDist = kotlin.math.round(distanceKm * 100.0) / 100.0
        val roundedElev = kotlin.math.round(elevationGainMeters * 10.0) / 10.0
        val avgPace = if (roundedDist > 0.05) (durationSeconds / 60.0) / roundedDist else null
        val workoutId = "verve_${startTime.toEpochMilli()}"

        val workout = WorkoutSession(
            id = workoutId,
            title = title,
            exerciseType = exerciseTypeLabel,
            startTime = startTime,
            endTime = endTime,
            durationMinutes = durationMins,
            avgHeartRate = estimatedAvgHr,
            maxHeartRate = estimatedMaxHr,
            caloriesBurned = activeCalories,
            distanceKm = roundedDist,
            avgPaceMinPerKm = avgPace,
            strainScore = finalStrain.coerceIn(0.0, 21.0),
            trimp = kotlin.math.round(finalTrimp * 10.0) / 10.0,
            zoneDistribution = finalZones,
            elevationGainMeters = roundedElev,
            splits = splits
        )

        workoutDao.insertWorkouts(listOf(WorkoutEntity.fromDomain(workout, today)))
        deduplicateWorkoutsForDate(today)

        val newCardioLoad = kotlin.math.round((existingToday.cardioLoad + finalTrimp) * 10.0) / 10.0
        val newTotalStrain = kotlin.math.round((21.0 * (1.0 - kotlin.math.exp(-newCardioLoad / 90.0))) * 10.0) / 10.0
        val estimatedNewSteps = if (exerciseTypeLabel == "Running" || exerciseTypeLabel == "Walking") {
            existingToday.steps + (roundedDist * 1320).toInt()
        } else {
            existingToday.steps
        }

        val pastSummaries = dailySummaryDao.getRecentSummariesSync(30)
            .filter { it.date != today }
            .map { it.toDomain() }
        val (acuteLoad, chronicLoad, targetRange) = computeCardioLoadMetrics(
            todayLoad = newCardioLoad,
            pastSummaries = pastSummaries,
            recoveryState = existingToday.recoveryState
        )

        val updatedToday = existingToday.copy(
            distanceKm = kotlin.math.round((existingToday.distanceKm + roundedDist) * 100.0) / 100.0,
            steps = estimatedNewSteps,
            activeCalories = existingToday.activeCalories + activeCalories,
            totalCalories = existingToday.totalCalories + activeCalories,
            activeMinutes = existingToday.activeMinutes + durationMins,
            cardioLoad = newCardioLoad,
            acuteCardioLoad = acuteLoad,
            chronicCardioLoad = chronicLoad,
            targetCardioLoadMin = targetRange.first,
            targetCardioLoadMax = targetRange.second,
            zoneRestMinutes = existingToday.zoneRestMinutes + finalZones.restMinutes,
            zone1Minutes = existingToday.zone1Minutes + finalZones.zone1Minutes,
            zone2Minutes = existingToday.zone2Minutes + finalZones.zone2Minutes,
            zone3Minutes = existingToday.zone3Minutes + finalZones.zone3Minutes,
            zone4Minutes = existingToday.zone4Minutes + finalZones.zone4Minutes,
            zone5Minutes = existingToday.zone5Minutes + finalZones.zone5Minutes,
            strainScore = newTotalStrain.coerceIn(0.0, 21.0),
            isLiveHealthConnect = true
        )
        dailySummaryDao.insertOrUpdate(DailySummaryEntity.fromDomain(updatedToday))

        val syncedToHealthConnect = healthConnectManager.writeWorkoutSession(
            clientRecordId = workoutId,
            title = title,
            exerciseTypeInt = exerciseTypeCode,
            startTime = startTime,
            endTime = endTime,
            distanceKm = roundedDist,
            activeCaloriesKcal = activeCalories.toDouble()
        )

        Pair(workout, syncedToHealthConnect)
    }

    suspend fun loadWorkoutSummaryById(workoutId: String): PostWorkoutSummaryData? = withContext(Dispatchers.IO) {
        val entity = workoutDao.getWorkoutByIdSync(workoutId) ?: return@withContext null
        val workout = entity.toDomain()
        val durationSec = ChronoUnit.SECONDS.between(workout.startTime, workout.endTime)
            .coerceAtLeast((workout.durationMinutes * 60).toLong())
        buildPostWorkoutSummary(
            workout = workout,
            durationSeconds = durationSec,
            syncedToHealthConnect = workout.id.startsWith("hc_")
        )
    }

    suspend fun buildPostWorkoutSummary(
        workout: WorkoutSession,
        durationSeconds: Long,
        syncedToHealthConnect: Boolean
    ): PostWorkoutSummaryData = withContext(Dispatchers.IO) {
        val cutoff30d = Instant.now().minus(30, ChronoUnit.DAYS)
        val localPeers = workoutDao.getRecentWorkoutsSync(80)
            .map { it.toDomain() }
            .filter {
                it.id != workout.id &&
                    !it.startTime.isBefore(cutoff30d) &&
                    it.exerciseType.equals(workout.exerciseType, ignoreCase = true)
            }
            .toMutableList()

        // Also enrich from Health Connect 30-day ExerciseSessionRecord history if available
        try {
            val hcRecords = healthConnectManager.readWorkouts(cutoff30d, Instant.now())
            for (rec in hcRecords) {
                val label = mapExerciseTypeLabel(rec.exerciseType)
                if (!label.equals(workout.exerciseType, ignoreCase = true)) continue
                val alreadyKnown = localPeers.any {
                    kotlin.math.abs(ChronoUnit.SECONDS.between(it.startTime, rec.startTime)) < 120
                } || kotlin.math.abs(ChronoUnit.SECONDS.between(workout.startTime, rec.startTime)) < 120
                if (!alreadyKnown) {
                    val durMin = ChronoUnit.MINUTES.between(rec.startTime, rec.endTime).toInt().coerceAtLeast(1)
                    val distKm = healthConnectManager.readDistanceKm(rec.startTime, rec.endTime)
                    val pace = if (distKm > 0.05) durMin / distKm else null
                    val hrPts = healthConnectManager.readHeartRateSamples(rec.startTime, rec.endTime, listOf(rec.startTime to rec.endTime))
                    val avgHr = if (hrPts.isNotEmpty()) hrPts.map { it.first }.average().toInt() else 0
                    localPeers.add(
                        WorkoutSession(
                            id = "hc_hist_${rec.startTime.toEpochMilli()}",
                            title = rec.title ?: label,
                            exerciseType = label,
                            startTime = rec.startTime,
                            endTime = rec.endTime,
                            durationMinutes = durMin,
                            avgHeartRate = avgHr,
                            maxHeartRate = avgHr + 15,
                            caloriesBurned = 0,
                            distanceKm = distKm,
                            avgPaceMinPerKm = pace,
                            strainScore = 0.0,
                            trimp = 0.0,
                            zoneDistribution = HeartRateZoneDistribution(0, 0, 0, 0, 0, 0)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // Fall back cleanly to local DB 30-day history when HC permissions are absent
        }

        val comparison = computeHistoricalComparison(workout, localPeers)
        val fastestSplitIdx = workout.splits.minByOrNull { it.paceMinPerKm }?.splitIndex

        PostWorkoutSummaryData(
            workout = workout,
            durationSeconds = durationSeconds,
            syncedToHealthConnect = syncedToHealthConnect,
            hrZoneBounds = userProfile.hrZoneBounds,
            fastestSplitIndex = fastestSplitIdx,
            comparison = comparison
        )
    }

    fun computeHistoricalComparison(
        current: WorkoutSession,
        pastSameType30d: List<WorkoutSession>
    ): WorkoutHistoricalComparison {
        if (pastSameType30d.isEmpty()) {
            return WorkoutHistoricalComparison(
                exerciseType = current.exerciseType,
                comparableSessionCount = 0,
                avg30dDistanceKm = null,
                avg30dPaceMinPerKm = null,
                avg30dHeartRate = null,
                distanceDeltaKm = null,
                paceDeltaSecondsPerKm = null,
                heartRateDeltaBpm = null,
                headlineSummary = "First ${current.exerciseType} session in the past 30 days — baseline locked in for future comparisons."
            )
        }

        val distPool = pastSameType30d.map { it.distanceKm }.filter { it > 0.05 }
        val avgDist = if (distPool.isNotEmpty()) distPool.average() else null
        val distDelta = if (avgDist != null && current.distanceKm > 0.05) {
            kotlin.math.round((current.distanceKm - avgDist) * 100.0) / 100.0
        } else null

        val pacePool = pastSameType30d.mapNotNull { it.avgPaceMinPerKm }.filter { it in 1.5..30.0 }
        val avgPace = if (pacePool.isNotEmpty()) pacePool.average() else null
        val curPace = current.avgPaceMinPerKm
        val paceDeltaSec = if (avgPace != null && curPace != null && curPace in 1.5..30.0) {
            kotlin.math.round((curPace - avgPace) * 60.0).toInt()
        } else null

        val hrPool = pastSameType30d.map { it.avgHeartRate }.filter { it in 55..210 }
        val avgHr = if (hrPool.isNotEmpty()) hrPool.average().toInt() else null
        val hrDelta = if (avgHr != null && current.avgHeartRate in 55..210) {
            current.avgHeartRate - avgHr
        } else null

        val parts = mutableListOf<String>()
        if (distDelta != null && kotlin.math.abs(distDelta) >= 0.05) {
            val absDist = String.format(java.util.Locale.US, "%.2f km", kotlin.math.abs(distDelta))
            parts.add(if (distDelta >= 0) "$absDist farther" else "$absDist shorter")
        }
        if (paceDeltaSec != null && kotlin.math.abs(paceDeltaSec) >= 1) {
            val absSec = kotlin.math.abs(paceDeltaSec)
            parts.add(if (paceDeltaSec < 0) "${absSec}s/km faster" else "${absSec}s/km slower")
        }
        val headline = if (parts.isNotEmpty()) {
            "${parts.joinToString(" and ")} than your 30-day ${current.exerciseType} average (${pastSameType30d.size} sessions)."
        } else {
            "Matches your 30-day ${current.exerciseType} baseline across ${pastSameType30d.size} sessions."
        }

        return WorkoutHistoricalComparison(
            exerciseType = current.exerciseType,
            comparableSessionCount = pastSameType30d.size,
            avg30dDistanceKm = avgDist,
            avg30dPaceMinPerKm = avgPace,
            avg30dHeartRate = avgHr,
            distanceDeltaKm = distDelta,
            paceDeltaSecondsPerKm = paceDeltaSec,
            heartRateDeltaBpm = hrDelta,
            headlineSummary = headline
        )
    }

    private fun computeCardioLoadMetrics(
        todayLoad: Double,
        pastSummaries: List<DailySummary>,
        recoveryState: com.example.data.model.RecoveryState
    ): Triple<Double, Double, Pair<Double, Double>> {
        val sortedPast = pastSummaries.sortedByDescending { it.date }
        val last6Days = sortedPast.take(6).map { it.cardioLoad }
        val acutePool = listOf(todayLoad) + last6Days
        val acute = kotlin.math.round(acutePool.average() * 10.0) / 10.0

        val chronicPool = listOf(todayLoad) + sortedPast.take(27).map { it.cardioLoad }
        val chronicRaw = if (chronicPool.isNotEmpty()) chronicPool.average() else todayLoad
        val chronic = kotlin.math.round(chronicRaw.coerceAtLeast(10.0) * 10.0) / 10.0

        val (minFactor, maxFactor) = when (recoveryState) {
            com.example.data.model.RecoveryState.GREEN -> 0.95 to 1.40
            com.example.data.model.RecoveryState.YELLOW -> 0.70 to 1.10
            com.example.data.model.RecoveryState.RED -> 0.25 to 0.70
        }
        val targetMin = kotlin.math.round((chronic * minFactor) * 10.0) / 10.0
        val targetMax = kotlin.math.round((chronic * maxFactor) * 10.0) / 10.0
        return Triple(acute, chronic, Pair(targetMin, targetMax))
    }

    private fun mapExerciseTypeLabel(exerciseType: Int): String = when (exerciseType) {
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Running"
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Cycling"
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT / Cardio"
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength Training"
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
        androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
        else -> "Workout"
    }

    suspend fun saveManualBiometrics(
        hrv: Double,
        rhr: Int,
        sleepHours: Double,
        steps: Int,
        activeCalories: Int
    ): DailySummary = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val totalSleepMinutes = (sleepHours * 60).toInt().coerceAtLeast(120)
        val deep = (totalSleepMinutes * 0.20).toInt()
        val rem = (totalSleepMinutes * 0.22).toInt()
        val awake = (totalSleepMinutes * 0.08).toInt()
        val light = totalSleepMinutes - deep - rem - awake

        val pastSummaries = dailySummaryDao.getRecentSummariesSync(30)
        val pastHrv = pastSummaries.map { it.hrvRmssd }
        val pastRhr = pastSummaries.map { it.restingHeartRate }

        val recoveryResult = RecoveryEngine.calculateRecovery(
            todayRmssd = hrv,
            historicalRmssdList = pastHrv,
            todayRhr = rhr,
            historicalRhrList = pastRhr,
            todaySleepMinutes = totalSleepMinutes,
            sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes,
            todayRespiratoryRate = 14.5
        )

        val strainResult = StrainEngine.calculateStrain(
            heartRateSamples = emptyList(),
            restingHeartRate = rhr,
            maxHeartRate = userProfile.estimatedMaxHeartRate,
            sex = userProfile.biologicalSex,
            activeCalories = activeCalories.toDouble(),
            steps = steps
        )

        val sleepResult = SleepEngine.calculateSleepPerformance(
            totalAsleepMinutes = totalSleepMinutes,
            timeInBedMinutes = totalSleepMinutes + awake,
            sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes,
            deepMinutes = deep,
            remMinutes = rem,
            lightMinutes = light,
            awakeMinutes = awake
        )

        val manualDistanceKm = kotlin.math.round((steps * 0.00075) * 100.0) / 100.0
        val manualCardioLoad = kotlin.math.round(strainResult.totalTrimp * 10.0) / 10.0
        val pastDomains = pastSummaries.filter { it.date != today }.map { it.toDomain() }
        val (acuteLoad, chronicLoad, targetRange) = computeCardioLoadMetrics(
            todayLoad = manualCardioLoad,
            pastSummaries = pastDomains,
            recoveryState = recoveryResult.state
        )

        val summary = DailySummary(
            date = today,
            recoveryScore = recoveryResult.score,
            recoveryState = recoveryResult.state,
            strainScore = strainResult.strainScore,
            targetStrainMin = recoveryResult.targetStrainMin,
            targetStrainMax = recoveryResult.targetStrainMax,
            sleepScore = sleepResult.sleepScore,
            hrvRmssd = hrv,
            hrvBaselineMean = recoveryResult.hrvBaselineMean,
            hrvBaselineStdDev = recoveryResult.hrvBaselineStdDev,
            restingHeartRate = rhr,
            rhrBaselineMean = recoveryResult.rhrBaselineMean,
            respiratoryRate = 14.5,
            spo2 = 98.0,
            skinTempDeltaCelsius = 0.0,
            steps = steps,
            distanceKm = manualDistanceKm,
            activeCalories = activeCalories,
            totalCalories = activeCalories + 1650,
            activeMinutes = 45,
            cardioLoad = manualCardioLoad,
            acuteCardioLoad = acuteLoad,
            chronicCardioLoad = chronicLoad,
            targetCardioLoadMin = targetRange.first,
            targetCardioLoadMax = targetRange.second,
            totalSleepMinutes = totalSleepMinutes,
            sleepNeedMinutes = userProfile.referenceNorms.sleepNeedMinutes,
            sleepEfficiencyPercent = sleepResult.efficiencyPercent,
            deepSleepMinutes = deep,
            remSleepMinutes = rem,
            lightSleepMinutes = light,
            awakeMinutes = awake,
            sleepDebtMinutes = sleepResult.sleepDebtMinutes,
            isCalibrated = true,
            calibrationDaysCount = 14,
            isLiveHealthConnect = true
        )

        dailySummaryDao.insertOrUpdate(DailySummaryEntity.fromDomain(summary))
        summary
    }

    suspend fun seedInitialHistoricalData() = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val list = mutableListOf<DailySummaryEntity>()
        val workouts = mutableListOf<WorkoutEntity>()

        for (i in 13 downTo 0) {
            val date = today.minusDays(i.toLong())
            val summary = generateStarterDay(date, i, userProfile)
            list.add(DailySummaryEntity.fromDomain(summary))

            if (i in listOf(0, 1, 3, 5, 6, 8, 10, 12)) {
                val workout = generateStarterWorkout(date, i, userProfile)
                workouts.add(WorkoutEntity.fromDomain(workout, date))
            }
        }

        dailySummaryDao.insertAll(list)
        workoutDao.insertWorkouts(workouts)

        val welcome = AiChatMessage(
            sender = MessageSender.COACH,
            text = """
                Welcome to **Verve**! 👋 I am your biometric performance & recovery coach.

                I analyze your overnight HRV, resting heart rate, sleep stages, and cardiovascular strain to guide your daily training and recovery.

                Today, your recovery is looking strong! Feel free to ask me questions like:
                • *"Why is my recovery score at its current level?"*
                • *"Should I train hard or take an active recovery day?"*
                • *"How did my sleep debt impact my body?"*
            """.trimIndent(),
            suggestedPrompts = listOf(
                "Why is my recovery at this score?",
                "What's my target strain today?",
                "How is my sleep debt doing?"
            )
        )
        try {
            chatMessageDao.insertMessage(ChatMessageEntity.fromDomain(welcome))
        } catch (e: Exception) {
            // Ignore
        }
    }

    private fun generateStarterDay(date: LocalDate, daysAgo: Int, profile: UserProfile): DailySummary {
        val random = Random(date.toEpochDay())
        val hrvBase = 52.0
        val hrvVariation = (random.nextDouble() - 0.48) * 18.0
        val hrv = (hrvBase + hrvVariation).coerceIn(32.0, 78.0)
        val rhr = (56 + (random.nextInt(9) - 4)).coerceIn(48, 68)
        val rr = 14.2 + (random.nextDouble() * 1.6)
        val spo2 = 97.0 + (random.nextDouble() * 2.5)

        val previewSleep = if (daysAgo == 0) SleepEngine.generatePreviewSleepData(date) else null
        val sleepDuration = previewSleep?.totalSleepMinutes ?: (7 * 60 + random.nextInt(90) - 20).coerceIn(320, 540)
        val deep = previewSleep?.deepMinutes ?: (sleepDuration * 0.20 + random.nextInt(20) - 10).toInt()
        val rem = previewSleep?.remMinutes ?: (sleepDuration * 0.22 + random.nextInt(20) - 10).toInt()
        val awake = previewSleep?.awakeMinutes ?: (random.nextInt(20) + 8)
        val light = previewSleep?.lightMinutes ?: (sleepDuration - deep - rem)
        val timeInBed = previewSleep?.timeInBedMinutes ?: (sleepDuration + awake)

        val sleepPerf = SleepEngine.calculateSleepPerformance(
            totalAsleepMinutes = sleepDuration,
            timeInBedMinutes = timeInBed,
            sleepNeedMinutes = profile.referenceNorms.sleepNeedMinutes,
            deepMinutes = deep,
            remMinutes = rem,
            lightMinutes = light,
            awakeMinutes = awake,
            fullInterruptionsCount = previewSleep?.continuity?.fullInterruptionsCount ?: 0,
            briefWakeUpsCount = previewSleep?.continuity?.briefWakeUpsCount ?: 2
        )

        val recoveryResult = RecoveryEngine.calculateRecovery(
            todayRmssd = hrv,
            historicalRmssdList = listOf(50.0, 52.0, 49.0, 54.0, 51.0, 53.0),
            todayRhr = rhr,
            historicalRhrList = listOf(57, 56, 58, 55, 56, 57),
            todaySleepMinutes = sleepDuration,
            sleepNeedMinutes = profile.referenceNorms.sleepNeedMinutes,
            todayRespiratoryRate = rr
        )

        val strainScore = if (daysAgo == 0) 11.8 else (8.0 + random.nextDouble() * 7.5).let { ((it * 10).toInt() / 10.0) }
        val steps = (7500 + random.nextInt(6000))
        val distanceKm = kotlin.math.round((steps * 0.00076) * 100.0) / 100.0
        val activeCals = (strainScore * 42.0 + 150).toInt()
        val cardioLoad = kotlin.math.round((activeCals / 6.8) * 10.0) / 10.0

        val sleepTimelineSample = previewSleep ?: SleepEngine.generatePreviewSleepData(date)

        return DailySummary(
            date = date,
            recoveryScore = recoveryResult.score,
            recoveryState = recoveryResult.state,
            strainScore = strainScore,
            targetStrainMin = recoveryResult.targetStrainMin,
            targetStrainMax = recoveryResult.targetStrainMax,
            sleepScore = sleepPerf.sleepScore,
            hrvRmssd = hrv,
            hrvBaselineMean = hrvBase,
            hrvBaselineStdDev = 6.5,
            restingHeartRate = rhr,
            rhrBaselineMean = 56.0,
            respiratoryRate = ((rr * 10).toInt() / 10.0),
            spo2 = ((spo2 * 10).toInt() / 10.0),
            skinTempDeltaCelsius = ((random.nextDouble() * 0.6 - 0.3) * 10).toInt() / 10.0,
            steps = steps,
            distanceKm = distanceKm,
            activeCalories = activeCals,
            totalCalories = activeCals + 1750,
            activeMinutes = 48 + random.nextInt(35),
            cardioLoad = cardioLoad,
            acuteCardioLoad = 84.0,
            chronicCardioLoad = 76.0,
            targetCardioLoadMin = 65.0,
            targetCardioLoadMax = 105.0,
            totalSleepMinutes = sleepDuration,
            sleepNeedMinutes = profile.referenceNorms.sleepNeedMinutes,
            sleepEfficiencyPercent = sleepPerf.efficiencyPercent,
            deepSleepMinutes = deep,
            remSleepMinutes = rem,
            lightSleepMinutes = light,
            awakeMinutes = awake,
            sleepDebtMinutes = sleepPerf.sleepDebtMinutes,
            sleepStartTimeMillis = sleepTimelineSample.startTime.toEpochMilli(),
            sleepEndTimeMillis = sleepTimelineSample.endTime.toEpochMilli(),
            napSleepMinutes = sleepTimelineSample.napMinutes,
            napCount = sleepTimelineSample.napCount,
            sleepLatencyMinutes = sleepTimelineSample.continuity.latencyMinutes,
            wasoMinutes = sleepTimelineSample.continuity.wasoMinutes,
            fullInterruptionsCount = sleepTimelineSample.continuity.fullInterruptionsCount,
            fullInterruptionsMinutes = sleepTimelineSample.continuity.fullInterruptionsMinutes,
            briefWakeUpsCount = sleepTimelineSample.continuity.briefWakeUpsCount,
            briefWakeUpsMinutes = sleepTimelineSample.continuity.briefWakeUpsMinutes,
            lowestOvernightHr = sleepTimelineSample.lowestOvernightHr,
            avgSleepingHr = sleepTimelineSample.avgSleepingHr,
            overnightHrDipPercent = sleepTimelineSample.overnightHrDipPercent,
            sleepStagesJson = SleepTimelineSerializer.encodeStages(sleepTimelineSample.stages),
            sleepHrCurveJson = SleepTimelineSerializer.encodeHrCurve(sleepTimelineSample.hrCurve),
            isCalibrated = 14 - daysAgo >= 7,
            calibrationDaysCount = (14 - daysAgo).coerceAtMost(30),
            isLiveHealthConnect = false
        )
    }

    private fun generateStarterWorkout(date: LocalDate, daysAgo: Int, profile: UserProfile): WorkoutSession {
        val titles = listOf("Morning Tempo Run", "Strength & Core Session", "Outdoor Interval Cycling", "Upper Body Hypertrophy")
        val types = listOf("Running", "Weight Training", "Cycling", "Strength")
        val idx = daysAgo % titles.size

        val start = date.atTime(8, 30).atZone(java.time.ZoneId.systemDefault()).toInstant()
        val duration = 45 + (daysAgo * 3) % 25
        val end = start.plus(duration.toLong(), ChronoUnit.MINUTES)

        val zones = HeartRateZoneDistribution(
            restMinutes = 3,
            zone1Minutes = 8,
            zone2Minutes = 16,
            zone3Minutes = 14,
            zone4Minutes = 6,
            zone5Minutes = 2
        )

        val strain = StrainEngine.calculateStrainFromZoneMinutes(zones, 56, profile.estimatedMaxHeartRate)

        return WorkoutSession(
            id = "workout_${date}_$daysAgo",
            title = titles[idx],
            exerciseType = types[idx],
            startTime = start,
            endTime = end,
            durationMinutes = duration,
            avgHeartRate = 146,
            maxHeartRate = 174,
            caloriesBurned = duration * 8 + 45,
            strainScore = strain,
            trimp = 78.4,
            zoneDistribution = zones
        )
    }

    suspend fun deleteAllData() = withContext(Dispatchers.IO) {
        dailySummaryDao.deleteAll()
        workoutDao.deleteAll()
        chatMessageDao.deleteAll()
    }

    suspend fun clearMockDataAndSync(): HealthSyncSummary = withContext(Dispatchers.IO) {
        dailySummaryDao.deleteAll()
        workoutDao.deleteAll()
        syncData()
    }

    suspend fun exportDataAsJson(): String = withContext(Dispatchers.IO) {
        try {
            val summaries = dailySummaryDao.getRecentSummariesSync(100)
            val json = JSONObject()
            json.put("app", "Verve Health")
            json.put("exportedAt", Instant.now().toString())
            val arr = JSONArray()
            for (s in summaries) {
                val item = JSONObject().apply {
                    put("date", s.date.toString())
                    put("recoveryScore", s.recoveryScore)
                    put("strainScore", s.strainScore)
                    put("sleepScore", s.sleepScore)
                    put("hrvRmssd", s.hrvRmssd)
                    put("restingHeartRate", s.restingHeartRate)
                    put("totalSleepMinutes", s.totalSleepMinutes)
                    put("steps", s.steps)
                    put("isLiveHealthConnect", s.isLiveHealthConnect)
                }
                arr.put(item)
            }
            json.put("dailySummaries", arr)
            json.toString(2)
        } catch (e: Exception) {
            "{\"error\": \"Export failed: ${e.message}\"}"
        }
    }

    data class BackgroundSyncOutcome(
        val isSuccess: Boolean,
        val isTransientFailure: Boolean,
        val importedWorkoutsCount: Int,
        val detectedCandidate: DetectedActivityCandidate?
    )

    suspend fun performBackgroundSyncAndAar(triggerNotification: Boolean = true): BackgroundSyncOutcome =
        withContext(Dispatchers.IO) {
            if (!healthConnectManager.isHealthConnectAvailable() || !healthConnectManager.hasAnyPermission()) {
                return@withContext BackgroundSyncOutcome(
                    isSuccess = false,
                    isTransientFailure = false,
                    importedWorkoutsCount = 0,
                    detectedCandidate = null
                )
            }
            return@withContext try {
                val summary = syncData()
                val detected = SyncStateBus.pendingCandidate.value
                if (triggerNotification && detected != null) {
                    maybeNotifyDetectedActivity(detected)
                }
                BackgroundSyncOutcome(
                    isSuccess = summary.isSuccess,
                    isTransientFailure = false,
                    importedWorkoutsCount = summary.workoutsCount,
                    detectedCandidate = detected
                )
            } catch (e: java.io.IOException) {
                BackgroundSyncOutcome(
                    isSuccess = false,
                    isTransientFailure = true,
                    importedWorkoutsCount = 0,
                    detectedCandidate = null
                )
            } catch (e: Exception) {
                BackgroundSyncOutcome(
                    isSuccess = false,
                    isTransientFailure = false,
                    importedWorkoutsCount = 0,
                    detectedCandidate = null
                )
            }
        }

    suspend fun evaluateRealtimeCadenceAndHeartRate(triggerNotification: Boolean = true): DetectedActivityCandidate? =
        withContext(Dispatchers.IO) {
            if (!healthConnectManager.isHealthConnectAvailable() || !healthConnectManager.hasAnyPermission()) {
                return@withContext null
            }
            val now = Instant.now()
            val windowStart = now.minus(3, ChronoUnit.HOURS)
            val today = LocalDate.now()
            val timedSteps = healthConnectManager.readTimedSteps(windowStart, now)
            val hrSamples = healthConnectManager.readTimestampedHeartRateSamples(windowStart, now)
            val rhr = dailySummaryDao.getSummaryForDateSync(today)?.restingHeartRate
                ?: userProfile.baselineRestingHeartRate
            val existingWorkouts = workoutDao.getWorkoutsForDateSync(today).map { it.toDomain() }
            evaluateAarCandidates(
                timedSteps = timedSteps,
                hrSamples = hrSamples,
                restingHeartRate = rhr,
                existingWorkouts = existingWorkouts,
                triggerNotification = triggerNotification
            )
        }

    private fun evaluateAarCandidates(
        timedSteps: List<Triple<Instant, Instant, Long>>,
        hrSamples: List<Pair<Instant, Int>>,
        restingHeartRate: Int,
        existingWorkouts: List<WorkoutSession>,
        triggerNotification: Boolean
    ): DetectedActivityCandidate? {
        val candidates = ActivityRecognitionEngine.detectActivities(
            timedSteps = timedSteps,
            hrSamples = hrSamples,
            restingHeartRate = restingHeartRate,
            maxHeartRate = userProfile.estimatedMaxHeartRate,
            userWeightKg = userProfile.weightKg,
            biologicalSex = userProfile.biologicalSex,
            existingWorkouts = existingWorkouts,
            dismissedStartEpochSeconds = getDismissedAarStartSeconds()
        )
        val topCandidate = candidates.firstOrNull()
        if (topCandidate != null) {
            setPendingDetectedActivity(topCandidate)
            if (triggerNotification) {
                maybeNotifyDetectedActivity(topCandidate)
            }
        }
        return topCandidate
    }

    private fun maybeNotifyDetectedActivity(candidate: DetectedActivityCandidate) {
        val lastNotified = prefs.getString(KEY_LAST_NOTIFIED_AAR_ID, null)
        if (lastNotified != candidate.id) {
            val posted = com.example.service.AarNotificationHelper.notifyDetectedActivity(context, candidate)
            if (posted) {
                prefs.edit().putString(KEY_LAST_NOTIFIED_AAR_ID, candidate.id).apply()
            }
        }
    }

    fun triggerDetectedActivityCandidateForPreview(
        candidate: DetectedActivityCandidate,
        postNotification: Boolean = false
    ) {
        setPendingDetectedActivity(candidate)
        if (postNotification) {
            maybeNotifyDetectedActivity(candidate)
        }
    }

    suspend fun buildPostWorkoutReviewSummary(candidate: DetectedActivityCandidate): PostWorkoutSummaryData =
        withContext(Dispatchers.IO) {
            val base = buildPostWorkoutSummary(
                workout = candidate.toWorkoutSession(),
                durationSeconds = candidate.durationSeconds,
                syncedToHealthConnect = false
            )
            base.copy(
                isAutoDetectedReview = true,
                detectedCadenceSpm = candidate.avgCadenceSpm,
                detectedSteps = candidate.totalSteps,
                detectedCandidateId = candidate.id
            )
        }

    suspend fun confirmDetectedActivity(
        candidate: DetectedActivityCandidate,
        editedTitle: String,
        editedExerciseType: String,
        editedDistanceKm: Double,
        editedCalories: Int
    ): Pair<WorkoutSession, Boolean> = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val cleanTitle = editedTitle.trim().ifBlank { candidate.title }
        val cleanType = editedExerciseType.trim().ifBlank { candidate.exerciseType }
        val exerciseCode = when {
            cleanType.contains("run", ignoreCase = true) ->
                androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
            cleanType.contains("cycl", ignoreCase = true) || cleanType.contains("bik", ignoreCase = true) ->
                androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_BIKING
            cleanType.contains("hik", ignoreCase = true) ->
                androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_HIKING
            else -> androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_WALKING
        }
        val roundedDist = kotlin.math.round(editedDistanceKm.coerceAtLeast(0.0) * 100.0) / 100.0
        val cleanCalories = editedCalories.coerceAtLeast(0)
        val pace = if (roundedDist > 0.05) (candidate.durationSeconds / 60.0) / roundedDist else null
        val workoutId = "aar_${candidate.startTime.toEpochMilli()}"

        val savedWorkout = WorkoutSession(
            id = workoutId,
            title = cleanTitle,
            exerciseType = cleanType,
            startTime = candidate.startTime,
            endTime = candidate.endTime,
            durationMinutes = candidate.durationMinutes,
            avgHeartRate = candidate.avgHeartRate,
            maxHeartRate = candidate.maxHeartRate,
            caloriesBurned = cleanCalories,
            distanceKm = roundedDist,
            avgPaceMinPerKm = pace,
            strainScore = candidate.strainScore,
            trimp = candidate.trimp,
            zoneDistribution = candidate.zoneDistribution
        )

        workoutDao.insertWorkouts(listOf(WorkoutEntity.fromDomain(savedWorkout, today)))
        deduplicateWorkoutsForDate(today)

        val existingToday = dailySummaryDao.getSummaryForDateSync(today)?.toDomain()
        if (existingToday != null) {
            // Avoid double-counting steps/calories already streamed from Health Connect StepsRecord
            val updatedSummary = if (!existingToday.isLiveHealthConnect) {
                val newCardioLoad = kotlin.math.round((existingToday.cardioLoad + savedWorkout.trimp) * 10.0) / 10.0
                val newStrain = kotlin.math.round((21.0 * (1.0 - kotlin.math.exp(-newCardioLoad / 90.0))) * 10.0) / 10.0
                existingToday.copy(
                    distanceKm = kotlin.math.round((existingToday.distanceKm + roundedDist) * 100.0) / 100.0,
                    activeCalories = existingToday.activeCalories + cleanCalories,
                    totalCalories = existingToday.totalCalories + cleanCalories,
                    activeMinutes = existingToday.activeMinutes + candidate.durationMinutes,
                    cardioLoad = newCardioLoad,
                    strainScore = newStrain.coerceIn(0.0, 21.0)
                )
            } else {
                existingToday.copy(
                    activeMinutes = maxOf(existingToday.activeMinutes, candidate.durationMinutes)
                )
            }
            dailySummaryDao.insertOrUpdate(DailySummaryEntity.fromDomain(updatedSummary))
        }

        val syncedToHc = healthConnectManager.writeWorkoutSession(
            clientRecordId = workoutId,
            title = cleanTitle,
            exerciseTypeInt = exerciseCode,
            startTime = candidate.startTime,
            endTime = candidate.endTime,
            distanceKm = roundedDist,
            activeCaloriesKcal = cleanCalories.toDouble()
        )

        markAarWindowHandled(candidate.startTime.epochSecond)
        setPendingDetectedActivity(null)
        com.example.service.AarNotificationHelper.cancelDetectedActivityNotification(context)

        Pair(savedWorkout, syncedToHc)
    }

    suspend fun discardDetectedActivity(candidate: DetectedActivityCandidate) = withContext(Dispatchers.IO) {
        markAarWindowHandled(candidate.startTime.epochSecond)
        setPendingDetectedActivity(null)
        com.example.service.AarNotificationHelper.cancelDetectedActivityNotification(context)
    }

    suspend fun deduplicateWorkoutsForDate(date: LocalDate): Int = withContext(Dispatchers.IO) {
        val current = workoutDao.getWorkoutsForDateSync(date).map { it.toDomain() }
        val result = ActivityRecognitionEngine.deduplicateWorkouts(current)
        if (result.duplicateIdsToDelete.isNotEmpty()) {
            workoutDao.deleteWorkoutsByIds(result.duplicateIdsToDelete)
        }
        result.duplicateIdsToDelete.size
    }

    private object SyncStateBus {
        val lastSyncMillis = MutableStateFlow<Long?>(null)
        val pendingCandidate = MutableStateFlow<DetectedActivityCandidate?>(null)
    }

    companion object {
        private const val KEY_LAST_SYNC_MILLIS = "last_hc_sync_millis"
        private const val KEY_PENDING_AAR_JSON = "pending_aar_candidate_json"
        private const val KEY_DISMISSED_AAR_STARTS = "dismissed_aar_starts"
        private const val KEY_LAST_NOTIFIED_AAR_ID = "last_notified_aar_id"
    }
}
