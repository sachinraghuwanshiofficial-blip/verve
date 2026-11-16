package com.example.data.engine

import com.example.data.model.BiologicalSex
import com.example.data.model.HeartRateZoneDistribution
import java.time.Duration
import java.time.Instant
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

object StrainEngine {

    const val MAX_SAMPLE_DELTA_SECONDS = 300 // 5 minutes cap to prevent sparse gap inflation
    const val NON_WORKOUT_SPIKE_THRESHOLD_BPM = 185

    /**
     * Converts raw timestamped HR samples into duration-weighted (bpm, dtSeconds) pairs:
     * 1. Ignores isolated single-sample spikes (> 185 bpm) outside active ExerciseSessionRecord windows.
     * 2. Caps time delta `dt` between consecutive samples at 5 minutes (300 seconds) so sparse
     *    background gaps do not multiply into fake Zone 5 / inflated NEAT strain minutes.
     */
    fun computeWeightedHrSamples(
        rawSamples: List<Pair<Instant, Int>>,
        activeWorkoutWindows: List<Pair<Instant, Instant>> = emptyList()
    ): List<Pair<Int, Int>> {
        if (rawSamples.isEmpty()) return emptyList()
        val sorted = rawSamples
            .filter { it.second in 30..220 }
            .sortedBy { it.first }
        if (sorted.isEmpty()) return emptyList()

        val filtered = ArrayList<Pair<Instant, Int>>(sorted.size)
        for (i in sorted.indices) {
            val (ts, bpm) = sorted[i]
            val insideWorkout = activeWorkoutWindows.any { (wStart, wEnd) ->
                !ts.isBefore(wStart) && !ts.isAfter(wEnd)
            }
            if (!insideWorkout && bpm > NON_WORKOUT_SPIKE_THRESHOLD_BPM) {
                val prevSustainedHigh = i > 0 &&
                    sorted[i - 1].second > 165 &&
                    Duration.between(sorted[i - 1].first, ts).seconds <= 180
                val nextSustainedHigh = i < sorted.lastIndex &&
                    sorted[i + 1].second > 165 &&
                    Duration.between(ts, sorted[i + 1].first).seconds <= 180
                if (!prevSustainedHigh && !nextSustainedHigh) {
                    // Isolated optical sensor spike outside a workout -> skip
                    continue
                }
            }
            filtered.add(ts to bpm)
        }

        if (filtered.isEmpty()) return emptyList()
        val weighted = ArrayList<Pair<Int, Int>>(filtered.size)
        for (i in filtered.indices) {
            val dt = if (i < filtered.lastIndex) {
                Duration.between(filtered[i].first, filtered[i + 1].first)
                    .seconds.toInt()
                    .coerceIn(1, MAX_SAMPLE_DELTA_SECONDS)
            } else {
                15
            }
            weighted.add(filtered[i].second to dt)
        }
        return weighted
    }

    /**
     * Calculates Cardiovascular Strain (0.0 - 21.0) and TRIMP from heart rate samples.
     */
    fun calculateStrain(
        heartRateSamples: List<Pair<Int, Int>>, // (HR in bpm, duration in seconds)
        restingHeartRate: Int,
        maxHeartRate: Int,
        sex: BiologicalSex = BiologicalSex.MALE,
        activeCalories: Double = 0.0,
        steps: Int = 0
    ): StrainResult {
        val safeMaxHr = maxHeartRate.coerceIn(120, 215)
        val safeRhr = restingHeartRate.coerceIn(38, 100)
        val hrReserve = max(20, safeMaxHr - safeRhr).toDouble()
        val k = when (sex) {
            BiologicalSex.MALE -> 1.92
            BiologicalSex.FEMALE -> 1.67
            BiologicalSex.OTHER -> 1.80
        }

        var sampleTrimp = 0.0
        var restSeconds = 0
        var z1Seconds = 0
        var z2Seconds = 0
        var z3Seconds = 0
        var z4Seconds = 0
        var z5Seconds = 0

        for ((hr, durationSec) in heartRateSamples) {
            val safeDuration = durationSec.coerceAtLeast(1)
            val durationMinutes = safeDuration / 60.0
            val fractionHrr = ((hr - safeRhr) / hrReserve).coerceIn(0.0, 1.0)

            // Banister TRIMP exponential accumulation for genuine cardiovascular effort (>= 25% HRR)
            if (fractionHrr >= 0.25) {
                val trimpContribution = durationMinutes * fractionHrr * 0.64 * exp(k * fractionHrr)
                sampleTrimp += trimpContribution
            }

            // Categorize into standard 5 heart rate zones based on personalized % of Max HR
            val pctMaxHr = hr.toDouble() / safeMaxHr
            when {
                pctMaxHr >= 0.90 -> z5Seconds += safeDuration
                pctMaxHr >= 0.80 -> z4Seconds += safeDuration
                pctMaxHr >= 0.70 -> z3Seconds += safeDuration
                pctMaxHr >= 0.60 -> z2Seconds += safeDuration
                pctMaxHr >= 0.50 -> z1Seconds += safeDuration
                else -> restSeconds += safeDuration
            }
        }

        // Daily incidental movement TRIMP from steps & active calories
        val effectiveActiveKcal = when {
            activeCalories > 0.0 -> activeCalories
            steps > 0 -> steps * 0.04
            else -> 0.0
        }
        val activityTrimp = if (effectiveActiveKcal > 0.0) {
            (effectiveActiveKcal / 6.8).coerceAtLeast(0.0)
        } else {
            0.0
        }

        val totalTrimp = if (heartRateSamples.isNotEmpty()) {
            maxOf(sampleTrimp + (activityTrimp * 0.20), activityTrimp)
        } else {
            activityTrimp
        }

        // Asymptotic mapping of accumulated TRIMP onto 0.0 to 21.0 scale
        val scalingConstant = 90.0
        val rawStrain = if (totalTrimp > 0.0) {
            21.0 * (1.0 - exp(-totalTrimp / scalingConstant))
        } else {
            0.0
        }
        val formattedStrain = ((rawStrain * 10.0).roundToInt() / 10.0).coerceIn(0.0, 21.0)

        val (finalZ1, finalZ2, finalZ3) = if (heartRateSamples.isEmpty() && (steps > 0 || activeCalories > 0.0)) {
            val activeWalkMinutes = ((steps / 115).coerceIn(10, 180))
            Triple(
                (activeWalkMinutes * 0.60).toInt(),
                (activeWalkMinutes * 0.35).toInt(),
                (activeWalkMinutes * 0.05).toInt()
            )
        } else {
            Triple(z1Seconds / 60, z2Seconds / 60, z3Seconds / 60)
        }

        val zones = HeartRateZoneDistribution(
            restMinutes = restSeconds / 60,
            zone1Minutes = finalZ1,
            zone2Minutes = finalZ2,
            zone3Minutes = finalZ3,
            zone4Minutes = z4Seconds / 60,
            zone5Minutes = z5Seconds / 60
        )

        return StrainResult(
            strainScore = formattedStrain,
            totalTrimp = totalTrimp,
            zoneDistribution = zones
        )
    }

    fun calculateStrainFromZoneMinutes(
        zones: HeartRateZoneDistribution,
        restingHeartRate: Int,
        maxHeartRate: Int
    ): Double {
        val z1Hr = (restingHeartRate + (maxHeartRate - restingHeartRate) * 0.55).toInt()
        val z2Hr = (restingHeartRate + (maxHeartRate - restingHeartRate) * 0.65).toInt()
        val z3Hr = (restingHeartRate + (maxHeartRate - restingHeartRate) * 0.75).toInt()
        val z4Hr = (restingHeartRate + (maxHeartRate - restingHeartRate) * 0.85).toInt()
        val z5Hr = (restingHeartRate + (maxHeartRate - restingHeartRate) * 0.95).toInt()

        val syntheticSamples = mutableListOf<Pair<Int, Int>>()
        if (zones.zone1Minutes > 0) syntheticSamples.add(Pair(z1Hr, zones.zone1Minutes * 60))
        if (zones.zone2Minutes > 0) syntheticSamples.add(Pair(z2Hr, zones.zone2Minutes * 60))
        if (zones.zone3Minutes > 0) syntheticSamples.add(Pair(z3Hr, zones.zone3Minutes * 60))
        if (zones.zone4Minutes > 0) syntheticSamples.add(Pair(z4Hr, zones.zone4Minutes * 60))
        if (zones.zone5Minutes > 0) syntheticSamples.add(Pair(z5Hr, zones.zone5Minutes * 60))

        return calculateStrain(syntheticSamples, restingHeartRate, maxHeartRate).strainScore
    }
}

data class StrainResult(
    val strainScore: Double,
    val totalTrimp: Double,
    val zoneDistribution: HeartRateZoneDistribution
)
