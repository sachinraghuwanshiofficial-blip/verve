package com.example

import com.example.data.engine.RecoveryEngine
import com.example.data.engine.SleepEngine
import com.example.data.engine.StrainEngine
import com.example.data.model.BiologicalSex
import com.example.data.model.RecoveryState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun `recovery calculation produces valid score and states`() {
        val highResult = RecoveryEngine.calculateRecovery(
            todayRmssd = 68.0,
            historicalRmssdList = listOf(50.0, 52.0, 48.0, 51.0),
            todayRhr = 50,
            historicalRhrList = listOf(56, 57, 55, 56),
            todaySleepMinutes = 480,
            sleepNeedMinutes = 480,
            todayRespiratoryRate = 14.0
        )
        assertTrue("High recovery score should be in 1..99", highResult.score in 1..99)
        assertEquals(RecoveryState.GREEN, highResult.state)
        assertTrue("Target strain min should be >= 13.0 for green", highResult.targetStrainMin >= 13.0)

        val lowResult = RecoveryEngine.calculateRecovery(
            todayRmssd = 25.0,
            historicalRmssdList = listOf(50.0, 52.0, 48.0, 51.0),
            todayRhr = 68,
            historicalRhrList = listOf(56, 57, 55, 56),
            todaySleepMinutes = 280,
            sleepNeedMinutes = 480,
            todayRespiratoryRate = 17.0
        )
        assertTrue("Low recovery score should be in 1..99", lowResult.score in 1..99)
        assertEquals(RecoveryState.RED, lowResult.state)
        assertTrue("Target strain max should be <= 10.0 for red", lowResult.targetStrainMax <= 10.0)
    }

    @Test
    fun `strain calculation maps onto 0 to 21 scale`() {
        val restSamples = listOf(Pair(65, 3600))
        val restResult = StrainEngine.calculateStrain(
            heartRateSamples = restSamples,
            restingHeartRate = 56,
            maxHeartRate = 188,
            sex = BiologicalSex.MALE
        )
        assertTrue("Rest strain should be low", restResult.strainScore in 0.0..5.0)

        val workoutSamples = listOf(Pair(168, 45 * 60))
        val workoutResult = StrainEngine.calculateStrain(
            heartRateSamples = workoutSamples,
            restingHeartRate = 56,
            maxHeartRate = 188,
            sex = BiologicalSex.MALE
        )
        assertTrue("Hard workout strain should be significant", workoutResult.strainScore in 12.0..18.0)
        assertTrue("Max strain is bounded by 21.0", workoutResult.strainScore <= 21.0)
    }

    @Test
    fun `sleep performance score and debt calculation`() {
        val result = SleepEngine.calculateSleepPerformance(
            totalAsleepMinutes = 420,
            timeInBedMinutes = 480,
            sleepNeedMinutes = 480,
            deepMinutes = 85,
            remMinutes = 95,
            lightMinutes = 200,
            awakeMinutes = 40
        )
        assertTrue("Sleep score in 1..100", result.sleepScore in 1..100)
        assertEquals("Sleep debt should be 60 mins", 60, result.sleepDebtMinutes)
        assertEquals(88, result.efficiencyPercent)
    }

    @Test
    fun `strain calculates accurately from active calories and steps when HR samples are empty`() {
        val stepResult = StrainEngine.calculateStrain(
            heartRateSamples = emptyList(),
            restingHeartRate = 56,
            maxHeartRate = 188,
            sex = BiologicalSex.MALE,
            activeCalories = 420.0,
            steps = 9500
        )
        assertTrue("Strain should be non-zero from 9500 steps and 420 kcal", stepResult.strainScore > 5.0)
        assertTrue("Strain should be realistically bounded for normal daily walking", stepResult.strainScore in 6.0..14.0)
        assertTrue("Zone 1 minutes should be populated for steps", stepResult.zoneDistribution.zone1Minutes > 0)
    }

    @Test
    fun `recovery engine generates safe ms-space standard deviation and non-NaN outputs`() {
        val singleSample = RecoveryEngine.calculateRecovery(
            todayRmssd = 45.0,
            historicalRmssdList = listOf(45.0),
            todayRhr = 60,
            historicalRhrList = listOf(60),
            todaySleepMinutes = 420,
            sleepNeedMinutes = 480,
            todayRespiratoryRate = 15.0
        )
        assertTrue("HRV baseline mean must be positive and non-NaN", !singleSample.hrvBaselineMean.isNaN() && singleSample.hrvBaselineMean > 0.0)
        assertTrue("HRV baseline StdDev in ms must be >= 4.0", singleSample.hrvBaselineStdDev >= 4.0)
        assertTrue("RHR baseline mean must be non-NaN", !singleSample.rhrBaselineMean.isNaN())
    }

    @Test
    fun `active workout state computes distanceKm pace and MET calories accurately`() {
        val state = com.example.service.ActiveWorkoutState(
            isActive = true,
            activityKind = com.example.service.ActivityKind.RUNNING,
            elapsedSeconds = 1800L, // 30 minutes
            distanceMeters = 5000.0, // 5.00 km
            currentSpeedMps = 0.0,
            isGpsEnabled = true,
            userWeightKg = 70.0
        )
        assertEquals(5.0, state.distanceKm, 0.001)
        assertEquals(6.0, state.paceMinPerKm ?: 0.0, 0.01)
        // At 10.0 km/h (avgSpeedMps = 2.78 m/s), speed-adjusted running MET = 10.0 * 70 kg * 0.5h = 350 kcal
        assertEquals(350, state.estimatedActiveCalories)
        // Without GPS, uses default RUNNING MET 9.8 * 70 * 0.5 = 343 kcal
        assertEquals(343, state.copy(isGpsEnabled = false).estimatedActiveCalories)
    }

    @Test
    fun `workout tracker controller start toggle pause and reset cleanly`() {
        val controller = com.example.service.WorkoutTrackerController
        controller.stopAndReset()

        controller.startWorkout(
            kind = com.example.service.ActivityKind.CYCLING,
            useGps = true,
            weightKg = 75.0
        )
        assertTrue(controller.state.value.isActive)
        assertEquals(com.example.service.ActivityKind.CYCLING, controller.state.value.activityKind)

        controller.togglePause()
        assertTrue(controller.state.value.isPaused)

        controller.togglePause()
        assertTrue(!controller.state.value.isPaused)

        val stopped = controller.stopAndReset()
        assertTrue(stopped.isActive)
        assertTrue(!controller.state.value.isActive)
    }

    @Test
    fun `resting desk heart rate does not inflate cardio load`() {
        val deskSamples = listOf(Pair(74, 10 * 3600)) // 10h at 74 bpm
        val result = StrainEngine.calculateStrain(
            heartRateSamples = deskSamples,
            restingHeartRate = 58,
            maxHeartRate = 188,
            sex = BiologicalSex.MALE,
            activeCalories = 144.0,
            steps = 1500
        )
        // With 144 active kcal only (144 / 6.8 = 21.18 TRIMP), desk HR at 74 bpm (<25% HRR) must NOT inflate TRIMP to 80+
        assertTrue("Desk HR must not inflate TRIMP: got ${result.totalTrimp}", result.totalTrimp in 18.0..26.0)
        assertTrue("Strain should match ~144 active kcal: got ${result.strainScore}", result.strainScore in 3.5..5.5)
    }

    @Test
    fun `warmup filter suppresses erratic initial pace until 10 seconds and 10 meters`() {
        val warmupByTime = com.example.service.ActiveWorkoutState(
            isActive = true,
            activityKind = com.example.service.ActivityKind.RUNNING,
            elapsedSeconds = 6L,
            distanceMeters = 15.0,
            currentSpeedMps = 2.8,
            rollingSpeedMps = 2.6,
            isGpsEnabled = true,
            userWeightKg = 70.0
        )
        assertTrue(!warmupByTime.isPaceStable)
        assertEquals(null, warmupByTime.paceMinPerKm)
        assertEquals(null, warmupByTime.avgPaceMinPerKm)

        val warmupByDistance = warmupByTime.copy(elapsedSeconds = 12L, distanceMeters = 6.0)
        assertTrue(!warmupByDistance.isPaceStable)
        assertEquals(null, warmupByDistance.paceMinPerKm)

        val stabilized = com.example.service.ActiveWorkoutState(
            isActive = true,
            activityKind = com.example.service.ActivityKind.RUNNING,
            elapsedSeconds = 20L,
            distanceMeters = 60.0,
            currentSpeedMps = 3.0,
            rollingSpeedMps = 2.9,
            isGpsEnabled = true,
            userWeightKg = 70.0
        )
        assertTrue(stabilized.isPaceStable)
        assertEquals(5.556, stabilized.paceMinPerKm ?: 0.0, 0.05)
        assertEquals(5.747, stabilized.avgPaceMinPerKm ?: 0.0, 0.05)
    }

    @Test
    fun `sleep performance applies 50-25-15-10 weights and nap sleep debt credit`() {
        val uninterrupted = SleepEngine.calculateSleepPerformance(
            totalAsleepMinutes = 450,
            timeInBedMinutes = 460,
            sleepNeedMinutes = 480,
            deepMinutes = 95,
            remMinutes = 105,
            lightMinutes = 250,
            awakeMinutes = 10,
            fullInterruptionsCount = 0,
            briefWakeUpsCount = 0,
            napMinutes = 0
        )
        val fragmented = SleepEngine.calculateSleepPerformance(
            totalAsleepMinutes = 450,
            timeInBedMinutes = 460,
            sleepNeedMinutes = 480,
            deepMinutes = 95,
            remMinutes = 105,
            lightMinutes = 250,
            awakeMinutes = 10,
            fullInterruptionsCount = 2,
            briefWakeUpsCount = 3,
            napMinutes = 25
        )
        assertEquals(100, uninterrupted.continuityScoreComponent)
        // 100 - (2 * 15) - (3 * 3) = 61
        assertEquals(61, fragmented.continuityScoreComponent)
        assertTrue("Fragmented night must score lower", fragmented.sleepScore < uninterrupted.sleepScore)
        // Sleep need 480 - (450 + 25 nap) = 5m remaining debt
        assertEquals(5, fragmented.sleepDebtMinutes)
    }

    @Test
    fun `analyzeStageContinuity separates latency, WASO, full interruptions, and brief wake-ups`() {
        val base = java.time.Instant.parse("2026-04-01T02:44:00Z")
        val intervals = listOf(
            com.example.data.model.SleepStageInterval(
                com.example.data.model.SleepStageType.AWAKE,
                base,
                base.plusSeconds(8 * 60),
                8 // Latency: 8m
            ),
            com.example.data.model.SleepStageInterval(
                com.example.data.model.SleepStageType.LIGHT,
                base.plusSeconds(8 * 60),
                base.plusSeconds(68 * 60),
                60
            ),
            com.example.data.model.SleepStageInterval(
                com.example.data.model.SleepStageType.AWAKE,
                base.plusSeconds(68 * 60),
                base.plusSeconds(76 * 60),
                8 // Full interruption (>5m)
            ),
            com.example.data.model.SleepStageInterval(
                com.example.data.model.SleepStageType.DEEP,
                base.plusSeconds(76 * 60),
                base.plusSeconds(146 * 60),
                70
            ),
            com.example.data.model.SleepStageInterval(
                com.example.data.model.SleepStageType.AWAKE,
                base.plusSeconds(146 * 60),
                base.plusSeconds(149 * 60),
                3 // Brief wake-up (<=5m)
            ),
            com.example.data.model.SleepStageInterval(
                com.example.data.model.SleepStageType.REM,
                base.plusSeconds(149 * 60),
                base.plusSeconds(209 * 60),
                60
            ),
            com.example.data.model.SleepStageInterval(
                com.example.data.model.SleepStageType.AWAKE,
                base.plusSeconds(209 * 60),
                base.plusSeconds(215 * 60),
                6 // Trailing final wake-up (excluded from WASO)
            )
        )

        val continuity = SleepEngine.analyzeStageContinuity(intervals)
        assertEquals(8, continuity.latencyMinutes)
        assertEquals(11, continuity.wasoMinutes)
        assertEquals(1, continuity.fullInterruptionsCount)
        assertEquals(8, continuity.fullInterruptionsMinutes)
        assertEquals(1, continuity.briefWakeUpsCount)
        assertEquals(3, continuity.briefWakeUpsMinutes)
    }

    @Test
    fun `preview sleep architecture dataset matches exact target stage durations`() {
        val preview = SleepEngine.generatePreviewSleepData()
        assertEquals(473, preview.totalSleepMinutes) // 7h 53m
        assertEquals(118, preview.remMinutes)        // 1h 58m
        assertEquals(262, preview.lightMinutes)      // 4h 22m
        assertEquals(93, preview.deepMinutes)        // 1h 33m
        assertEquals(8, preview.awakeMinutes)        // 8m
        assertEquals(481, preview.timeInBedMinutes)
        assertEquals(12.0, preview.overnightHrDipPercent, 0.01)
    }

    @Test
    fun `verified analytics preview bundle matches Bevel Health Connect schema and HR metrics`() {
        val bundle = com.example.data.engine.HealthConnectAnalyticsEngine.generateVerifiedPreviewBundle()
        assertEquals(462, bundle.sleepSession.timeInBedMinutes)
        assertEquals(24, bundle.sleepSession.stages.size)
        assertEquals(1380, bundle.hrSamples.size)
        assertEquals(49, bundle.hrSamples.minOf { it.second })
        assertEquals(174, bundle.hrSamples.maxOf { it.second })
        assertEquals(12.5, bundle.sleepSession.overnightHrDipPercent, 0.01)
        assertEquals(46.4, bundle.hrvRmssd, 0.01)
        assertEquals(56, bundle.restingHr)
        assertEquals(14.6, bundle.respiratoryRate, 0.01)
        assertEquals(98.0, bundle.spo2, 0.01)
        assertEquals(8420, bundle.steps)
        assertEquals(6.38, bundle.distanceKm, 0.01)
        assertEquals(485, bundle.activeCalories)
        assertEquals(2190, bundle.totalCalories)
        assertEquals("Morning Tempo Run", bundle.workouts.first().title)
    }

    @Test
    fun `energy bank, stress vs movement classifier, and ACWR training status compute accurately`() {
        val today = java.time.LocalDate.now()
        val bundle = com.example.data.engine.HealthConnectAnalyticsEngine.generateVerifiedPreviewBundle(today)

        val (energyCurve, markers) = com.example.data.engine.HealthConnectAnalyticsEngine.computeEnergyBankTrajectory(
            startRecoveryPercent = 78,
            date = today,
            hrSamples = bundle.hrSamples,
            workouts = bundle.workouts,
            restingHeartRate = bundle.restingHr,
            maxHeartRate = 188,
            activeCalories = bundle.activeCalories
        )
        assertTrue("Energy curve must have hourly points", energyCurve.size >= 2)
        assertEquals(78, energyCurve.first().energyPercent)
        assertTrue("Energy drains below morning recovery", energyCurve.last().energyPercent < 78)
        assertEquals(1, markers.size)

        val stress = com.example.data.engine.HealthConnectAnalyticsEngine.classifyStressAndMovement(
            date = today,
            hrSamples = bundle.hrSamples,
            timedSteps = bundle.timedSteps,
            workouts = bundle.workouts,
            sleepStartMillis = bundle.sleepSession.startTime.toEpochMilli(),
            sleepEndMillis = bundle.sleepSession.endTime.toEpochMilli(),
            restingHeartRate = bundle.restingHr
        )
        assertEquals(96, stress.blocks.size)
        assertTrue("Afternoon elevated HR with near-zero steps classifies as stress", stress.stressMinutes > 0)
        assertTrue("Morning Tempo Run & walks classify as movement", stress.movementMinutes > 0)

        val optimal = com.example.data.engine.HealthConnectAnalyticsEngine.computeTrainingStatus(
            acute7dLoad = 92.0,
            chronic28dLoad = 80.0, // 1.15 ACWR -> Optimal / Productive
            workouts = bundle.workouts,
            totalDailyStrain = 12.4
        )
        assertEquals(com.example.data.engine.TrainingStatus.OPTIMAL, optimal.status)
        assertTrue("Workout strain isolated from total daily strain", optimal.workoutStrainTotal > 0.0)

        val overreaching = com.example.data.engine.HealthConnectAnalyticsEngine.computeTrainingStatus(
            acute7dLoad = 130.0,
            chronic28dLoad = 80.0, // 1.625 ACWR -> Overreaching
            workouts = bundle.workouts,
            totalDailyStrain = 16.0
        )
        assertEquals(com.example.data.engine.TrainingStatus.OVERREACHING, overreaching.status)
    }

    @Test
    fun `overlapping sleep sessions across Fitbit and Google Fit are deduplicated without 31h inflation`() {
        val bedStart = java.time.Instant.parse("2026-04-10T23:00:00Z")
        val bedEnd = bedStart.plusSeconds(450 * 60) // 7h 30m Fitbit main sleep

        val fitbitStages = listOf(
            com.example.data.model.SleepStageInterval(com.example.data.model.SleepStageType.LIGHT, bedStart, bedStart.plusSeconds(180 * 60), 180),
            com.example.data.model.SleepStageInterval(com.example.data.model.SleepStageType.DEEP, bedStart.plusSeconds(180 * 60), bedStart.plusSeconds(270 * 60), 90),
            com.example.data.model.SleepStageInterval(com.example.data.model.SleepStageType.REM, bedStart.plusSeconds(270 * 60), bedStart.plusSeconds(370 * 60), 100),
            com.example.data.model.SleepStageInterval(com.example.data.model.SleepStageType.LIGHT, bedStart.plusSeconds(370 * 60), bedEnd, 80)
        )

        val fitStart = bedStart.minusSeconds(10 * 60) // 22:50
        val fitEnd = bedEnd.plusSeconds(10 * 60)     // 06:40 (overlaps Fitbit completely)
        val duplicateFitStart = bedStart
        val duplicateFitEnd = bedEnd

        val napStart = java.time.Instant.parse("2026-04-11T14:00:00Z")
        val napEnd = napStart.plusSeconds(25 * 60) // 25m non-overlapping afternoon nap

        val inputs = listOf(
            SleepEngine.RawSleepSessionInput(
                id = "fit-main",
                startTime = fitStart,
                endTime = fitEnd,
                sourcePackage = "com.google.android.apps.fitness",
                stages = emptyList()
            ),
            SleepEngine.RawSleepSessionInput(
                id = "fitbit-main",
                startTime = bedStart,
                endTime = bedEnd,
                sourcePackage = "com.fitbit.FitbitMobile",
                stages = fitbitStages
            ),
            SleepEngine.RawSleepSessionInput(
                id = "third-duplicate",
                startTime = duplicateFitStart,
                endTime = duplicateFitEnd,
                sourcePackage = "com.thirdparty.sleep",
                stages = emptyList()
            ),
            SleepEngine.RawSleepSessionInput(
                id = "afternoon-nap",
                startTime = napStart,
                endTime = napEnd,
                sourcePackage = "com.fitbit.FitbitMobile",
                stages = emptyList()
            )
        )

        val parsed = SleepEngine.parseDeduplicatedInputs(inputs)
        val main = parsed.mainSession!!
        assertEquals("Main sleep should match 7h30m Fitbit window cleanly", 450, main.totalSleepMinutes)
        assertEquals("Time in bed must not double-count overlapping sources", 450, main.timeInBedMinutes)
        assertEquals("Non-overlapping 25m nap credited separately", 25, parsed.napMinutes)
        assertEquals(1, parsed.napCount)
    }

    @Test
    fun `strain HR sampling caps gap dt at 5 minutes and drops isolated non-workout spikes`() {
        val t0 = java.time.Instant.parse("2026-04-11T08:00:00Z")
        val rawSamples = listOf(
            t0 to 155,
            // 4-hour background gap (14,400 seconds) -> must cap at 300 seconds (5 min)
            t0.plusSeconds(4 * 3600) to 75,
            // Isolated 198 bpm optical glitch outside workout window -> must be filtered out
            t0.plusSeconds(4 * 3600 + 600) to 198,
            t0.plusSeconds(4 * 3600 + 900) to 72
        )

        val weightedNoWorkout = StrainEngine.computeWeightedHrSamples(rawSamples, activeWorkoutWindows = emptyList())
        assertEquals("Isolated spike > 185 bpm outside workout must be removed", 3, weightedNoWorkout.size)
        assertEquals("4h gap dt must be capped at 300s", 300, weightedNoWorkout.first().second)
        assertTrue("No sample > 185 bpm outside workout", weightedNoWorkout.none { it.first > 185 })

        // Verify Zone 5 minutes are 0 when sparse gap & isolated spike are sanitized
        val strainResult = StrainEngine.calculateStrain(
            heartRateSamples = weightedNoWorkout,
            restingHeartRate = 56,
            maxHeartRate = 187,
            sex = BiologicalSex.MALE
        )
        assertEquals("Zone 5 minutes must be 0", 0, strainResult.zoneDistribution.zone5Minutes)
        assertTrue("Strain must remain moderate, not 15+ NEAT inflation", strainResult.strainScore < 6.0)

        // When the 198 bpm sample is INSIDE an active ExerciseSessionRecord window, preserve it
        val workoutWindow = t0.plusSeconds(4 * 3600 + 500) to t0.plusSeconds(4 * 3600 + 1200)
        val weightedWithWorkout = StrainEngine.computeWeightedHrSamples(rawSamples, activeWorkoutWindows = listOf(workoutWindow))
        assertEquals("Workout HR sample > 185 bpm must be preserved", 4, weightedWithWorkout.size)
        assertTrue(weightedWithWorkout.any { it.first == 198 })
    }

    @Test
    fun `user profile computes Tanaka max HR, 5 HR zones, Mifflin-St Jeor BMR, and norms`() {
        val male30 = com.example.data.model.UserProfile(
            age = 30,
            biologicalSex = BiologicalSex.MALE,
            weightKg = 75.0,
            heightCm = 180.0,
            primaryGoal = com.example.data.model.PrimaryGoal.BUILD_FITNESS,
            hasCompletedOnboarding = true
        )
        // Tanaka: 208 - 0.7 * 30 = 187
        assertEquals(187, male30.estimatedMaxHeartRate)
        assertEquals(5, male30.hrZoneBounds.size)
        assertEquals(187, male30.hrZoneBounds.last().maxBpm)
        // Mifflin-St Jeor Male: 10*75 + 6.25*180 - 5*30 + 5 = 750 + 1125 - 150 + 5 = 1730 kcal
        assertEquals(1730, male30.bmrKcal)
        assertEquals(606, male30.dailyActiveCalorieTarget)
        assertEquals(480, male30.referenceNorms.sleepNeedMinutes)

        val female40 = com.example.data.model.UserProfile(
            age = 40,
            biologicalSex = BiologicalSex.FEMALE,
            weightKg = 62.0,
            heightCm = 165.0,
            primaryGoal = com.example.data.model.PrimaryGoal.IMPROVE_SLEEP,
            hasCompletedOnboarding = true
        )
        // Tanaka: 208 - 28 = 180
        assertEquals(180, female40.estimatedMaxHeartRate)
        // Mifflin-St Jeor Female: 620 + 1031.25 - 200 - 161 = 1290.25 -> 1290 kcal
        assertEquals(1290, female40.bmrKcal)
        assertEquals(510, female40.referenceNorms.sleepNeedMinutes)

        val other25 = com.example.data.model.UserProfile(
            age = 25,
            biologicalSex = BiologicalSex.OTHER,
            weightKg = 70.0,
            heightCm = 172.0,
            primaryGoal = com.example.data.model.PrimaryGoal.DAILY_WELLNESS,
            hasCompletedOnboarding = true
        )
        assertEquals(190, other25.estimatedMaxHeartRate) // round(208 - 17.5) = 190 (round-to-even)
    }

    @Test
    fun `metric catalog builds personalized info content and multi-timeframe series`() {
        val today = java.time.LocalDate.now()
        val bundle = com.example.data.engine.HealthConnectAnalyticsEngine.generateVerifiedPreviewBundle(today)
        val profile = com.example.data.model.UserProfile(
            age = 29,
            biologicalSex = BiologicalSex.MALE,
            weightKg = 72.0,
            heightCm = 178.0,
            primaryGoal = com.example.data.model.PrimaryGoal.DAILY_WELLNESS,
            hasCompletedOnboarding = true
        )
        val history = (0 until 14).map { offset ->
            val d = today.minusDays((13 - offset).toLong())
            com.example.data.model.DailySummary(
                date = d,
                recoveryScore = 72 + (offset % 12),
                recoveryState = RecoveryState.GREEN,
                strainScore = 10.5 + (offset % 4),
                targetStrainMin = 10.0,
                targetStrainMax = 14.5,
                sleepScore = 82 + (offset % 8),
                hrvRmssd = 46.0 + offset * 0.5,
                hrvBaselineMean = 48.0,
                hrvBaselineStdDev = 5.0,
                restingHeartRate = 56,
                rhrBaselineMean = 57.0,
                respiratoryRate = 14.6,
                spo2 = 98.0,
                skinTempDeltaCelsius = 0.0,
                steps = 8420 + offset * 120,
                distanceKm = 6.38,
                activeCalories = 485,
                totalCalories = 2190,
                activeMinutes = 48,
                cardioLoad = 68.0,
                totalSleepMinutes = 452,
                sleepNeedMinutes = 465,
                sleepEfficiencyPercent = 94,
                deepSleepMinutes = 90,
                remSleepMinutes = 105,
                lightSleepMinutes = 257,
                awakeMinutes = 10,
                sleepDebtMinutes = 13
            )
        }
        val todaySummary = history.last()
        val (energyCurve, markers) = com.example.data.engine.HealthConnectAnalyticsEngine.computeEnergyBankTrajectory(
            startRecoveryPercent = todaySummary.recoveryScore,
            date = today,
            hrSamples = bundle.hrSamples,
            workouts = bundle.workouts,
            restingHeartRate = todaySummary.restingHeartRate,
            maxHeartRate = profile.estimatedMaxHeartRate,
            activeCalories = todaySummary.activeCalories
        )
        val vitals = com.example.data.engine.HealthConnectAnalyticsEngine.computeHealthMonitor(
            currentHrv = todaySummary.hrvRmssd,
            currentRhr = todaySummary.restingHeartRate,
            currentRr = todaySummary.respiratoryRate,
            currentSpo2 = todaySummary.spo2,
            history7d = history
        )
        val stress = com.example.data.engine.HealthConnectAnalyticsEngine.classifyStressAndMovement(
            date = today,
            hrSamples = bundle.hrSamples,
            timedSteps = bundle.timedSteps,
            workouts = bundle.workouts,
            sleepStartMillis = bundle.sleepSession.startTime.toEpochMilli(),
            sleepEndMillis = bundle.sleepSession.endTime.toEpochMilli(),
            restingHeartRate = todaySummary.restingHeartRate
        )
        val consistency = com.example.data.engine.HealthConnectAnalyticsEngine.computeSleepConsistency(
            summaries7d = history,
            sleepNeedMinutes = profile.referenceNorms.sleepNeedMinutes
        )
        val acwr = com.example.data.engine.HealthConnectAnalyticsEngine.computeTrainingStatus(
            acute7dLoad = 78.0,
            chronic28dLoad = 70.0,
            workouts = bundle.workouts,
            totalDailyStrain = todaySummary.strainScore
        )
        val snapshot = com.example.data.engine.VerveAnalyticsSnapshot(
            date = today,
            energyTrajectory = energyCurve,
            workoutMarkers = markers,
            currentEnergyPercent = energyCurve.lastOrNull()?.energyPercent ?: todaySummary.recoveryScore,
            healthMonitorVitals = vitals,
            stressBreakdown = stress,
            sleepConsistency = consistency,
            cardioAcwr = acwr,
            todayHrSamples = bundle.hrSamples
        )

        val hrvInfo = com.example.data.model.MetricCatalog.buildInfo(
            type = com.example.data.model.MetricType.HRV,
            summary = todaySummary,
            analytics = snapshot,
            history = history,
            profile = profile
        )
        assertTrue(hrvInfo.plainEnglishExplanation.isNotBlank())
        assertTrue(hrvInfo.personalHealthyRangeFormatted.contains("ms"))
        assertEquals(2, hrvInfo.actionableAdvice.size)

        for (tf in com.example.data.model.MetricTimeframe.entries) {
            val series = com.example.data.model.MetricCatalog.buildTimeSeries(
                type = com.example.data.model.MetricType.HRV,
                timeframe = tf,
                todaySummary = todaySummary,
                analytics = snapshot,
                history = history,
                profile = profile
            )
            assertTrue("Series ${tf.label} must contain data points", series.points.isNotEmpty())
            assertTrue(series.baselineMax > series.baselineMin)
        }

        val zoneInfo = com.example.data.model.MetricCatalog.buildInfo(
            type = com.example.data.model.MetricType.ZONE_MINUTES,
            summary = todaySummary,
            analytics = snapshot,
            history = history,
            profile = profile
        )
        assertTrue(zoneInfo.title.contains("Zone"))
        assertEquals(2, zoneInfo.actionableAdvice.size)
        val zoneSeries = com.example.data.model.MetricCatalog.buildTimeSeries(
            type = com.example.data.model.MetricType.ZONE_MINUTES,
            timeframe = com.example.data.model.MetricTimeframe.SEVEN_DAYS,
            todaySummary = todaySummary,
            analytics = snapshot,
            history = history,
            profile = profile
        )
        assertTrue(zoneSeries.points.isNotEmpty())
    }

    @Test
    fun `customizable today dashboard config supports add, remove, reorder, row pairing, and persistence encoding`() {
        val defaultConfig = com.example.data.model.TodayDashboardConfig()
        assertEquals(
            com.example.data.model.TodayDashboardConfig.DEFAULT_ACTIVE_TILES,
            defaultConfig.activeTiles
        )
        assertTrue(com.example.data.model.DashboardTileId.VITALS_HRV in defaultConfig.availableTilesToAdd)

        // Add tile from library
        val withHrv = defaultConfig.withTileAdded(com.example.data.model.DashboardTileId.VITALS_HRV)
        assertTrue(com.example.data.model.DashboardTileId.VITALS_HRV in withHrv.activeTiles)
        assertTrue(com.example.data.model.DashboardTileId.VITALS_HRV !in withHrv.availableTilesToAdd)

        // Remove tile
        val withoutSteps = withHrv.withTileRemoved(com.example.data.model.DashboardTileId.STEPS)
        assertTrue(com.example.data.model.DashboardTileId.STEPS !in withoutSteps.activeTiles)
        assertTrue(com.example.data.model.DashboardTileId.STEPS in withoutSteps.availableTilesToAdd)

        // Prevent removing the last remaining tile
        val singleTileConfig = com.example.data.model.TodayDashboardConfig(
            activeTiles = listOf(com.example.data.model.DashboardTileId.READINESS_RINGS)
        )
        assertEquals(1, singleTileConfig.withTileRemoved(com.example.data.model.DashboardTileId.READINESS_RINGS).activeTiles.size)

        // Reorder tile
        val moved = defaultConfig.withTileMoved(0, 2)
        assertEquals(com.example.data.model.DashboardTileId.STEPS, moved.activeTiles[0])
        assertEquals(com.example.data.model.DashboardTileId.READINESS_RINGS, moved.activeTiles[2])

        // Row pairing: consecutive SMALL tiles pair into 2-column rows; LARGE tiles stand alone
        val rows = defaultConfig.gridRows
        assertTrue(rows.first() is com.example.data.model.DashboardGridRow.LargeTile)
        val secondRow = rows[1] as com.example.data.model.DashboardGridRow.SmallPair
        assertEquals(com.example.data.model.DashboardTileId.STEPS, secondRow.left)
        assertEquals(com.example.data.model.DashboardTileId.CAL_BURNED, secondRow.right)

        // Persistence encode / decode round-trip
        val encoded = com.example.data.model.TodayDashboardConfig.encodeTileKeys(withoutSteps.activeTiles)
        val decoded = com.example.data.model.TodayDashboardConfig.decodeTileKeys(encoded)
        assertEquals(withoutSteps.activeTiles, decoded)
    }

    @Test
    fun `automatic activity recognition detects sustained 15-min walk above 110 spm with elevated HR and filters short or resting bursts`() {
        val base = java.time.Instant.parse("2026-04-12T10:00:00Z")

        // 15-minute brisk walk at 120 spm (15 x 1-min buckets of 120 steps) + elevated HR (~118 bpm vs RHR 56)
        val walkSteps = (0 until 15).map { idx ->
            Triple(base.plusSeconds(idx * 60L), base.plusSeconds((idx + 1) * 60L), 120L)
        }
        val walkHr = (0..15).map { idx ->
            base.plusSeconds(idx * 60L) to (116 + (idx % 6))
        }

        val detected = com.example.data.engine.ActivityRecognitionEngine.detectActivities(
            timedSteps = walkSteps,
            hrSamples = walkHr,
            restingHeartRate = 56,
            maxHeartRate = 188,
            userWeightKg = 72.0,
            biologicalSex = BiologicalSex.MALE,
            now = base.plusSeconds(16 * 60L)
        )
        assertEquals(1, detected.size)
        val candidate = detected.first()
        assertEquals("Walking", candidate.exerciseType)
        assertEquals(15, candidate.durationMinutes)
        assertEquals(1800L, candidate.totalSteps)
        assertEquals(120.0, candidate.avgCadenceSpm, 0.1)
        assertEquals("We noticed a 15-minute walk! Tap to review and save.", candidate.notificationMessage)

        // Running cadence >= 145 spm classifies as Running
        val runSteps = (0 until 10).map { idx ->
            Triple(base.plusSeconds(idx * 60L), base.plusSeconds((idx + 1) * 60L), 162L)
        }
        val runHr = (0..10).map { idx -> base.plusSeconds(idx * 60L) to 156 }
        val runCandidate = com.example.data.engine.ActivityRecognitionEngine.detectActivities(
            timedSteps = runSteps,
            hrSamples = runHr,
            restingHeartRate = 56,
            maxHeartRate = 188,
            userWeightKg = 72.0,
            biologicalSex = BiologicalSex.MALE
        ).first()
        assertEquals("Running", runCandidate.exerciseType)
        assertEquals("We noticed a 10-minute run! Tap to review and save.", runCandidate.notificationMessage)

        // <= 3 minutes (180s) must NOT trigger AAR
        val shortBurst = (0 until 3).map { idx ->
            Triple(base.plusSeconds(idx * 60L), base.plusSeconds((idx + 1) * 60L), 130L)
        }
        assertTrue(
            com.example.data.engine.ActivityRecognitionEngine.detectActivities(
                timedSteps = shortBurst,
                hrSamples = walkHr,
                restingHeartRate = 56,
                maxHeartRate = 188,
                userWeightKg = 72.0,
                biologicalSex = BiologicalSex.MALE
            ).isEmpty()
        )

        // Resting HR (64 bpm) with high cadence must NOT trigger AAR
        val restingHr = (0..15).map { idx -> base.plusSeconds(idx * 60L) to 64 }
        assertTrue(
            com.example.data.engine.ActivityRecognitionEngine.detectActivities(
                timedSteps = walkSteps,
                hrSamples = restingHr,
                restingHeartRate = 56,
                maxHeartRate = 188,
                userWeightKg = 72.0,
                biologicalSex = BiologicalSex.MALE
            ).isEmpty()
        )

        // Existing workout overlapping window must suppress duplicate AAR detection
        assertTrue(
            com.example.data.engine.ActivityRecognitionEngine.detectActivities(
                timedSteps = walkSteps,
                hrSamples = walkHr,
                restingHeartRate = 56,
                maxHeartRate = 188,
                userWeightKg = 72.0,
                biologicalSex = BiologicalSex.MALE,
                existingWorkouts = listOf(candidate.toWorkoutSession())
            ).isEmpty()
        )
    }

    @Test
    fun `workout deduplication prefers verve and aar records over overlapping hc imports`() {
        val t0 = java.time.Instant.parse("2026-04-12T07:30:00Z")
        val zones = com.example.data.model.HeartRateZoneDistribution(0, 5, 10, 8, 2, 0)
        val verveSession = com.example.data.model.WorkoutSession(
            id = "verve_${t0.toEpochMilli()}",
            title = "Morning Run",
            exerciseType = "Running",
            startTime = t0,
            endTime = t0.plusSeconds(1500),
            durationMinutes = 25,
            avgHeartRate = 152,
            maxHeartRate = 171,
            caloriesBurned = 310,
            distanceKm = 4.2,
            strainScore = 10.4,
            trimp = 55.0,
            zoneDistribution = zones
        )
        val hcMirror = verveSession.copy(
            id = "hc_${t0.plusSeconds(30).toEpochMilli()}",
            startTime = t0.plusSeconds(30),
            endTime = t0.plusSeconds(1520)
        )
        val distinctWalk = verveSession.copy(
            id = "aar_${t0.plusSeconds(7200).toEpochMilli()}",
            title = "Midday Walk",
            exerciseType = "Walking",
            startTime = t0.plusSeconds(7200),
            endTime = t0.plusSeconds(8100),
            durationMinutes = 15
        )

        val result = com.example.data.engine.ActivityRecognitionEngine.deduplicateWorkouts(
            listOf(hcMirror, verveSession, distinctWalk)
        )
        assertEquals(2, result.kept.size)
        assertTrue(result.kept.any { it.id == verveSession.id })
        assertTrue(result.kept.any { it.id == distinctWalk.id })
        assertEquals(listOf(hcMirror.id), result.duplicateIdsToDelete)
    }

    @Test
    fun `sync status formatter formats syncing, empty, and relative elapsed durations cleanly`() {
        val now = 1_000_000_000L
        assertEquals("Syncing…", com.example.data.model.SyncStatusFormatter.formatRelativeSyncTime(now, now, isSyncing = true))
        assertEquals("Tap to sync", com.example.data.model.SyncStatusFormatter.formatRelativeSyncTime(null, now))
        assertEquals("Synced just now", com.example.data.model.SyncStatusFormatter.formatRelativeSyncTime(now - 20_000L, now))
        assertEquals("Synced 2m ago", com.example.data.model.SyncStatusFormatter.formatRelativeSyncTime(now - 125_000L, now))
        assertEquals("Synced 3h ago", com.example.data.model.SyncStatusFormatter.formatRelativeSyncTime(now - 3 * 3600_000L, now))
    }
}
