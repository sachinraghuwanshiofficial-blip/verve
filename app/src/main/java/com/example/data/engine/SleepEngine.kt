package com.example.data.engine

import kotlin.math.max
import kotlin.math.min

object SleepEngine {

    /**
     * Calculates Sleep Performance Score (0 - 100%) and stage distribution metrics
     * aligned with National Sleep Foundation (NSF) guidelines.
     */
    fun calculateSleepPerformance(
        totalAsleepMinutes: Int,
        timeInBedMinutes: Int,
        sleepNeedMinutes: Int,
        deepMinutes: Int,
        remMinutes: Int,
        lightMinutes: Int,
        awakeMinutes: Int
    ): SleepPerformanceResult {
        // 1. Duration Score (45 points max)
        val durationRatio = (totalAsleepMinutes.toDouble() / max(60, sleepNeedMinutes)).coerceIn(0.0, 1.0)
        val durationScore = durationRatio * 45.0

        // 2. Efficiency Score (20 points max, target > 85%)
        val efficiencyPct = if (timeInBedMinutes > 0) {
            ((totalAsleepMinutes.toDouble() / timeInBedMinutes) * 100).toInt().coerceIn(0, 100)
        } else {
            85
        }
        val efficiencyScore = when {
            efficiencyPct >= 90 -> 20.0
            efficiencyPct >= 85 -> 17.0
            efficiencyPct >= 75 -> 12.0
            efficiencyPct >= 65 -> 7.0
            else -> 3.0
        }

        // 3. Stage Quality Score (25 points max)
        // Optimal: Deep 15-25% (~20%), REM 20-25% (~22%)
        val totalStages = max(1, deepMinutes + remMinutes + lightMinutes + awakeMinutes).toDouble()
        val deepPct = ((deepMinutes / totalStages) * 100).toInt()
        val remPct = ((remMinutes / totalStages) * 100).toInt()
        val awakePct = ((awakeMinutes / totalStages) * 100).toInt()

        var stageScore = 0.0
        // Deep sleep points (up to 12.5)
        stageScore += when {
            deepPct in 15..25 -> 12.5
            deepPct in 10..14 -> 9.0
            deepPct > 25 -> 11.0
            else -> 5.0
        }
        // REM sleep points (up to 12.5)
        stageScore += when {
            remPct in 18..26 -> 12.5
            remPct in 12..17 -> 8.5
            remPct > 26 -> 10.0
            else -> 4.0
        }

        // 4. Restfulness / Low WASO Score (10 points max)
        val restfulnessScore = when {
            awakePct <= 10 -> 10.0
            awakePct <= 15 -> 7.0
            awakePct <= 20 -> 4.0
            else -> 1.0
        }

        val totalScore = (durationScore + efficiencyScore + stageScore + restfulnessScore).toInt().coerceIn(1, 100)
        val sleepDebt = max(0, sleepNeedMinutes - totalAsleepMinutes)

        return SleepPerformanceResult(
            sleepScore = totalScore,
            efficiencyPercent = efficiencyPct,
            sleepDebtMinutes = sleepDebt,
            deepPercent = deepPct,
            remPercent = remPct,
            awakePercent = awakePct
        )
    }
}

data class SleepPerformanceResult(
    val sleepScore: Int,
    val efficiencyPercent: Int,
    val sleepDebtMinutes: Int,
    val deepPercent: Int,
    val remPercent: Int,
    val awakePercent: Int
)
