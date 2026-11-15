package com.example.data.engine

import com.example.data.model.BiologicalSex
import com.example.data.model.HeartRateZoneDistribution
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

object StrainEngine {

    /**
     * Calculates Cardiovascular Strain (0.0 - 21.0) and TRIMP from heart rate samples.
     *
     * @param heartRateSamples List of (heartRate, durationSeconds) pairs throughout the day or workout
     * @param restingHeartRate Baseline resting HR
     * @param maxHeartRate Maximum heart rate (Tanaka formula or measured)
     * @param sex Biological sex for blood lactate accumulation coefficient (k)
     */
    fun calculateStrain(
        heartRateSamples: List<Pair<Int, Int>>, // (HR in bpm, duration in seconds)
        restingHeartRate: Int,
        maxHeartRate: Int,
        sex: BiologicalSex = BiologicalSex.MALE,
        activeCalories: Double = 0.0,
        steps: Int = 0
    ): StrainResult {
        val hrReserve = max(20, maxHeartRate - restingHeartRate).toDouble()
        val k = if (sex == BiologicalSex.MALE) 1.92 else 1.67

        var sampleTrimp = 0.0
        var restSeconds = 0
        var z1Seconds = 0
        var z2Seconds = 0
        var z3Seconds = 0
        var z4Seconds = 0
        var z5Seconds = 0

        for ((hr, durationSec) in heartRateSamples) {
            val durationMinutes = durationSec / 60.0
            val fractionHrr = ((hr - restingHeartRate) / hrReserve).coerceIn(0.0, 1.0)

            // Banister TRIMP exponential accumulation for genuine cardiovascular effort (>= 25% HRR)
            if (fractionHrr >= 0.25) {
                val trimpContribution = durationMinutes * fractionHrr * 0.64 * exp(k * fractionHrr)
                sampleTrimp += trimpContribution
            }

            // Categorize into standard 5 heart rate zones based on % of Max HR
            val pctMaxHr = hr.toDouble() / maxHeartRate
            when {
                pctMaxHr >= 0.90 -> z5Seconds += durationSec
                pctMaxHr >= 0.80 -> z4Seconds += durationSec
                pctMaxHr >= 0.70 -> z3Seconds += durationSec
                pctMaxHr >= 0.60 -> z2Seconds += durationSec
                pctMaxHr >= 0.50 -> z1Seconds += durationSec
                else -> restSeconds += durationSec
            }
        }

        // Daily incidental movement TRIMP from steps & active calories
        // (Ensures Fitbit & wearable daily activity registers real strain even when raw HR streaming is disabled)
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

        // Synthesize zone minutes if heartRateSamples was empty but active movement exists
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

    /**
     * Approximate strain score from zone minutes if individual raw seconds samples are unavailable
     */
    fun calculateStrainFromZoneMinutes(
        zones: HeartRateZoneDistribution,
        restingHeartRate: Int,
        maxHeartRate: Int
    ): Double {
        // Average HR representations for each zone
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
