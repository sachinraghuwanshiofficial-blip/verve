package com.example.data.model

import kotlin.math.roundToInt

enum class BiologicalSex(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other")
}

enum class PrimaryGoal(
    val label: String,
    val subtitle: String,
    val recommendedSleepHours: Double,
    val activeCalRatioOfBmr: Double
) {
    BUILD_FITNESS(
        label = "Build Fitness",
        subtitle = "Increase aerobic capacity, VO2 max & endurance",
        recommendedSleepHours = 8.0,
        activeCalRatioOfBmr = 0.35
    ),
    IMPROVE_SLEEP(
        label = "Improve Sleep",
        subtitle = "Strengthen circadian alignment & overnight restoration",
        recommendedSleepHours = 8.5,
        activeCalRatioOfBmr = 0.25
    ),
    DAILY_WELLNESS(
        label = "Daily Wellness",
        subtitle = "Balance recovery, daily movement & stress",
        recommendedSleepHours = 7.75,
        activeCalRatioOfBmr = 0.28
    ),
    WEIGHT_MANAGEMENT(
        label = "Weight Management",
        subtitle = "Sustain consistent calorie burn & metabolic health",
        recommendedSleepHours = 7.5,
        activeCalRatioOfBmr = 0.38
    )
}

data class HrZoneBound(
    val zoneNumber: Int,
    val name: String,
    val minBpm: Int,
    val maxBpm: Int
)

data class PersonalReferenceNorms(
    val hrvMinMs: Double,
    val hrvMaxMs: Double,
    val rhrMinBpm: Int,
    val rhrMaxBpm: Int,
    val respiratoryMinBrpm: Double,
    val respiratoryMaxBrpm: Double,
    val spo2MinPercent: Double,
    val spo2MaxPercent: Double,
    val sleepNeedMinutes: Int
)

data class UserProfile(
    val age: Int = 29,
    val biologicalSex: BiologicalSex = BiologicalSex.MALE,
    val weightKg: Double = 72.0,
    val heightCm: Double = 178.0,
    val primaryGoal: PrimaryGoal = PrimaryGoal.DAILY_WELLNESS,
    val baselineRestingHeartRate: Int = 58,
    val manualMaxHeartRate: Int? = null,
    val targetSleepNeedMinutes: Int = 8 * 60,
    val hasCompletedOnboarding: Boolean = false,
    val preferImperialHeight: Boolean = false,
    val preferImperialWeight: Boolean = false,
    val useDemoDataWhenNoHealthConnect: Boolean = true,
    val hasAcceptedDisclaimer: Boolean = true,
    val aiDataSharingConsent: Boolean = true
) {
    val safeAge: Int
        get() = age.coerceIn(13, 100)

    /**
     * Tanaka formula: round(208 - 0.7 * age)
     */
    val estimatedMaxHeartRate: Int
        get() = manualMaxHeartRate ?: kotlin.math.round(208.0 - 0.7 * safeAge).toInt().coerceIn(120, 210)

    /**
     * Personalized 5-Zone HR thresholds based on estimated Max HR.
     */
    val hrZoneBounds: List<HrZoneBound>
        get() {
            val maxHr = estimatedMaxHeartRate
            return listOf(
                HrZoneBound(1, "Z1 Warm-Up", (maxHr * 0.50).roundToInt(), (maxHr * 0.60).roundToInt() - 1),
                HrZoneBound(2, "Z2 Aerobic", (maxHr * 0.60).roundToInt(), (maxHr * 0.70).roundToInt() - 1),
                HrZoneBound(3, "Z3 Tempo", (maxHr * 0.70).roundToInt(), (maxHr * 0.80).roundToInt() - 1),
                HrZoneBound(4, "Z4 Threshold", (maxHr * 0.80).roundToInt(), (maxHr * 0.90).roundToInt() - 1),
                HrZoneBound(5, "Z5 Peak", (maxHr * 0.90).roundToInt(), maxHr)
            )
        }

    /**
     * Basal Metabolic Rate via Mifflin-St Jeor equation (kcal/day).
     */
    val bmrKcal: Int
        get() {
            val sexOffset = when (biologicalSex) {
                BiologicalSex.MALE -> 5.0
                BiologicalSex.FEMALE -> -161.0
                BiologicalSex.OTHER -> -78.0
            }
            val raw = (10.0 * weightKg.coerceIn(30.0, 250.0)) +
                (6.25 * heightCm.coerceIn(100.0, 240.0)) -
                (5.0 * safeAge) + sexOffset
            return raw.roundToInt().coerceAtLeast(1000)
        }

    /**
     * Personalized daily active calorie burn target based on BMR & Primary Goal.
     */
    val dailyActiveCalorieTarget: Int
        get() = (bmrKcal * primaryGoal.activeCalRatioOfBmr).roundToInt().coerceIn(280, 1100)

    /**
     * Age- & sex-adjusted physiological reference norms.
     */
    val referenceNorms: PersonalReferenceNorms
        get() {
            val baseHrv = when {
                safeAge < 25 -> 58.0..95.0
                safeAge < 35 -> 45.0..82.0
                safeAge < 45 -> 36.0..68.0
                safeAge < 55 -> 28.0..56.0
                else -> 22.0..46.0
            }
            val sexHrvShift = when (biologicalSex) {
                BiologicalSex.MALE -> 0.0
                BiologicalSex.FEMALE -> -2.0
                BiologicalSex.OTHER -> -1.0
            }
            val rhrRange = when (biologicalSex) {
                BiologicalSex.MALE -> 48..66
                BiologicalSex.FEMALE -> 52..70
                BiologicalSex.OTHER -> 50..68
            }
            val ageSleepAdjust = when {
                safeAge < 26 -> 15
                safeAge >= 55 -> -15
                else -> 0
            }
            val goalSleepMins = (primaryGoal.recommendedSleepHours * 60.0).roundToInt() + ageSleepAdjust
            val resolvedSleepNeed = if (hasCompletedOnboarding) {
                goalSleepMins.coerceIn(420, 540)
            } else {
                targetSleepNeedMinutes.coerceIn(420, 540)
            }
            return PersonalReferenceNorms(
                hrvMinMs = (baseHrv.start + sexHrvShift).coerceAtLeast(18.0),
                hrvMaxMs = (baseHrv.endInclusive + sexHrvShift),
                rhrMinBpm = rhrRange.first,
                rhrMaxBpm = rhrRange.last,
                respiratoryMinBrpm = 12.0,
                respiratoryMaxBrpm = 18.0,
                spo2MinPercent = 95.0,
                spo2MaxPercent = 100.0,
                sleepNeedMinutes = resolvedSleepNeed
            )
        }
}
