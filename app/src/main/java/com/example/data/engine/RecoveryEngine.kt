package com.example.data.engine

import com.example.data.model.RecoveryState
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object RecoveryEngine {

    /**
     * Calculates the Recovery Score (1 - 99%) based on Plews et al. and Buchheit ANS protocols.
     *
     * @param todayRmssd Nightly average rMSSD in milliseconds
     * @param historicalRmssdList List of prior rMSSD values (last 7 to 30 days)
     * @param todayRhr Nightly resting heart rate in bpm
     * @param historicalRhrList List of prior RHR values
     * @param todaySleepMinutes Actual sleep duration in minutes
     * @param sleepNeedMinutes Personalized sleep need in minutes
     * @param todayRespiratoryRate Breaths per minute during sleep
     * @param baselineRespiratoryRate Baseline average breaths per minute
     */
    fun calculateRecovery(
        todayRmssd: Double,
        historicalRmssdList: List<Double>,
        todayRhr: Int,
        historicalRhrList: List<Int>,
        todaySleepMinutes: Int,
        sleepNeedMinutes: Int,
        todayRespiratoryRate: Double,
        baselineRespiratoryRate: Double = 14.5
    ): RecoveryResult {
        // Natural logarithm of rMSSD to normalize right-skewed distribution
        val todayLnRmssd = ln(max(1.0, todayRmssd))
        
        val baselineLnList = if (historicalRmssdList.isNotEmpty()) {
            historicalRmssdList.map { ln(max(1.0, it)) }
        } else {
            listOf(ln(42.0)) // Population default fallback
        }

        val hrvMean = baselineLnList.average()
        val hrvStdDev = calculateStdDev(baselineLnList, hrvMean).coerceAtLeast(0.12)
        val zHrv = (todayLnRmssd - hrvMean) / hrvStdDev

        // RHR Baseline (Lower is better, so baseline - today)
        val rhrBaseline = if (historicalRhrList.isNotEmpty()) historicalRhrList.average() else 60.0
        val rhrStdDev = calculateStdDev(historicalRhrList.map { it.toDouble() }, rhrBaseline).coerceAtLeast(2.0)
        val zRhr = (rhrBaseline - todayRhr) / rhrStdDev

        // Sleep Performance Modifier
        val sleepRatio = (todaySleepMinutes.toDouble() / max(60, sleepNeedMinutes)).coerceIn(0.3, 1.3)
        val sleepModifier = when {
            sleepRatio >= 0.95 -> 1.0
            sleepRatio >= 0.85 -> 0.4
            sleepRatio >= 0.70 -> -0.4
            sleepRatio >= 0.55 -> -1.2
            else -> -2.2
        }

        // Respiratory Rate stability check (acute spike indicates immune/illness response)
        val zRr = if (todayRespiratoryRate <= 0.0) {
            0.0
        } else {
            val rrDiff = todayRespiratoryRate - baselineRespiratoryRate
            when {
                rrDiff > 1.8 -> -2.0 // Severe elevation
                rrDiff > 1.0 -> -1.0
                rrDiff < -1.0 -> 0.0
                else -> 0.5 // Stable
            }
        }

        // Composite Weighted Index
        val compositeZ = (0.50 * zHrv) + (0.30 * zRhr) + (0.15 * sleepModifier) + (0.05 * zRr)

        // Sigmoidal transfer function mapped to 1 - 99%
        val rawScore = (100.0 / (1.0 + exp(-1.15 * compositeZ))).toInt()
        val recoveryScore = rawScore.coerceIn(1, 99)

        val recoveryState = when {
            recoveryScore >= 67 -> RecoveryState.GREEN
            recoveryScore >= 34 -> RecoveryState.YELLOW
            else -> RecoveryState.RED
        }

        // Target Strain calculated directly from recovery capacity
        val (targetMin, targetMax) = when (recoveryState) {
            RecoveryState.GREEN -> Pair(13.5, 17.5)
            RecoveryState.YELLOW -> Pair(9.0, 13.5)
            RecoveryState.RED -> Pair(0.0, 9.0)
        }

        val hrvMsMean = if (historicalRmssdList.isNotEmpty()) historicalRmssdList.average() else 50.0
        val safeHrvMsMean = if (hrvMsMean.isNaN() || hrvMsMean <= 0.0) 50.0 else hrvMsMean
        val hrvMsStdDev = calculateStdDev(historicalRmssdList, safeHrvMsMean).coerceIn(4.0, 25.0)

        val safeRhrMean = if (rhrBaseline.isNaN() || rhrBaseline <= 0.0) 58.0 else rhrBaseline

        return RecoveryResult(
            score = recoveryScore,
            state = recoveryState,
            targetStrainMin = targetMin,
            targetStrainMax = targetMax,
            hrvBaselineMean = safeHrvMsMean,
            hrvBaselineStdDev = hrvMsStdDev,
            rhrBaselineMean = safeRhrMean,
            zHrv = zHrv,
            zRhr = zRhr
        )
    }

    private fun calculateStdDev(values: List<Double>, mean: Double): Double {
        if (values.size <= 1) return (mean * 0.12).coerceAtLeast(3.0)
        val validValues = values.filter { !it.isNaN() && it > 0.0 }
        if (validValues.size <= 1) return (mean * 0.12).coerceAtLeast(3.0)
        val sumSquaredDiff = validValues.sumOf { (it - mean) * (it - mean) }
        val std = sqrt(sumSquaredDiff / (validValues.size - 1))
        return if (std.isNaN() || std <= 0.0) (mean * 0.12).coerceAtLeast(3.0) else std
    }
}

data class RecoveryResult(
    val score: Int,
    val state: RecoveryState,
    val targetStrainMin: Double,
    val targetStrainMax: Double,
    val hrvBaselineMean: Double,
    val hrvBaselineStdDev: Double,
    val rhrBaselineMean: Double,
    val zHrv: Double,
    val zRhr: Double
)
