package com.example.data.repository

import android.content.Context
import androidx.health.connect.client.records.SleepSessionRecord
import com.example.data.ai.GeminiCoachService
import com.example.data.engine.RecoveryEngine
import com.example.data.engine.SleepEngine
import com.example.data.engine.StrainEngine
import com.example.data.healthconnect.HealthConnectManager
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DailySummaryEntity
import com.example.data.local.VerveDatabase
import com.example.data.local.WorkoutEntity
import com.example.data.model.AiChatMessage
import com.example.data.model.BiologicalSex
import com.example.data.model.DailySummary
import com.example.data.model.HeartRateZoneDistribution
import com.example.data.model.MessageSender
import com.example.data.model.RecoveryState
import com.example.data.model.SleepStageInterval
import com.example.data.model.SleepStageType
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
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

    // In-memory user profile
    var userProfile: UserProfile = UserProfile()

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
        // Save user message
        val userMsg = AiChatMessage(sender = MessageSender.USER, text = userText)
        chatMessageDao.insertMessage(ChatMessageEntity.fromDomain(userMsg))

        // Get latest summary & history for AI context
        val today = LocalDate.now()
        val currentSummary = dailySummaryDao.getSummaryForDateSync(today)?.toDomain()
            ?: generateStarterDay(today, 0, userProfile)
        val recentSummaries = dailySummaryDao.getRecentSummariesSync(14).map { it.toDomain() }

        // Query AI Coach
        val coachText = geminiCoachService.askCoach(userText, currentSummary, userProfile, recentSummaries)
        val coachMsg = AiChatMessage(
            sender = MessageSender.COACH,
            text = coachText,
            suggestedPrompts = listOf(
                "How does my sleep affect my recovery?",
                "What's my optimal workout today?",
                "Analyze my 7-day HRV trend"
            )
        )
        chatMessageDao.insertMessage(ChatMessageEntity.fromDomain(coachMsg))
        coachMsg
    }

    suspend fun syncData() = withContext(Dispatchers.IO) {
        val hasAny = healthConnectManager.hasAnyPermission()
        val today = LocalDate.now()

        if (hasAny) {
            // 1. Sync historical 14-day data from Health Connect to calibrate real physiological baselines
            syncHistoryFromHealthConnect(days = 14)
            // 2. Sync today's live data
            syncFromHealthConnect(today)
        } else {
            // Seed initial baseline data if database is empty so UI is operational before permission grant
            val count = dailySummaryDao.getRecentSummariesSync(1).size
            if (count == 0) {
                seedInitialHistoricalData()
            }
        }
    }

    private suspend fun syncFromHealthConnect(today: LocalDate) {
        val zoneId = java.time.ZoneId.systemDefault()
        val startOfDay = today.atStartOfDay(zoneId).toInstant()
        val endOfDay = Instant.now()
        // Widen sleep window to 36 hours so early-evening sleep starts and prior-night sleeps are captured
        val sleepWindowStart = startOfDay.minus(36, ChronoUnit.HOURS)

        // 1. Read vitals with fallback to historical user averages if wearable sensor was not worn
        val pastSummaries = dailySummaryDao.getRecentSummariesSync(30)
        val defaultHrv = if (pastSummaries.isNotEmpty()) pastSummaries.map { it.hrvRmssd }.average() else 52.0
        val defaultRhr = if (pastSummaries.isNotEmpty()) pastSummaries.map { it.restingHeartRate }.average().toInt() else 58

        val liveHrv = healthConnectManager.readNightlyHrv(sleepWindowStart, endOfDay)
        val hrv = liveHrv ?: defaultHrv

        val liveRhr = healthConnectManager.readRestingHeartRate(sleepWindowStart, endOfDay)
        val rhr = liveRhr ?: defaultRhr

        val rr = healthConnectManager.readRespiratoryRate(sleepWindowStart, endOfDay) ?: 14.8
        val spo2 = healthConnectManager.readOxygenSaturation(sleepWindowStart, endOfDay) ?: 98.0
        val steps = healthConnectManager.readSteps(startOfDay, endOfDay).toInt()
        val activeCalories = healthConnectManager.readActiveCalories(startOfDay, endOfDay)
        val totalCalories = healthConnectManager.readTotalCalories(startOfDay, endOfDay).let {
            if (it > 0.0) it.toInt() else (activeCalories + 1650).toInt()
        }

        // 2. Read sleep records from Health Connect
        val sleepRecords = healthConnectManager.readSleepSessions(sleepWindowStart, endOfDay)
        var totalSleepMinutes = 0
        var deepMinutes = 0
        var remMinutes = 0
        var lightMinutes = 0
        var awakeMinutes = 0

        // Select the most recent sleep session that ended in the last 24 hours
        val recentSleep = sleepRecords.firstOrNull { it.endTime.isAfter(startOfDay.minus(20, ChronoUnit.HOURS)) }
        if (recentSleep != null) {
            val sessionMinutes = ChronoUnit.MINUTES.between(recentSleep.startTime, recentSleep.endTime).toInt()
            totalSleepMinutes = sessionMinutes

            if (recentSleep.stages.isNotEmpty()) {
                for (stage in recentSleep.stages) {
                    val stageMinutes = ChronoUnit.MINUTES.between(stage.startTime, stage.endTime).toInt()
                    when (stage.stage) {
                        SleepSessionRecord.STAGE_TYPE_DEEP -> deepMinutes += stageMinutes
                        SleepSessionRecord.STAGE_TYPE_REM -> remMinutes += stageMinutes
                        SleepSessionRecord.STAGE_TYPE_LIGHT -> lightMinutes += stageMinutes
                        SleepSessionRecord.STAGE_TYPE_AWAKE -> awakeMinutes += stageMinutes
                    }
                }
            } else {
                // Approximate standard healthy stage distribution if device writes aggregate sleep session
                deepMinutes = (totalSleepMinutes * 0.20).toInt()
                remMinutes = (totalSleepMinutes * 0.22).toInt()
                awakeMinutes = (totalSleepMinutes * 0.08).toInt()
                lightMinutes = (totalSleepMinutes - deepMinutes - remMinutes - awakeMinutes).coerceAtLeast(0)
            }
        } else {
            // Check if existing summary for today has cached sleep
            val existing = dailySummaryDao.getSummaryForDateSync(today)
            if (existing != null && existing.totalSleepMinutes > 0) {
                totalSleepMinutes = existing.totalSleepMinutes
                deepMinutes = existing.deepSleepMinutes
                remMinutes = existing.remSleepMinutes
                lightMinutes = existing.lightSleepMinutes
                awakeMinutes = existing.awakeMinutes
            } else {
                // Normal adult baseline sleep if device has not yet synced today's sleep
                totalSleepMinutes = 7 * 60 + 15
                deepMinutes = 80
                remMinutes = 95
                lightMinutes = 220
                awakeMinutes = 40
            }
        }

        // 3. Read heart rate & workouts for strain calculation
        val hrSamples = healthConnectManager.readHeartRateSamples(startOfDay, endOfDay)
        val strainResult = StrainEngine.calculateStrain(
            heartRateSamples = hrSamples,
            restingHeartRate = rhr,
            maxHeartRate = userProfile.estimatedMaxHeartRate,
            sex = userProfile.biologicalSex,
            activeCalories = activeCalories,
            steps = steps
        )

        // 4. Ingest any workouts logged in Health Connect today
        val exerciseSessions = healthConnectManager.readWorkouts(startOfDay, endOfDay)
        val workoutsList = mutableListOf<WorkoutEntity>()
        for (session in exerciseSessions) {
            val duration = ChronoUnit.MINUTES.between(session.startTime, session.endTime).toInt()
            val sessionTitle = session.title ?: session.notes ?: "Recorded Workout"
            val workoutStrain = (strainResult.strainScore * 0.7).coerceIn(4.0, 18.0)
            val workout = WorkoutSession(
                id = "hc_${session.metadata.id ?: session.startTime.toEpochMilli()}",
                title = sessionTitle,
                exerciseType = "Workout",
                startTime = session.startTime,
                endTime = session.endTime,
                durationMinutes = duration,
                avgHeartRate = 142,
                maxHeartRate = 168,
                caloriesBurned = (duration * 7.5).toInt(),
                strainScore = ((workoutStrain * 10).toInt() / 10.0),
                trimp = workoutStrain * 6.5,
                zoneDistribution = strainResult.zoneDistribution
            )
            workoutsList.add(WorkoutEntity.fromDomain(workout, today))
        }
        if (workoutsList.isNotEmpty()) {
            workoutDao.insertWorkouts(workoutsList)
        }

        // 5. Calculate Sleep Performance
        val sleepResult = SleepEngine.calculateSleepPerformance(
            totalAsleepMinutes = totalSleepMinutes,
            timeInBedMinutes = totalSleepMinutes + awakeMinutes,
            sleepNeedMinutes = userProfile.targetSleepNeedMinutes,
            deepMinutes = deepMinutes,
            remMinutes = remMinutes,
            lightMinutes = lightMinutes,
            awakeMinutes = awakeMinutes
        )

        // 6. Calculate Recovery against historical baseline
        val pastHrv = pastSummaries.map { it.hrvRmssd }
        val pastRhr = pastSummaries.map { it.restingHeartRate }

        val recoveryResult = RecoveryEngine.calculateRecovery(
            todayRmssd = hrv,
            historicalRmssdList = pastHrv,
            todayRhr = rhr,
            historicalRhrList = pastRhr,
            todaySleepMinutes = totalSleepMinutes,
            sleepNeedMinutes = userProfile.targetSleepNeedMinutes,
            todayRespiratoryRate = rr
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
            respiratoryRate = rr,
            spo2 = spo2,
            skinTempDeltaCelsius = 0.1,
            steps = steps,
            activeCalories = if (activeCalories > 0.0) activeCalories.toInt() else (strainResult.totalTrimp * 6.5).toInt().coerceAtLeast(150),
            totalCalories = totalCalories,
            activeMinutes = (strainResult.zoneDistribution.zone2Minutes + strainResult.zoneDistribution.zone3Minutes + strainResult.zoneDistribution.zone4Minutes + strainResult.zoneDistribution.zone5Minutes),
            totalSleepMinutes = totalSleepMinutes,
            sleepNeedMinutes = userProfile.targetSleepNeedMinutes,
            sleepEfficiencyPercent = sleepResult.efficiencyPercent,
            deepSleepMinutes = deepMinutes,
            remSleepMinutes = remMinutes,
            lightSleepMinutes = lightMinutes,
            awakeMinutes = awakeMinutes,
            sleepDebtMinutes = sleepResult.sleepDebtMinutes,
            isCalibrated = pastSummaries.size >= 7,
            calibrationDaysCount = pastSummaries.size.coerceAtMost(30)
        )

        dailySummaryDao.insertOrUpdate(DailySummaryEntity.fromDomain(summary))
    }

    private suspend fun syncHistoryFromHealthConnect(days: Int) {
        val zoneId = java.time.ZoneId.systemDefault()
        val today = LocalDate.now()

        for (i in days downTo 1) {
            val date = today.minusDays(i.toLong())
            val dayStart = date.atStartOfDay(zoneId).toInstant()
            val dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant()
            val sleepStart = dayStart.minus(30, ChronoUnit.HOURS)

            try {
                val steps = healthConnectManager.readSteps(dayStart, dayEnd).toInt()
                val liveHrv = healthConnectManager.readNightlyHrv(sleepStart, dayEnd)
                val liveRhr = healthConnectManager.readRestingHeartRate(sleepStart, dayEnd)
                val activeCals = healthConnectManager.readActiveCalories(dayStart, dayEnd)

                // If Health Connect has historical records for this day, save them
                if (steps > 0 || liveHrv != null || liveRhr != null) {
                    val sleepSessions = healthConnectManager.readSleepSessions(sleepStart, dayEnd)
                    var sleepMins = 0
                    var deep = 0
                    var rem = 0
                    var light = 0
                    var awake = 0

                    val session = sleepSessions.firstOrNull { it.endTime.isAfter(dayStart.minus(18, ChronoUnit.HOURS)) }
                    if (session != null) {
                        sleepMins = ChronoUnit.MINUTES.between(session.startTime, session.endTime).toInt()
                        deep = (sleepMins * 0.20).toInt()
                        rem = (sleepMins * 0.22).toInt()
                        awake = (sleepMins * 0.08).toInt()
                        light = (sleepMins - deep - rem - awake).coerceAtLeast(0)
                    } else {
                        sleepMins = 7 * 60 + 20
                        deep = 85
                        rem = 90
                        light = 225
                        awake = 40
                    }

                    val hr = liveHrv ?: 52.0
                    val resting = liveRhr ?: 58

                    val strain = StrainEngine.calculateStrain(
                        heartRateSamples = emptyList(),
                        restingHeartRate = resting,
                        maxHeartRate = userProfile.estimatedMaxHeartRate,
                        sex = userProfile.biologicalSex,
                        activeCalories = activeCals,
                        steps = steps
                    )

                    val sleepPerf = SleepEngine.calculateSleepPerformance(
                        totalAsleepMinutes = sleepMins,
                        timeInBedMinutes = sleepMins + awake,
                        sleepNeedMinutes = userProfile.targetSleepNeedMinutes,
                        deepMinutes = deep,
                        remMinutes = rem,
                        lightMinutes = light,
                        awakeMinutes = awake
                    )

                    val recovery = RecoveryEngine.calculateRecovery(
                        todayRmssd = hr,
                        historicalRmssdList = listOf(50.0, 52.0, 54.0),
                        todayRhr = resting,
                        historicalRhrList = listOf(58, 57, 59),
                        todaySleepMinutes = sleepMins,
                        sleepNeedMinutes = userProfile.targetSleepNeedMinutes,
                        todayRespiratoryRate = 14.5
                    )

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
                        respiratoryRate = 14.5,
                        spo2 = 98.0,
                        skinTempDeltaCelsius = 0.0,
                        steps = steps,
                        activeCalories = if (activeCals > 0.0) activeCals.toInt() else (strain.totalTrimp * 6.5).toInt().coerceAtLeast(150),
                        totalCalories = (activeCals + 1750).toInt(),
                        activeMinutes = 45,
                        totalSleepMinutes = sleepMins,
                        sleepNeedMinutes = userProfile.targetSleepNeedMinutes,
                        sleepEfficiencyPercent = sleepPerf.efficiencyPercent,
                        deepSleepMinutes = deep,
                        remSleepMinutes = rem,
                        lightSleepMinutes = light,
                        awakeMinutes = awake,
                        sleepDebtMinutes = sleepPerf.sleepDebtMinutes,
                        isCalibrated = true,
                        calibrationDaysCount = 14
                    )
                    dailySummaryDao.insertOrUpdate(DailySummaryEntity.fromDomain(historicalSummary))
                }
            } catch (e: Exception) {
                // Continue with next day
            }
        }
    }

    suspend fun seedInitialHistoricalData() = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val list = mutableListOf<DailySummaryEntity>()
        val workouts = mutableListOf<WorkoutEntity>()

        // Generate 14 days of realistic historical physiological data
        for (i in 13 downTo 0) {
            val date = today.minusDays(i.toLong())
            val summary = generateStarterDay(date, i, userProfile)
            list.add(DailySummaryEntity.fromDomain(summary))

            // Add workouts for select days
            if (i in listOf(0, 1, 3, 5, 6, 8, 10, 12)) {
                val workout = generateStarterWorkout(date, i, userProfile)
                workouts.add(WorkoutEntity.fromDomain(workout, date))
            }
        }

        dailySummaryDao.insertAll(list)
        workoutDao.insertWorkouts(workouts)

        // Seed initial greeting message from AI Coach
        val count = chatMessageDao.getAllMessages()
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
        chatMessageDao.insertMessage(ChatMessageEntity.fromDomain(welcome))
    }

    private fun generateStarterDay(date: LocalDate, daysAgo: Int, profile: UserProfile): DailySummary {
        val random = Random(date.toEpochDay())
        // Realistic fluctuating HRV around baseline of 52ms
        val hrvBase = 52.0
        val hrvVariation = (random.nextDouble() - 0.48) * 18.0
        val hrv = (hrvBase + hrvVariation).coerceIn(32.0, 78.0)
        val rhr = (56 + (random.nextInt(9) - 4)).coerceIn(48, 68)
        val rr = 14.2 + (random.nextDouble() * 1.6)
        val spo2 = 97.0 + (random.nextDouble() * 2.5)

        val sleepDuration = (7 * 60 + random.nextInt(90) - 20).coerceIn(320, 540)
        val deep = (sleepDuration * 0.20 + random.nextInt(20) - 10).toInt()
        val rem = (sleepDuration * 0.22 + random.nextInt(20) - 10).toInt()
        val awake = random.nextInt(35) + 20
        val light = sleepDuration - deep - rem

        val sleepPerf = SleepEngine.calculateSleepPerformance(
            totalAsleepMinutes = sleepDuration,
            timeInBedMinutes = sleepDuration + awake,
            sleepNeedMinutes = profile.targetSleepNeedMinutes,
            deepMinutes = deep,
            remMinutes = rem,
            lightMinutes = light,
            awakeMinutes = awake
        )

        val recoveryResult = RecoveryEngine.calculateRecovery(
            todayRmssd = hrv,
            historicalRmssdList = listOf(50.0, 52.0, 49.0, 54.0, 51.0, 53.0),
            todayRhr = rhr,
            historicalRhrList = listOf(57, 56, 58, 55, 56, 57),
            todaySleepMinutes = sleepDuration,
            sleepNeedMinutes = profile.targetSleepNeedMinutes,
            todayRespiratoryRate = rr
        )

        val strainScore = if (daysAgo == 0) 11.8 else (8.0 + random.nextDouble() * 7.5).let { ((it * 10).toInt() / 10.0) }
        val steps = (7500 + random.nextInt(6000))
        val activeCals = (strainScore * 42.0 + 150).toInt()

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
            activeCalories = activeCals,
            totalCalories = activeCals + 1750,
            activeMinutes = 48 + random.nextInt(35),
            totalSleepMinutes = sleepDuration,
            sleepNeedMinutes = profile.targetSleepNeedMinutes,
            sleepEfficiencyPercent = sleepPerf.efficiencyPercent,
            deepSleepMinutes = deep,
            remSleepMinutes = rem,
            lightSleepMinutes = light,
            awakeMinutes = awake,
            sleepDebtMinutes = sleepPerf.sleepDebtMinutes,
            isCalibrated = 14 - daysAgo >= 7,
            calibrationDaysCount = (14 - daysAgo).coerceAtMost(30)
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

    suspend fun exportDataAsJson(): String = withContext(Dispatchers.IO) {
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
            }
            arr.put(item)
        }
        json.put("dailySummaries", arr)
        json.toString(2)
    }
}
