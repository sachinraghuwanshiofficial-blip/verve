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
        assertEquals(87, result.efficiencyPercent)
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
}
