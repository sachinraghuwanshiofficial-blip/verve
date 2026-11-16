package com.example.data.model

import com.example.data.engine.VerveAnalyticsSnapshot
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class MetricType(val routeKey: String, val displayTitle: String) {
    RECOVERY("recovery", "Recovery Score"),
    STRAIN("strain", "Daily Strain"),
    ENERGY_BANK("energy_bank", "Energy Bank"),
    STRESS_MOVEMENT("stress_movement", "Stress & Movement"),
    HRV("hrv", "HRV"),
    RESTING_HR("resting_hr", "Resting HR"),
    RESP_RATE("resp_rate", "Resp Rate"),
    SPO2("spo2", "SpO2"),
    CARDIO_LOAD("cardio_load", "Cardio Load"),
    STEPS("steps", "Steps"),
    ACTIVE_CALORIES("active_calories", "Active Cal"),
    DISTANCE("distance", "Distance"),
    ZONE_MINUTES("zone_minutes", "Zone Minutes"),
    SLEEP_PERFORMANCE("sleep_performance", "Sleep Performance"),
    SLEEP_CONSISTENCY("sleep_consistency", "Sleep Consistency");

    companion object {
        fun fromRouteKey(key: String?): MetricType =
            entries.firstOrNull { it.routeKey == key } ?: RECOVERY
    }
}

enum class MetricTimeframe(val label: String, val days: Int) {
    ONE_DAY("1D", 1),
    THREE_DAYS("3D", 3),
    SEVEN_DAYS("7D", 7),
    THIRTY_DAYS("30D", 30)
}

enum class MetricStatusTag(val label: String) {
    BELOW_RANGE("Below Range"),
    OPTIMAL("Optimal"),
    ELEVATED("Elevated")
}

data class MetricInfoContent(
    val type: MetricType,
    val title: String,
    val plainEnglishExplanation: String,
    val currentValueFormatted: String,
    val sevenDayAvgFormatted: String,
    val personalHealthyRangeFormatted: String,
    val statusTag: MetricStatusTag,
    val actionableAdvice: List<String>
)

data class MetricChartPoint(
    val shortLabel: String,
    val timestampLabel: String,
    val value: Double,
    val formattedValue: String,
    val deltaVsBaseline: String
)

data class MetricTimeSeriesData(
    val type: MetricType,
    val timeframe: MetricTimeframe,
    val points: List<MetricChartPoint>,
    val baselineMin: Double,
    val baselineMax: Double,
    val baselineLabel: String,
    val unit: String,
    val periodAvgFormatted: String,
    val minFormatted: String,
    val maxFormatted: String,
    val trendPercent: Double,
    val trendLabel: String
)

object MetricCatalog {

    fun buildInfo(
        type: MetricType,
        summary: DailySummary,
        analytics: VerveAnalyticsSnapshot,
        history: List<DailySummary>,
        profile: UserProfile
    ): MetricInfoContent {
        val norms = profile.referenceNorms
        val recent7 = history.sortedBy { it.date }.takeLast(7).ifEmpty { listOf(summary) }
        val goalLabel = profile.primaryGoal.label

        return when (type) {
            MetricType.HRV -> {
                val avg = recent7.map { it.hrvRmssd }.filter { it > 0 }.ifEmpty { listOf(summary.hrvRmssd) }.average()
                val status = when {
                    summary.hrvRmssd < norms.hrvMinMs -> MetricStatusTag.BELOW_RANGE
                    summary.hrvRmssd > norms.hrvMaxMs -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "Prioritize low-intensity Zone 1–2 movement and avoid late-evening meals or alcohol so your nervous system can rebound.",
                        "For your \"$goalLabel\" goal, aim for ${(norms.sleepNeedMinutes / 60.0).let { String.format(Locale.US, "%.1f", it) }}h sleep tonight to raise overnight HRV."
                    )
                    MetricStatusTag.OPTIMAL -> listOf(
                        "Your autonomic balance matches healthy norms for age ${profile.safeAge}; you are cleared for planned intensity.",
                        "Keep your wake-time consistent within ±30 min to lock in steady parasympathetic recovery."
                    )
                    MetricStatusTag.ELEVATED -> listOf(
                        "High parasympathetic rebound signals strong readiness—great window for peak aerobic or threshold training.",
                        "Fuel adequately (${profile.dailyActiveCalorieTarget} kcal active target) and hydrate after hard sessions."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Heart Rate Variability (HRV)",
                    plainEnglishExplanation = "Measures the tiny millisecond differences between heartbeats while you sleep. Higher HRV generally reflects a calm, well-recovered nervous system ready to handle training or daily stress.",
                    currentValueFormatted = "${String.format(Locale.US, "%.1f", summary.hrvRmssd)} ms",
                    sevenDayAvgFormatted = "${String.format(Locale.US, "%.1f", avg)} ms",
                    personalHealthyRangeFormatted = "${norms.hrvMinMs.toInt()}–${norms.hrvMaxMs.toInt()} ms",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.RESTING_HR -> {
                val avg = recent7.map { it.restingHeartRate.toDouble() }.filter { it > 0 }.ifEmpty { listOf(summary.restingHeartRate.toDouble()) }.average()
                val status = when {
                    summary.restingHeartRate < norms.rhrMinBpm -> MetricStatusTag.BELOW_RANGE
                    summary.restingHeartRate > norms.rhrMaxBpm -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.ELEVATED -> listOf(
                        "An elevated morning pulse often signals dehydration, accumulated fatigue, or mild immune stress—swap intervals for light walking.",
                        "Drink 500 ml of water with electrolytes and target an earlier wind-down tonight."
                    )
                    MetricStatusTag.OPTIMAL -> listOf(
                        "Your heart is pumping efficiently at rest within your personal ${norms.rhrMinBpm}–${norms.rhrMaxBpm} bpm norm.",
                        "Maintain 2–3 weekly Zone 2 sessions (${profile.hrZoneBounds[1].minBpm}–${profile.hrZoneBounds[1].maxBpm} bpm) to further lower resting HR."
                    )
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "A low resting HR typically reflects strong aerobic conditioning; ensure you feel energized and free of dizziness.",
                        "Keep steady fueling around workouts to support your \"$goalLabel\" plan."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Resting Heart Rate",
                    plainEnglishExplanation = "Your lowest sustained heart rate while sleeping or completely at rest. A lower, steady Resting HR means your heart muscle delivers oxygen more efficiently with each beat.",
                    currentValueFormatted = "${summary.restingHeartRate} bpm",
                    sevenDayAvgFormatted = "${avg.roundToInt()} bpm",
                    personalHealthyRangeFormatted = "${norms.rhrMinBpm}–${norms.rhrMaxBpm} bpm",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.RESP_RATE -> {
                val cur = if (summary.respiratoryRate > 0.0) summary.respiratoryRate else 14.6
                val avg = recent7.map { it.respiratoryRate }.filter { it > 0.0 }.ifEmpty { listOf(cur) }.average()
                val status = when {
                    cur < norms.respiratoryMinBrpm -> MetricStatusTag.BELOW_RANGE
                    cur > norms.respiratoryMaxBrpm -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.ELEVATED -> listOf(
                        "Breathing faster than usual overnight can indicate respiratory irritation, altitude, or high systemic stress.",
                        "Keep today's strain conservative and focus on nasal breathing recovery and hydration."
                    )
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "Your breathing cadence is slower and deep—ensure your bedroom is well-ventilated and track how rested you feel.",
                        "Stick to consistent sleep timing to stabilize overnight autonomic rhythms."
                    )
                    MetricStatusTag.OPTIMAL -> listOf(
                        "Steady breathing between ${norms.respiratoryMinBrpm.toInt()}–${norms.respiratoryMaxBrpm.toInt()} breaths/min indicates calm overnight physiology.",
                        "No respiratory red flags detected—follow your daily target strain window."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Respiratory Rate",
                    plainEnglishExplanation = "Counts how many breaths you take per minute during sleep. Because breathing rate changes very little from night to night, sudden spikes are an early signal of stress or illness.",
                    currentValueFormatted = "${String.format(Locale.US, "%.1f", cur)} brpm",
                    sevenDayAvgFormatted = "${String.format(Locale.US, "%.1f", avg)} brpm",
                    personalHealthyRangeFormatted = "${String.format(Locale.US, "%.0f", norms.respiratoryMinBrpm)}–${String.format(Locale.US, "%.0f", norms.respiratoryMaxBrpm)} brpm",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.SPO2 -> {
                val cur = if (summary.spo2 > 0.0) summary.spo2 else 98.0
                val avg = recent7.map { it.spo2 }.filter { it > 0.0 }.ifEmpty { listOf(cur) }.average()
                val status = if (cur < norms.spo2MinPercent) MetricStatusTag.BELOW_RANGE else MetricStatusTag.OPTIMAL
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "Readings below 95% can occur at high altitude, from loose wearable fit, or fragmented breathing during sleep.",
                        "Tighten your wearable strap gently tonight and favor side-sleeping; seek clinical guidance if dips persist."
                    )
                    else -> listOf(
                        "Blood oxygen saturation is well within the healthy 95%–100% range for efficient tissue delivery.",
                        "Aerobic Zone 2–3 work supports capillary density and oxygen transport."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Blood Oxygen (SpO2)",
                    plainEnglishExplanation = "Estimates the percentage of oxygen-carrying red blood cells circulating in your bloodstream overnight. Healthy levels stay consistently between 95% and 100%.",
                    currentValueFormatted = "${String.format(Locale.US, "%.1f", cur)}%",
                    sevenDayAvgFormatted = "${String.format(Locale.US, "%.1f", avg)}%",
                    personalHealthyRangeFormatted = "95%–100%",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.RECOVERY -> {
                val avg = recent7.map { it.recoveryScore.toDouble() }.average()
                val status = when {
                    summary.recoveryScore < 34 -> MetricStatusTag.BELOW_RANGE
                    summary.recoveryScore >= 67 -> MetricStatusTag.OPTIMAL
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (summary.recoveryState) {
                    RecoveryState.RED -> listOf(
                        "Focus on active recovery (easy walk, mobility, hydration) and keep strain under ${summary.targetStrainMax}.",
                        "Eliminate sleep debt by going to bed 30–45 minutes earlier tonight."
                    )
                    RecoveryState.YELLOW -> listOf(
                        "Train at moderate aerobic effort (${summary.targetStrainMin}–${summary.targetStrainMax}) without pushing to exhaustion.",
                        "Include 10 minutes of post-workout cooldown breathing to boost tonight's HRV."
                    )
                    RecoveryState.GREEN -> listOf(
                        "Your body is primed for high output—ideal day for key intervals or strength progression (${summary.targetStrainMin}–${summary.targetStrainMax}).",
                        "Match higher training output with protein and carbohydrate replenishment."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Recovery Score",
                    plainEnglishExplanation = "Combines overnight HRV, Resting Heart Rate, and sleep restoration compared to your personal baseline. It tells you how ready your body is to take on physical or mental stress today.",
                    currentValueFormatted = "${summary.recoveryScore}%",
                    sevenDayAvgFormatted = "${avg.roundToInt()}%",
                    personalHealthyRangeFormatted = "67%–99% (Green)",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.STRAIN -> {
                val avg = recent7.map { it.strainScore }.average()
                val status = when {
                    summary.strainScore < summary.targetStrainMin -> MetricStatusTag.BELOW_RANGE
                    summary.strainScore > summary.targetStrainMax -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "You still have headroom inside today's ${summary.targetStrainMin}–${summary.targetStrainMax} target window.",
                        "A brisk 25-minute Zone 2–3 session (${profile.hrZoneBounds[1].minBpm}–${profile.hrZoneBounds[2].maxBpm} bpm) will move you right into target."
                    )
                    MetricStatusTag.OPTIMAL -> listOf(
                        "You hit your personalized strain sweet spot—stimulating fitness without digging into tomorrow's recovery.",
                        "Shift focus to hydration, nutrition, and winding down cleanly tonight."
                    )
                    MetricStatusTag.ELEVATED -> listOf(
                        "Strain exceeded today's recovery target; prioritize extra carbs, electrolytes, and sleep tonight.",
                        "Plan a lighter Zone 1 recovery day tomorrow if morning HRV dips."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Cardiovascular Strain",
                    plainEnglishExplanation = "Measures total daily physical workload on a 0 to 21 scale using heart rate zones and active energy. Higher heart rate zones count exponentially more because they stress your cardiovascular system faster.",
                    currentValueFormatted = String.format(Locale.US, "%.1f", summary.strainScore),
                    sevenDayAvgFormatted = String.format(Locale.US, "%.1f", avg),
                    personalHealthyRangeFormatted = "${summary.targetStrainMin}–${summary.targetStrainMax}",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.CARDIO_LOAD -> {
                val avg = recent7.map { it.cardioLoad }.average()
                val status = when {
                    summary.cardioLoad < summary.targetCardioLoadMin -> MetricStatusTag.BELOW_RANGE
                    summary.cardioLoad > summary.targetCardioLoadMax -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "Today's training impulse (${String.format(Locale.US, "%.1f", summary.cardioLoad)}) is lighter than your chronic baseline—ideal if recovering.",
                        "To build fitness, gradually add 15–20 minutes of Zone 2 cardio."
                    )
                    MetricStatusTag.OPTIMAL -> listOf(
                        "Your Acute:Chronic balance (${String.format(Locale.US, "%.2fx", analytics.cardioAcwr.acwr)}) is in the productive adaptation zone.",
                        "Keep weekly load increases under 15% to protect tendons and joints."
                    )
                    MetricStatusTag.ELEVATED -> listOf(
                        "Acute load is running ahead of your 28-day chronic fitness; watch for lingering fatigue.",
                        "Schedule a low-strain restorative day within the next 48 hours."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Cardio Load (TRIMP)",
                    plainEnglishExplanation = "Tracks the cumulative cardiovascular stress of your heartbeats above resting rate. Comparing your 7-day Acute Load to your 28-day Chronic Load reveals whether you are building fitness safely or overreaching.",
                    currentValueFormatted = String.format(Locale.US, "%.1f", summary.cardioLoad),
                    sevenDayAvgFormatted = String.format(Locale.US, "%.1f", avg),
                    personalHealthyRangeFormatted = "${summary.targetCardioLoadMin.toInt()}–${summary.targetCardioLoadMax.toInt()}",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.ENERGY_BANK -> {
                val cur = analytics.currentEnergyPercent
                val avg = analytics.energyTrajectory.map { it.energyPercent.toDouble() }.ifEmpty { listOf(cur.toDouble()) }.average()
                val status = when {
                    cur < 30 -> MetricStatusTag.BELOW_RANGE
                    cur >= 55 -> MetricStatusTag.OPTIMAL
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "Your energy reserve has drained below 30%—avoid late high-intensity work and schedule 10 minutes of quiet rest.",
                        "Eat a balanced recovery meal and protect your bedtime window tonight."
                    )
                    else -> listOf(
                        "You still have ${cur}% energy reserves remaining from your morning recovery starting point.",
                        "Keep brief walking breaks between desk blocks to keep stress drain low."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Real-Time Energy Bank",
                    plainEnglishExplanation = "Starts each morning at your Recovery % and drains dynamically throughout the day based on heart rate elevation, workouts, and active calories—giving you a live fuel gauge for your body.",
                    currentValueFormatted = "$cur%",
                    sevenDayAvgFormatted = "${avg.roundToInt()}% today avg",
                    personalHealthyRangeFormatted = "35%–100%",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.STRESS_MOVEMENT -> {
                val stressMins = analytics.stressBreakdown.stressMinutes
                val moveMins = analytics.stressBreakdown.movementMinutes
                val status = when {
                    stressMins > 150 -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = if (status == MetricStatusTag.ELEVATED) {
                    listOf(
                        "You logged ${stressMins}m of elevated heart rate without steps—try 3 minutes of slow 4-second exhales to downshift sympathetic tone.",
                        "Break up prolonged desk focus with a 5-minute outdoor walk."
                    )
                } else {
                    listOf(
                        "Healthy balance today: ${moveMins}m of active movement vs ${stressMins}m of non-exercise physiological stress.",
                        "Sustaining calm rest blocks helps preserve HRV for overnight recovery."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Daytime Stress & Movement",
                    plainEnglishExplanation = "Separates healthy physical movement from hidden daytime stress by checking whether your heart rate is elevated while your steps are near zero. This helps spot mental or autonomic strain.",
                    currentValueFormatted = "${stressMins}m stress • ${moveMins}m move",
                    sevenDayAvgFormatted = "${analytics.stressBreakdown.restMinutes}m calm today",
                    personalHealthyRangeFormatted = "< 120m stress / day",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.STEPS -> {
                val avg = recent7.map { it.steps.toDouble() }.average()
                val targetMin = 7000
                val status = when {
                    summary.steps < targetMin -> MetricStatusTag.BELOW_RANGE
                    summary.steps > 14000 -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "A 15-minute brisk walk (~1,600 steps) after meals improves glucose clearance and adds low-strain movement.",
                        "Aim for at least 7,000–10,000 steps to support daily cardiovascular circulation."
                    )
                    else -> listOf(
                        "Strong daily locomotion! Steady walking supports lymphatic recovery without spiking cortisol.",
                        "Balance high step days with light calf and hip mobility."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Daily Steps",
                    plainEnglishExplanation = "Counts your total steps across daily movement and workouts synced from Health Connect. Regular daily walking builds baseline metabolic health with minimal recovery cost.",
                    currentValueFormatted = "%,d".format(summary.steps),
                    sevenDayAvgFormatted = "%,d".format(avg.roundToInt()),
                    personalHealthyRangeFormatted = "7,000–12,000",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.ACTIVE_CALORIES -> {
                val avg = recent7.map { it.activeCalories.toDouble() }.average()
                val target = profile.dailyActiveCalorieTarget
                val lowBound = (target * 0.75).roundToInt()
                val highBound = (target * 1.35).roundToInt()
                val status = when {
                    summary.activeCalories < lowBound -> MetricStatusTag.BELOW_RANGE
                    summary.activeCalories > highBound -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "Your personal target is ~$target kcal based on your Mifflin-St Jeor BMR (${profile.bmrKcal} kcal) and \"$goalLabel\" goal.",
                        "Add a 20-minute brisk walk or Zone 2 spin to close the gap."
                    )
                    MetricStatusTag.OPTIMAL -> listOf(
                        "Right on pace with your personalized $target kcal active energy target.",
                        "Maintain balanced protein (~1.6 g/kg) to preserve lean muscle."
                    )
                    MetricStatusTag.ELEVATED -> listOf(
                        "High active energy expenditure today—ensure you fuel back extra carbohydrates and electrolytes.",
                        "Monitor morning Resting HR and HRV tomorrow to verify full recovery."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Active Calories Burned",
                    plainEnglishExplanation = "Energy burned above your resting metabolism through walking, workouts, and daily movement. Your target is personalized using your age, sex, height, weight, and goal.",
                    currentValueFormatted = "%,d kcal".format(summary.activeCalories),
                    sevenDayAvgFormatted = "%,d kcal".format(avg.roundToInt()),
                    personalHealthyRangeFormatted = "$lowBound–$highBound kcal",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.DISTANCE -> {
                val avg = recent7.map { it.distanceKm }.average()
                val status = when {
                    summary.distanceKm < 4.0 -> MetricStatusTag.BELOW_RANGE
                    summary.distanceKm > 15.0 -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "Adding a short outdoor loop can bring daily distance above 5 km with minimal joint fatigue.",
                        "Pair outdoor distance with sunlight exposure to anchor your circadian rhythm."
                    )
                    else -> listOf(
                        "Great distance covered today (${String.format(Locale.US, "%.2f", summary.distanceKm)} km)!",
                        "Prioritize hydration and comfortable footwear recovery after longer mileage."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Daily Distance",
                    plainEnglishExplanation = "Total kilometers traveled across runs, walks, and incidental movement tracked in Health Connect.",
                    currentValueFormatted = "${String.format(Locale.US, "%.2f", summary.distanceKm)} km",
                    sevenDayAvgFormatted = "${String.format(Locale.US, "%.2f", avg)} km",
                    personalHealthyRangeFormatted = "5.0–12.0 km",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.ZONE_MINUTES -> {
                val modMins = summary.zone2Minutes + summary.zone3Minutes
                val vigMins = summary.zone4Minutes + summary.zone5Minutes
                val todayZoneMins = if (summary.activeMinutes > 0) summary.activeMinutes else (modMins + vigMins)
                val avg = recent7.map { it.activeMinutes.toDouble() }.average()
                val status = when {
                    todayZoneMins < 22 -> MetricStatusTag.BELOW_RANGE
                    todayZoneMins > 90 -> MetricStatusTag.ELEVATED
                    else -> MetricStatusTag.OPTIMAL
                }
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "Aim for 22–45 active Zone 2–5 minutes daily (${profile.hrZoneBounds[1].minBpm}–${profile.hrZoneBounds[4].maxBpm} bpm for age ${profile.safeAge}) to meet the 150 min/week cardio benchmark.",
                        "A brisk 25-minute walk or steady Zone 2 spin adds meaningful aerobic time with low recovery fatigue."
                    )
                    MetricStatusTag.OPTIMAL -> listOf(
                        "Strong aerobic work today: ${modMins}m moderate (Zones 2–3) and ${vigMins}m vigorous (Zones 4–5).",
                        "Consistent Zone 2 volume expands mitochondrial density and helps lower Resting Heart Rate."
                    )
                    MetricStatusTag.ELEVATED -> listOf(
                        "High cardiovascular zone volume (${todayZoneMins}m today) — prioritize hydration, carbs, and earlier wind-down tonight.",
                        "Check tomorrow's overnight HRV before scheduling another threshold session."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Active Zone Minutes",
                    plainEnglishExplanation = "Counts minutes spent in Heart Rate Zones 2 through 5 (above 60% of your personalized ${profile.estimatedMaxHeartRate} bpm Max HR). Tracks meaningful cardiovascular conditioning across workouts and brisk movement.",
                    currentValueFormatted = "$todayZoneMins min",
                    sevenDayAvgFormatted = "${avg.roundToInt()} min",
                    personalHealthyRangeFormatted = "22–60 min/day",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.SLEEP_PERFORMANCE -> {
                val avg = recent7.map { it.sleepScore.toDouble() }.average()
                val status = when {
                    summary.sleepScore < 70 -> MetricStatusTag.BELOW_RANGE
                    else -> MetricStatusTag.OPTIMAL
                }
                val needHrs = String.format(Locale.US, "%.1fh", norms.sleepNeedMinutes / 60.0)
                val advice = when (status) {
                    MetricStatusTag.BELOW_RANGE -> listOf(
                        "Sleep debt (${summary.sleepDebtMinutes}m) or mid-night interruptions lowered restoration—aim for a cool, dark room and zero screens 45m before bed.",
                        "If drowsy early afternoon, a 20-minute power nap before 3 PM credits toward reducing sleep debt."
                    )
                    else -> listOf(
                        "Strong sleep architecture! Getting close to your $needHrs need maximizes Deep HGH repair and REM memory consolidation.",
                        "Keep your wake-up time steady even on weekends to protect your score."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "Sleep Performance",
                    plainEnglishExplanation = "Scores your night from 0–100% by weighting total time asleep (50%), Deep + REM restorative stages (25%), efficiency in bed (15%), and uninterrupted continuity (10%).",
                    currentValueFormatted = "${summary.sleepScore}% (${summary.totalSleepMinutes / 60}h ${summary.totalSleepMinutes % 60}m)",
                    sevenDayAvgFormatted = "${avg.roundToInt()}%",
                    personalHealthyRangeFormatted = "80%–100% ($needHrs need)",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }

            MetricType.SLEEP_CONSISTENCY -> {
                val aligned = analytics.sleepConsistency.circadianAlignmentPercent
                val status = if (aligned < 75) MetricStatusTag.BELOW_RANGE else MetricStatusTag.OPTIMAL
                val advice = if (status == MetricStatusTag.BELOW_RANGE) {
                    listOf(
                        "Your sleep midpoint shifted by ±${analytics.sleepConsistency.socialJetlagMinutes}m over the past 7 days—anchor a single wake-up time within 30 minutes daily.",
                        "Morning outdoor light within 20 minutes of waking resets your circadian clock quickly."
                    )
                } else {
                    listOf(
                        "High circadian alignment ($aligned%) keeps melatonin release predictable and deepens slow-wave sleep.",
                        "Continue keeping bedtime and wake-time drift under 30 minutes."
                    )
                }
                MetricInfoContent(
                    type = type,
                    title = "7-Day Sleep Consistency",
                    plainEnglishExplanation = "Measures how steady your bedtime and wake time stay across the week. Consistent sleep timing sharpens hormone cycles and improves recovery even when total sleep hours stay the same.",
                    currentValueFormatted = "$aligned% Aligned",
                    sevenDayAvgFormatted = "±${analytics.sleepConsistency.socialJetlagMinutes}m Social Jetlag",
                    personalHealthyRangeFormatted = "85%–100% (±≤30m)",
                    statusTag = status,
                    actionableAdvice = advice
                )
            }
        }
    }

    fun buildTimeSeries(
        type: MetricType,
        timeframe: MetricTimeframe,
        todaySummary: DailySummary,
        analytics: VerveAnalyticsSnapshot,
        history: List<DailySummary>,
        profile: UserProfile
    ): MetricTimeSeriesData {
        val norms = profile.referenceNorms
        val dateFmt = DateTimeFormatter.ofPattern("MMM d")
        val shortDayFmt = DateTimeFormatter.ofPattern("MM/dd")
        val hourFmt = DateTimeFormatter.ofPattern("h a").withZone(ZoneId.systemDefault())
        val sortedHistory = history.sortedBy { it.date }.ifEmpty { listOf(todaySummary) }

        val (bMin, bMax, bLabel, unit) = when (type) {
            MetricType.HRV -> Quad(norms.hrvMinMs, norms.hrvMaxMs, "Healthy ${norms.hrvMinMs.toInt()}–${norms.hrvMaxMs.toInt()} ms", "ms")
            MetricType.RESTING_HR -> Quad(norms.rhrMinBpm.toDouble(), norms.rhrMaxBpm.toDouble(), "Healthy ${norms.rhrMinBpm}–${norms.rhrMaxBpm} bpm", "bpm")
            MetricType.RESP_RATE -> Quad(norms.respiratoryMinBrpm, norms.respiratoryMaxBrpm, "Healthy ${norms.respiratoryMinBrpm.toInt()}–${norms.respiratoryMaxBrpm.toInt()} brpm", "brpm")
            MetricType.SPO2 -> Quad(norms.spo2MinPercent, norms.spo2MaxPercent, "Healthy 95–100%", "%")
            MetricType.RECOVERY -> Quad(67.0, 99.0, "Green Zone 67–99%", "%")
            MetricType.STRAIN -> Quad(todaySummary.targetStrainMin, todaySummary.targetStrainMax, "Target ${todaySummary.targetStrainMin}–${todaySummary.targetStrainMax}", "")
            MetricType.CARDIO_LOAD -> Quad(todaySummary.targetCardioLoadMin, todaySummary.targetCardioLoadMax, "Target ${todaySummary.targetCardioLoadMin.toInt()}–${todaySummary.targetCardioLoadMax.toInt()}", "")
            MetricType.ENERGY_BANK -> Quad(35.0, 100.0, "Reserve 35–100%", "%")
            MetricType.STRESS_MOVEMENT -> Quad(0.0, 120.0, "Target ≤ 120m stress", "min")
            MetricType.STEPS -> Quad(7000.0, 12000.0, "Target 7k–12k", "steps")
            MetricType.ACTIVE_CALORIES -> Quad(profile.dailyActiveCalorieTarget * 0.75, profile.dailyActiveCalorieTarget * 1.25, "Target ~${profile.dailyActiveCalorieTarget} kcal", "kcal")
            MetricType.DISTANCE -> Quad(5.0, 12.0, "Target 5–12 km", "km")
            MetricType.ZONE_MINUTES -> Quad(22.0, 60.0, "Target 22–60 min", "min")
            MetricType.SLEEP_PERFORMANCE -> Quad(80.0, 100.0, "Optimal 80–100%", "%")
            MetricType.SLEEP_CONSISTENCY -> Quad(85.0, 100.0, "Aligned 85–100%", "%")
        }

        val midBaseline = (bMin + bMax) * 0.5

        fun formatVal(v: Double): String = when (type) {
            MetricType.HRV, MetricType.RESP_RATE, MetricType.SPO2, MetricType.STRAIN, MetricType.CARDIO_LOAD -> String.format(Locale.US, "%.1f", v)
            MetricType.DISTANCE -> String.format(Locale.US, "%.2f", v)
            MetricType.STEPS, MetricType.ACTIVE_CALORIES, MetricType.ZONE_MINUTES -> "%,d".format(v.roundToInt())
            else -> "${v.roundToInt()}"
        }

        fun formatDelta(v: Double): String {
            val diff = v - midBaseline
            val sign = if (diff >= 0) "+" else ""
            return "$sign${formatVal(diff)} $unit vs norm".trim()
        }

        val points: List<MetricChartPoint> = if (timeframe == MetricTimeframe.ONE_DAY) {
            when (type) {
                MetricType.ENERGY_BANK -> {
                    analytics.energyTrajectory.map { pt ->
                        val tStr = hourFmt.format(Instant.ofEpochMilli(pt.timestampMillis))
                        MetricChartPoint(
                            shortLabel = "${pt.hourOfDay}h",
                            timestampLabel = "$tStr (${pt.avgBpm} bpm)",
                            value = pt.energyPercent.toDouble(),
                            formattedValue = "${pt.energyPercent}%",
                            deltaVsBaseline = formatDelta(pt.energyPercent.toDouble())
                        )
                    }
                }
                MetricType.STRESS_MOVEMENT -> {
                    // Group 96 blocks into 12 x 2-hour buckets of stress minutes
                    analytics.stressBreakdown.blocks.chunked(8).mapIndexed { idx, chunk ->
                        val hr = idx * 2
                        val stressMins = chunk.count { it.type == com.example.data.engine.DaytimeBlockType.STRESS } * 15
                        val moveMins = chunk.count { it.type == com.example.data.engine.DaytimeBlockType.MOVEMENT } * 15
                        MetricChartPoint(
                            shortLabel = "${hr}h",
                            timestampLabel = String.format(Locale.US, "%02d:00–%02d:00 (%dm move)", hr, hr + 2, moveMins),
                            value = stressMins.toDouble(),
                            formattedValue = "${stressMins}m",
                            deltaVsBaseline = if (stressMins <= 30) "Low stress window" else "Elevated autonomic load"
                        )
                    }
                }
                MetricType.RESTING_HR, MetricType.STRAIN, MetricType.CARDIO_LOAD -> {
                    // Use today's hourly HR curve if available, else summary progression
                    val hrSamples = analytics.todayHrSamples
                    if (hrSamples.size >= 4) {
                        val zone = ZoneId.systemDefault()
                        hrSamples.groupBy { Instant.ofEpochMilli(it.first.toEpochMilli()).atZone(zone).hour }
                            .entries.sortedBy { it.key }
                            .map { (hour, pts) ->
                                val avgHr = pts.map { it.second }.average()
                                MetricChartPoint(
                                    shortLabel = "${hour}h",
                                    timestampLabel = String.format(Locale.US, "%02d:00 Avg HR", hour),
                                    value = if (type == MetricType.RESTING_HR) avgHr else ((avgHr - todaySummary.restingHeartRate).coerceAtLeast(0.0) / 10.0),
                                    formattedValue = if (type == MetricType.RESTING_HR) "${avgHr.roundToInt()} bpm" else "${avgHr.roundToInt()} bpm",
                                    deltaVsBaseline = "${avgHr.roundToInt()} bpm hourly avg"
                                )
                            }
                    } else {
                        buildDailySeriesPoints(sortedHistory.takeLast(3), type, shortDayFmt, dateFmt, ::formatVal, ::formatDelta)
                    }
                }
                else -> {
                    // Show today's breakdown vs personal baseline across Sleep / Morning / Today
                    val recent3 = sortedHistory.takeLast(3)
                    buildDailySeriesPoints(recent3, type, shortDayFmt, dateFmt, ::formatVal, ::formatDelta)
                }
            }
        } else {
            val window = sortedHistory.takeLast(timeframe.days)
            buildDailySeriesPoints(window, type, shortDayFmt, dateFmt, ::formatVal, ::formatDelta)
        }

        val values = points.map { it.value }.ifEmpty { listOf(extractMetricValue(todaySummary, analytics, type)) }
        val avg = values.average()
        val minVal = values.minOrNull() ?: 0.0
        val maxVal = values.maxOrNull() ?: 0.0

        val prevWindow = sortedHistory.dropLast(timeframe.days).takeLast(timeframe.days)
        val trendPct = if (prevWindow.isNotEmpty() && timeframe != MetricTimeframe.ONE_DAY) {
            val prevAvg = prevWindow.map { extractMetricValue(it, analytics, type) }.average()
            if (abs(prevAvg) > 0.01) ((avg - prevAvg) / abs(prevAvg)) * 100.0 else 0.0
        } else if (values.size >= 2) {
            val firstHalf = values.take(values.size / 2).average()
            val secondHalf = values.drop(values.size / 2).average()
            if (abs(firstHalf) > 0.01) ((secondHalf - firstHalf) / abs(firstHalf)) * 100.0 else 0.0
        } else {
            0.0
        }
        val roundedTrend = (trendPct * 10.0).roundToInt() / 10.0
        val trendSign = if (roundedTrend >= 0) "+" else ""

        return MetricTimeSeriesData(
            type = type,
            timeframe = timeframe,
            points = points,
            baselineMin = bMin,
            baselineMax = bMax,
            baselineLabel = bLabel,
            unit = unit,
            periodAvgFormatted = "${formatVal(avg)}${if (unit.isNotEmpty()) " $unit" else ""}",
            minFormatted = "${formatVal(minVal)}${if (unit.isNotEmpty()) " $unit" else ""}",
            maxFormatted = "${formatVal(maxVal)}${if (unit.isNotEmpty()) " $unit" else ""}",
            trendPercent = roundedTrend,
            trendLabel = "$trendSign${String.format(Locale.US, "%.1f", roundedTrend)}%"
        )
    }

    private fun buildDailySeriesPoints(
        days: List<DailySummary>,
        type: MetricType,
        shortFmt: DateTimeFormatter,
        fullFmt: DateTimeFormatter,
        formatVal: (Double) -> String,
        formatDelta: (Double) -> String
    ): List<MetricChartPoint> {
        return days.map { s ->
            val v = when (type) {
                MetricType.HRV -> s.hrvRmssd
                MetricType.RESTING_HR -> s.restingHeartRate.toDouble()
                MetricType.RESP_RATE -> if (s.respiratoryRate > 0.0) s.respiratoryRate else 14.5
                MetricType.SPO2 -> if (s.spo2 > 0.0) s.spo2 else 98.0
                MetricType.RECOVERY -> s.recoveryScore.toDouble()
                MetricType.STRAIN -> s.strainScore
                MetricType.CARDIO_LOAD -> s.cardioLoad
                MetricType.ENERGY_BANK -> s.recoveryScore.toDouble()
                MetricType.STRESS_MOVEMENT -> (s.zone1Minutes + s.zone2Minutes).toDouble()
                MetricType.STEPS -> s.steps.toDouble()
                MetricType.ACTIVE_CALORIES -> s.activeCalories.toDouble()
                MetricType.DISTANCE -> s.distanceKm
                MetricType.ZONE_MINUTES -> s.activeMinutes.toDouble()
                MetricType.SLEEP_PERFORMANCE -> s.sleepScore.toDouble()
                MetricType.SLEEP_CONSISTENCY -> (100 - min(45, abs(s.sleepNeedMinutes - s.totalSleepMinutes) / 4)).toDouble()
            }
            MetricChartPoint(
                shortLabel = s.date.format(shortFmt),
                timestampLabel = s.date.format(fullFmt),
                value = v,
                formattedValue = formatVal(v),
                deltaVsBaseline = formatDelta(v)
            )
        }
    }

    private fun extractMetricValue(
        s: DailySummary,
        analytics: VerveAnalyticsSnapshot,
        type: MetricType
    ): Double = when (type) {
        MetricType.HRV -> s.hrvRmssd
        MetricType.RESTING_HR -> s.restingHeartRate.toDouble()
        MetricType.RESP_RATE -> if (s.respiratoryRate > 0.0) s.respiratoryRate else 14.5
        MetricType.SPO2 -> if (s.spo2 > 0.0) s.spo2 else 98.0
        MetricType.RECOVERY -> s.recoveryScore.toDouble()
        MetricType.STRAIN -> s.strainScore
        MetricType.CARDIO_LOAD -> s.cardioLoad
        MetricType.ENERGY_BANK -> analytics.currentEnergyPercent.toDouble()
        MetricType.STRESS_MOVEMENT -> analytics.stressBreakdown.stressMinutes.toDouble()
        MetricType.STEPS -> s.steps.toDouble()
        MetricType.ACTIVE_CALORIES -> s.activeCalories.toDouble()
        MetricType.DISTANCE -> s.distanceKm
        MetricType.ZONE_MINUTES -> s.activeMinutes.toDouble()
        MetricType.SLEEP_PERFORMANCE -> s.sleepScore.toDouble()
        MetricType.SLEEP_CONSISTENCY -> analytics.sleepConsistency.circadianAlignmentPercent.toDouble()
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
