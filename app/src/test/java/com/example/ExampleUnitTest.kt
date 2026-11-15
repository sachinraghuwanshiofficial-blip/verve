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
    fun `short run live speed updates pace immediately even before 30 meters`() {
        val state = com.example.service.ActiveWorkoutState(
            isActive = true,
            activityKind = com.example.service.ActivityKind.RUNNING,
            elapsedSeconds = 6L,
            distanceMeters = 12.0, // 12m short run
            currentSpeedMps = 2.5, // 9.0 km/h -> 6:40 min/km
            isGpsEnabled = true,
            userWeightKg = 70.0
        )
        assertEquals(6.667, state.paceMinPerKm ?: 0.0, 0.05)
        assertEquals(8.333, state.avgPaceMinPerKm ?: 0.0, 0.05)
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
}
