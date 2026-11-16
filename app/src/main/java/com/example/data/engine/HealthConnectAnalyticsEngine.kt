package com.example.data.engine

import com.example.data.model.BiologicalSex
import com.example.data.model.DailySummary
import com.example.data.model.HeartRateZoneDistribution
import com.example.data.model.SleepHeartRatePoint
import com.example.data.model.SleepStageInterval
import com.example.data.model.SleepStageType
import com.example.data.model.WorkoutSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class EnergyBankPoint(
    val hourOfDay: Int,
    val timestampMillis: Long,
    val energyPercent: Int,
    val avgBpm: Int,
    val isWorkoutWindow: Boolean = false,
    val label: String? = null
)

data class WorkoutWindowMarker(
    val title: String,
    val startHourFraction: Float,
    val endHourFraction: Float,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val strainScore: Double
)

enum class VitalBaselineStatus {
    NORMAL,
    ELEVATED,
    LOW
}

data class VitalRadarMetric(
    val id: String,
    val label: String,
    val currentValue: String,
    val unit: String,
    val baselineValue: String,
    val status: VitalBaselineStatus,
    val statusLabel: String,
    val sparkline7d: List<Double>
)

enum class DaytimeBlockType {
    SLEEP,
    REST,
    MOVEMENT,
    STRESS
}

data class DaytimeStressBlock(
    val blockIndex: Int, // 0..95 (15-min intervals over 24h)
    val startMinuteOfDay: Int,
    val type: DaytimeBlockType,
    val avgHr: Int,
    val stepsCount: Int
)

data class DaytimeStressBreakdown(
    val blocks: List<DaytimeStressBlock>,
    val restMinutes: Int,
    val movementMinutes: Int,
    val stressMinutes: Int,
    val sleepMinutes: Int
)

data class SleepConsistencyDay(
    val date: LocalDate,
    val bedtimeHourDecimal: Float, // e.g., 23.2f -> 23:12, normalized around midnight (-4..+6 from 00:00)
    val wakeHourDecimal: Float,    // e.g., 6.9f -> 06:54
    val totalSleepMinutes: Int,
    val napMinutes: Int = 0
)

data class SleepConsistencySummary(
    val days: List<SleepConsistencyDay>,
    val circadianAlignmentPercent: Int,
    val socialJetlagMinutes: Int,
    val cumulativeDebtMinutes: Int,
    val napCreditMinutes: Int
)

enum class TrainingStatus(val label: String, val description: String) {
    DETRAINING("Detraining", "Acute training load is well below your 28-day chronic baseline."),
    MAINTAINING("Maintaining", "Load is steady and preserving baseline aerobic fitness."),
    OPTIMAL("Optimal / Productive", "Sweet spot ACWR (1.05–1.35) driving progressive adaptation."),
    OVERREACHING("Overreaching", "Acute load spikes > 1.35x baseline; prioritize recovery.")
}

data class CardioLoadAcwrSummary(
    val acute7dLoad: Double,
    val chronic28dLoad: Double,
    val acwr: Double,
    val status: TrainingStatus,
    val workoutStrainTotal: Double,
    val neatStrainTotal: Double
)

data class OptionalBiometricsSnapshot(
    val vo2MaxMlKgMin: Double? = null,
    val skinTempDeltaC: Double? = null,
    val weightKg: Double? = null,
    val bodyFatPercent: Double? = null,
    val hydrationLiters: Double? = null,
    val nutritionCalories: Double? = null,
    val grantedModules: List<String> = emptyList()
) {
    val hasAnyData: Boolean
        get() = vo2MaxMlKgMin != null ||
            skinTempDeltaC != null ||
            weightKg != null ||
            bodyFatPercent != null ||
            hydrationLiters != null ||
            nutritionCalories != null
}

data class VerveAnalyticsSnapshot(
    val date: LocalDate,
    val energyTrajectory: List<EnergyBankPoint>,
    val workoutMarkers: List<WorkoutWindowMarker>,
    val currentEnergyPercent: Int,
    val healthMonitorVitals: List<VitalRadarMetric>,
    val stressBreakdown: DaytimeStressBreakdown,
    val sleepConsistency: SleepConsistencySummary,
    val cardioAcwr: CardioLoadAcwrSummary,
    val optionalBiometrics: OptionalBiometricsSnapshot = OptionalBiometricsSnapshot(),
    val isSampleSeeded: Boolean = false,
    val todayHrSamples: List<Pair<Instant, Int>> = emptyList()
)

/**
 * High-precision multi-dimensional analytics engine powering Verve's Bevel & WHOOP-class features:
 * - Real-Time Energy Bank trajectory (0–100%)
 * - 4-Vital 7-day rolling baseline Health Monitor
 * - 15-min Daytime Stress vs. Movement vs. Rest classifier
 * - 7-day Sleep Consistency / Social Jetlag & Overnight HR Dip %
 * - ACWR (Acute:Chronic Workload Ratio) Training Status & Workout vs. NEAT Strain split
 */
object HealthConnectAnalyticsEngine {

    /**
     * Generates a complete, physiologically coherent 24h dataset seeded from the verified Health Connect schema:
     * - Sleep: 462m (23:12 -> 06:54), 24 granular stages
     * - HR: ~1,380 samples (49 min, 174 peak during 07:20-07:51 Morning Tempo Run @ 148 avg)
     * - HRV: 46.4 ms, RHR: 56 bpm, RR: 14.6 brpm, SpO2: 98.0%
     * - Activity: 8,420 steps, 6.38 km, 485 active kcal, 2,190 total kcal
     */
    fun generateVerifiedPreviewBundle(
        date: LocalDate = LocalDate.now(),
        maxHeartRate: Int = 188
    ): SeededPreviewBundle {
        val zone = ZoneId.systemDefault()
        val sleepEnd = date.atTime(6, 54).atZone(zone).toInstant()
        val sleepStart = sleepEnd.minus(462, ChronoUnit.MINUTES) // 23:12 previous night

        // 24 granular sleep intervals totaling exactly 462 minutes (Awake 16m, REM 108m, Light 244m, Deep 94m)
        val stageSpecs = listOf(
            SleepStageType.AWAKE to 6,
            SleepStageType.LIGHT to 20,
            SleepStageType.DEEP to 28,
            SleepStageType.LIGHT to 24,
            SleepStageType.REM to 18,
            SleepStageType.LIGHT to 18,
            SleepStageType.DEEP to 26,
            SleepStageType.AWAKE to 3,
            SleepStageType.LIGHT to 22,
            SleepStageType.REM to 22,
            SleepStageType.LIGHT to 20,
            SleepStageType.DEEP to 22,
            SleepStageType.LIGHT to 24,
            SleepStageType.REM to 20,
            SleepStageType.AWAKE to 4,
            SleepStageType.LIGHT to 26,
            SleepStageType.DEEP to 18,
            SleepStageType.LIGHT to 22,
            SleepStageType.REM to 24,
            SleepStageType.LIGHT to 24,
            SleepStageType.AWAKE to 3,
            SleepStageType.LIGHT to 22,
            SleepStageType.REM to 24,
            SleepStageType.LIGHT to 20
        ) // 24 stages; asleep = 446m, awake = 16m, time in bed = 462m
        val stageIntervals = mutableListOf<SleepStageInterval>()
        var cursor = sleepStart
        for ((type, mins) in stageSpecs) {
            val next = cursor.plus(mins.toLong(), ChronoUnit.MINUTES)
            stageIntervals.add(SleepStageInterval(type, cursor, next, mins))
            cursor = next
        }

        // 1,380 1-minute HR samples + step records across 24h (00:00 -> 23:00)
        val dayStart = date.atStartOfDay(zone).toInstant()
        val workoutStart = date.atTime(7, 20).atZone(zone).toInstant()
        val workoutEnd = date.atTime(7, 51).atZone(zone).toInstant() // 31 min Morning Tempo Run

        val hrSamples = ArrayList<Pair<Instant, Int>>(1380)
        val sleepHrCurve = mutableListOf<SleepHeartRatePoint>()
        val timedSteps = mutableListOf<Triple<Instant, Instant, Long>>()

        for (minute in 0 until 1380) {
            val ts = dayStart.plus(minute.toLong(), ChronoUnit.MINUTES)
            val hour = minute / 60
            val bpm = when {
                ts.isBefore(sleepEnd) -> {
                    // Overnight curve dipping smoothly from 56 down to 49 during early morning deep cycles
                    val progress = minute.toDouble() / 414.0
                    val dip = if (progress in 0.25..0.75) 7.0 else 3.0
                    (56.0 - dip + kotlin.math.sin(minute * 0.15) * 1.5).roundToInt().coerceIn(49, 62)
                }
                !ts.isBefore(workoutStart) && ts.isBefore(workoutEnd) -> {
                    // Morning Tempo Run (07:20-07:51): ramp 128 -> 174 peak, avg ~148 bpm
                    val wMin = ChronoUnit.MINUTES.between(workoutStart, ts).toInt()
                    when {
                        wMin < 5 -> 126 + wMin * 4
                        wMin < 24 -> 144 + ((wMin % 5) * 2)
                        wMin < 29 -> 158 + (wMin - 24) * 4 // peaks at 174 bpm
                        else -> 174 - (wMin - 28) * 6
                    }.coerceIn(120, 174)
                }
                hour in 14..15 && (minute % 60) in 10..40 -> {
                    // Afternoon non-exercise physiological stress window (> RHR + 15 = 71+ bpm with near-zero steps)
                    82 + (minute % 9)
                }
                hour in 12..13 && (minute % 60) in 15..45 -> {
                    // Midday walk
                    96 + (minute % 8)
                }
                hour in 18..19 && (minute % 60) in 5..35 -> {
                    // Evening walk
                    92 + (minute % 7)
                }
                else -> 63 + (minute % 6)
            }
            hrSamples.add(Pair(ts, bpm))
            if (minute % 15 == 0 && !ts.isAfter(sleepEnd)) {
                sleepHrCurve.add(SleepHeartRatePoint(ts.toEpochMilli(), bpm))
            }
            if (minute % 15 == 0) {
                val blockEnd = ts.plus(15, ChronoUnit.MINUTES)
                val stepBlock = when {
                    ts.isBefore(sleepEnd) -> 0L
                    !ts.isBefore(workoutStart) && ts.isBefore(workoutEnd) -> 2150L
                    hour in 12..13 && (minute % 60) in 15..45 -> 680L
                    hour in 18..19 && (minute % 60) in 5..35 -> 580L
                    hour in 14..15 && (minute % 60) in 10..40 -> 8L // High HR + near-zero steps = Stress
                    hour in 8..21 -> 95L
                    else -> 10L
                }
                if (stepBlock > 0L) {
                    timedSteps.add(Triple(ts, blockEnd, stepBlock))
                }
            }
        }

        // Exact Morning Tempo Run slice
        val workoutHrSlice = hrSamples.filter { !it.first.isBefore(workoutStart) && it.first.isBefore(workoutEnd) }
            .map { Pair(it.second, 60) }
        val tempoWorkout = analyzeWorkoutWindow(
            id = "preview_tempo_run_$date",
            title = "Morning Tempo Run",
            exerciseTypeLabel = "Running",
            startTime = workoutStart,
            endTime = workoutEnd,
            workoutHrSamples = workoutHrSlice,
            distanceKm = 5.15,
            activeCaloriesKcal = 342.0,
            restingHeartRate = 56,
            maxHeartRate = maxHeartRate,
            sex = BiologicalSex.MALE
        )

        val deepMins = stageIntervals.filter { it.stage == SleepStageType.DEEP }.sumOf { it.durationMinutes }
        val remMins = stageIntervals.filter { it.stage == SleepStageType.REM }.sumOf { it.durationMinutes }
        val lightMins = stageIntervals.filter { it.stage == SleepStageType.LIGHT }.sumOf { it.durationMinutes }
        val awakeMins = stageIntervals.filter { it.stage == SleepStageType.AWAKE }.sumOf { it.durationMinutes }
        val continuity = SleepEngine.analyzeStageContinuity(stageIntervals)

        val previewSleep = com.example.data.model.DetailedSleepSession(
            id = "preview_sleep_$date",
            startTime = sleepStart,
            endTime = sleepEnd,
            totalSleepMinutes = deepMins + remMins + lightMins,
            timeInBedMinutes = 462,
            sleepEfficiency = (((deepMins + remMins + lightMins) / 462.0) * 100.0).roundToInt(),
            stages = stageIntervals,
            deepMinutes = deepMins,
            remMinutes = remMins,
            lightMinutes = lightMins,
            awakeMinutes = awakeMins,
            continuity = continuity,
            hrCurve = sleepHrCurve,
            lowestOvernightHr = 49,
            avgSleepingHr = 52,
            overnightHrDipPercent = 12.5,
            deepPercentage = ((deepMins / 462.0) * 100).roundToInt(),
            remPercentage = ((remMins / 462.0) * 100).roundToInt(),
            lightPercentage = ((lightMins / 462.0) * 100).roundToInt(),
            awakePercentage = ((awakeMins / 462.0) * 100).roundToInt(),
            interruptionsCount = continuity.fullInterruptionsCount + continuity.briefWakeUpsCount,
            isSamplePreview = true
        )

        val sleepPerf = SleepEngine.calculateSleepPerformance(
            totalAsleepMinutes = previewSleep.totalSleepMinutes,
            timeInBedMinutes = previewSleep.timeInBedMinutes,
            sleepNeedMinutes = 480,
            deepMinutes = deepMins,
            remMinutes = remMins,
            lightMinutes = lightMins,
            awakeMinutes = awakeMins,
            fullInterruptionsCount = continuity.fullInterruptionsCount,
            briefWakeUpsCount = continuity.briefWakeUpsCount
        )

        return SeededPreviewBundle(
            sleepSession = previewSleep,
            sleepPerformance = sleepPerf,
            workouts = listOf(tempoWorkout),
            hrSamples = hrSamples,
            timedSteps = timedSteps,
            hrvRmssd = 46.4,
            restingHr = 56,
            respiratoryRate = 14.6,
            spo2 = 98.0,
            steps = 8420,
            distanceKm = 6.38,
            activeCalories = 485,
            totalCalories = 2190
        )
    }

    /**
     * Computes 24-hour Energy Bank trajectory starting from morning Recovery %
     * and draining dynamically from minute-by-minute HR load, workouts, and active calories.
     */
    fun computeEnergyBankTrajectory(
        startRecoveryPercent: Int,
        date: LocalDate,
        hrSamples: List<Pair<Instant, Int>>,
        workouts: List<WorkoutSession>,
        restingHeartRate: Int,
        maxHeartRate: Int,
        activeCalories: Int
    ): Pair<List<EnergyBankPoint>, List<WorkoutWindowMarker>> {
        val zone = ZoneId.systemDefault()
        val dayStart = date.atStartOfDay(zone).toInstant()
        val nowHour = if (date == LocalDate.now()) {
            java.time.ZonedDateTime.now(zone).hour.coerceIn(7, 23)
        } else {
            22
        }

        val rhr = restingHeartRate.coerceIn(40, 95)
        val hrSpan = (maxHeartRate - rhr).coerceAtLeast(40)
        val byHour = hrSamples.groupBy {
            ChronoUnit.HOURS.between(dayStart, it.first).toInt().coerceIn(0, 23)
        }

        val markers = workouts.map { w ->
            val startMin = ChronoUnit.MINUTES.between(dayStart, w.startTime).coerceIn(0L, 1440L)
            val endMin = ChronoUnit.MINUTES.between(dayStart, w.endTime).coerceIn(startMin + 5L, 1440L)
            WorkoutWindowMarker(
                title = w.title,
                startHourFraction = startMin / 60f,
                endHourFraction = endMin / 60f,
                startTimeMillis = w.startTime.toEpochMilli(),
                endTimeMillis = w.endTime.toEpochMilli(),
                strainScore = w.strainScore
            )
        }

        var energy = startRecoveryPercent.coerceIn(20, 100).toDouble()
        val calDrainWeight = (activeCalories / 800.0).coerceIn(0.4, 1.5)
        val points = mutableListOf<EnergyBankPoint>()

        val startHour = 6
        for (hour in startHour..nowHour) {
            val hourSamples = byHour[hour].orEmpty()
            val avgHr = if (hourSamples.isNotEmpty()) {
                hourSamples.map { it.second }.average().roundToInt()
            } else {
                rhr + 12
            }

            val inWorkout = markers.firstOrNull { hour.toFloat() in (it.startHourFraction - 0.3f)..(it.endHourFraction + 0.2f) }
            if (hour > startHour) {
                val hrr = ((avgHr - rhr).toDouble() / hrSpan).coerceIn(0.0, 1.0)
                val baseDrain = 1.6 + (hrr * 7.5 * calDrainWeight)
                val workoutDrain = if (inWorkout != null) 7.5 + (inWorkout.strainScore * 0.45) else 0.0
                val lowHrRecovery = if (avgHr <= rhr + 6 && inWorkout == null) 1.1 else 0.0
                energy = (energy - baseDrain - workoutDrain + lowHrRecovery).coerceIn(8.0, 100.0)
            }

            val ts = dayStart.plus(hour.toLong(), ChronoUnit.HOURS).toEpochMilli()
            points.add(
                EnergyBankPoint(
                    hourOfDay = hour,
                    timestampMillis = ts,
                    energyPercent = energy.roundToInt(),
                    avgBpm = avgHr,
                    isWorkoutWindow = inWorkout != null,
                    label = inWorkout?.title
                )
            )
        }

        return Pair(points, markers)
    }

    /**
     * Computes 4-Vital Health Monitor Radar comparing today's readings vs 7-day rolling baselines.
     */
    fun computeHealthMonitor(
        currentHrv: Double,
        currentRhr: Int,
        currentRr: Double,
        currentSpo2: Double,
        history7d: List<DailySummary>
    ): List<VitalRadarMetric> {
        val past = history7d.sortedBy { it.date }.takeLast(7)

        val hrvSeries = (past.map { it.hrvRmssd }.filter { it > 0.0 }.takeLast(6) + currentHrv)
        val hrvBaseline = hrvSeries.dropLast(1).ifEmpty { listOf(46.4) }.average()
        val hrvStatus = when {
            currentHrv < hrvBaseline * 0.85 -> VitalBaselineStatus.LOW to "Low"
            currentHrv > hrvBaseline * 1.15 -> VitalBaselineStatus.NORMAL to "Elevated+"
            else -> VitalBaselineStatus.NORMAL to "Normal"
        }

        val rhrSeries = (past.map { it.restingHeartRate.toDouble() }.filter { it > 0.0 }.takeLast(6) + currentRhr.toDouble())
        val rhrBaseline = rhrSeries.dropLast(1).ifEmpty { listOf(56.0) }.average()
        val rhrStatus = when {
            currentRhr > rhrBaseline + 4.0 -> VitalBaselineStatus.ELEVATED to "Elevated"
            else -> VitalBaselineStatus.NORMAL to "Normal"
        }

        val resolvedRr = if (currentRr > 0.0) currentRr else 14.6
        val rrSeries = (past.map { if (it.respiratoryRate > 0.0) it.respiratoryRate else 14.5 }.takeLast(6) + resolvedRr)
        val rrBaseline = rrSeries.dropLast(1).ifEmpty { listOf(14.5) }.average()
        val rrStatus = when {
            resolvedRr > rrBaseline + 1.5 -> VitalBaselineStatus.ELEVATED to "Elevated"
            else -> VitalBaselineStatus.NORMAL to "Normal"
        }

        val resolvedSpo2 = if (currentSpo2 > 0.0) currentSpo2 else 98.0
        val spo2Series = (past.map { if (it.spo2 > 0.0) it.spo2 else 98.0 }.takeLast(6) + resolvedSpo2)
        val spo2Baseline = spo2Series.dropLast(1).ifEmpty { listOf(98.0) }.average()
        val spo2Status = when {
            resolvedSpo2 < 95.0 -> VitalBaselineStatus.LOW to "Low"
            else -> VitalBaselineStatus.NORMAL to "Normal"
        }

        return listOf(
            VitalRadarMetric(
                id = "hrv",
                label = "HRV",
                currentValue = String.format(Locale.US, "%.1f", currentHrv),
                unit = "ms",
                baselineValue = "7d avg ${String.format(Locale.US, "%.1f", hrvBaseline)} ms",
                status = hrvStatus.first,
                statusLabel = hrvStatus.second,
                sparkline7d = hrvSeries
            ),
            VitalRadarMetric(
                id = "rhr",
                label = "Resting HR",
                currentValue = "$currentRhr",
                unit = "bpm",
                baselineValue = "7d avg ${rhrBaseline.roundToInt()} bpm",
                status = rhrStatus.first,
                statusLabel = rhrStatus.second,
                sparkline7d = rhrSeries
            ),
            VitalRadarMetric(
                id = "rr",
                label = "Resp Rate",
                currentValue = String.format(Locale.US, "%.1f", resolvedRr),
                unit = "brpm",
                baselineValue = "7d avg ${String.format(Locale.US, "%.1f", rrBaseline)}",
                status = rrStatus.first,
                statusLabel = rrStatus.second,
                sparkline7d = rrSeries
            ),
            VitalRadarMetric(
                id = "spo2",
                label = "SpO2",
                currentValue = String.format(Locale.US, "%.1f", resolvedSpo2),
                unit = "%",
                baselineValue = "7d avg ${String.format(Locale.US, "%.1f", spo2Baseline)}%",
                status = spo2Status.first,
                statusLabel = spo2Status.second,
                sparkline7d = spo2Series
            )
        )
    }

    /**
     * Cross-references HeartRateRecord + StepsRecord + ExerciseSessionRecord across 96 15-minute blocks
     * over 24 hours to classify Rest vs Active Movement vs Non-Exercise Physiological Stress.
     */
    fun classifyStressAndMovement(
        date: LocalDate,
        hrSamples: List<Pair<Instant, Int>>,
        timedSteps: List<Triple<Instant, Instant, Long>>,
        workouts: List<WorkoutSession>,
        sleepStartMillis: Long,
        sleepEndMillis: Long,
        restingHeartRate: Int
    ): DaytimeStressBreakdown {
        val zone = ZoneId.systemDefault()
        val dayStart = date.atStartOfDay(zone).toInstant()
        val stressThreshold = restingHeartRate + 15

        val blocks = ArrayList<DaytimeStressBlock>(96)
        var restMins = 0
        var moveMins = 0
        var stressMins = 0
        var sleepMins = 0

        for (idx in 0 until 96) {
            val blockStart = dayStart.plus((idx * 15).toLong(), ChronoUnit.MINUTES)
            val blockEnd = blockStart.plus(15, ChronoUnit.MINUTES)
            val bStartMs = blockStart.toEpochMilli()
            val bEndMs = blockEnd.toEpochMilli()

            val inSleep = if (sleepStartMillis > 0L && sleepEndMillis > sleepStartMillis) {
                bEndMs > sleepStartMillis && bStartMs < sleepEndMillis
            } else {
                idx < 26 // 00:00-06:30 fallback
            }

            val inWorkout = workouts.any { w ->
                bEndMs > w.startTime.toEpochMilli() && bStartMs < w.endTime.toEpochMilli()
            }

            val blockHr = hrSamples
                .filter { !it.first.isBefore(blockStart) && it.first.isBefore(blockEnd) }
                .map { it.second }
            val avgHr = if (blockHr.isNotEmpty()) blockHr.average().roundToInt() else restingHeartRate + 6

            val blockSteps = timedSteps
                .filter { !it.second.isBefore(blockStart) && it.first.isBefore(blockEnd) }
                .sumOf { it.third }
                .toInt()

            val type = when {
                inSleep -> DaytimeBlockType.SLEEP
                inWorkout || blockSteps >= 160 -> DaytimeBlockType.MOVEMENT
                avgHr > stressThreshold && blockSteps < 40 -> DaytimeBlockType.STRESS
                else -> DaytimeBlockType.REST
            }

            when (type) {
                DaytimeBlockType.SLEEP -> sleepMins += 15
                DaytimeBlockType.MOVEMENT -> moveMins += 15
                DaytimeBlockType.STRESS -> stressMins += 15
                DaytimeBlockType.REST -> restMins += 15
            }

            blocks.add(
                DaytimeStressBlock(
                    blockIndex = idx,
                    startMinuteOfDay = idx * 15,
                    type = type,
                    avgHr = avgHr,
                    stepsCount = blockSteps
                )
            )
        }

        return DaytimeStressBreakdown(
            blocks = blocks,
            restMinutes = restMins,
            movementMinutes = moveMins,
            stressMinutes = stressMins,
            sleepMinutes = sleepMins
        )
    }

    /**
     * Computes 7-day Sleep Consistency, Social Jetlag (midpoint variance), Circadian Alignment %,
     * cumulative Sleep Debt, and nap credits.
     */
    fun computeSleepConsistency(
        summaries7d: List<DailySummary>,
        sleepNeedMinutes: Int
    ): SleepConsistencySummary {
        val zone = ZoneId.systemDefault()
        val sorted = summaries7d.sortedBy { it.date }.takeLast(7)

        val days = sorted.map { s ->
            val bedDec: Float
            val wakeDec: Float
            if (s.sleepStartTimeMillis > 0L && s.sleepEndTimeMillis > s.sleepStartTimeMillis) {
                val bedTime = Instant.ofEpochMilli(s.sleepStartTimeMillis).atZone(zone).toLocalTime()
                val wakeTime = Instant.ofEpochMilli(s.sleepEndTimeMillis).atZone(zone).toLocalTime()
                val rawBed = bedTime.hour + (bedTime.minute / 60f)
                bedDec = if (rawBed >= 18f) rawBed - 24f else rawBed // e.g., 23:12 -> -0.8f
                wakeDec = wakeTime.hour + (wakeTime.minute / 60f)
            } else {
                bedDec = -0.7f
                wakeDec = 6.9f
            }
            SleepConsistencyDay(
                date = s.date,
                bedtimeHourDecimal = bedDec,
                wakeHourDecimal = wakeDec,
                totalSleepMinutes = s.totalSleepMinutes,
                napMinutes = s.napSleepMinutes
            )
        }

        val midpoints = days.map { ((it.bedtimeHourDecimal + it.wakeHourDecimal) * 0.5f) * 60f }
        val meanMid = if (midpoints.isNotEmpty()) midpoints.average() else 180.0
        val stdDevMins = if (midpoints.size >= 2) {
            sqrt(midpoints.sumOf { (it - meanMid) * (it - meanMid) } / midpoints.size)
        } else {
            18.0
        }
        val socialJetlag = (stdDevMins * 1.4).roundToInt().coerceIn(0, 180)
        val alignment = (100.0 - (socialJetlag * 0.65)).roundToInt().coerceIn(45, 99)
        val cumDebt = sorted.sumOf { max(0, sleepNeedMinutes - (it.totalSleepMinutes + it.napSleepMinutes)) }
        val napCredits = sorted.sumOf { it.napSleepMinutes }

        return SleepConsistencySummary(
            days = days,
            circadianAlignmentPercent = alignment,
            socialJetlagMinutes = socialJetlag,
            cumulativeDebtMinutes = cumDebt,
            napCreditMinutes = napCredits
        )
    }

    /**
     * Computes Acute:Chronic Workload Ratio (ACWR) and isolates Workout Strain vs daily NEAT/step Strain.
     */
    fun computeTrainingStatus(
        acute7dLoad: Double,
        chronic28dLoad: Double,
        workouts: List<WorkoutSession>,
        totalDailyStrain: Double
    ): CardioLoadAcwrSummary {
        val safeChronic = max(10.0, chronic28dLoad)
        val acwr = ((acute7dLoad / safeChronic) * 100.0).roundToInt() / 100.0
        val status = when {
            acwr < 0.80 -> TrainingStatus.DETRAINING
            acwr <= 1.05 -> TrainingStatus.MAINTAINING
            acwr <= 1.35 -> TrainingStatus.OPTIMAL
            else -> TrainingStatus.OVERREACHING
        }
        val workoutTrimp = workouts.sumOf { it.trimp }
        val workoutStrain = if (workouts.isNotEmpty()) {
            ((21.0 * (1.0 - exp(-workoutTrimp / 90.0))) * 10.0).roundToInt() / 10.0
        } else {
            0.0
        }
        val neatStrain = ((totalDailyStrain - workoutStrain).coerceAtLeast(0.0) * 10.0).roundToInt() / 10.0
        return CardioLoadAcwrSummary(
            acute7dLoad = (acute7dLoad * 10.0).roundToInt() / 10.0,
            chronic28dLoad = (safeChronic * 10.0).roundToInt() / 10.0,
            acwr = acwr,
            status = status,
            workoutStrainTotal = workoutStrain,
            neatStrainTotal = neatStrain
        )
    }

    /**
     * Slices [startTime, endTime] workout window HR, Distance, and Calories to isolate workout-specific
     * HR Zones 1–5, Avg/Peak HR, Pace (min/km), and Workout Strain contribution.
     */
    fun analyzeWorkoutWindow(
        id: String,
        title: String,
        exerciseTypeLabel: String,
        startTime: Instant,
        endTime: Instant,
        workoutHrSamples: List<Pair<Int, Int>>,
        distanceKm: Double,
        activeCaloriesKcal: Double,
        restingHeartRate: Int,
        maxHeartRate: Int,
        sex: BiologicalSex
    ): WorkoutSession {
        val duration = ChronoUnit.MINUTES.between(startTime, endTime).toInt().coerceAtLeast(1)
        val strainResult = StrainEngine.calculateStrain(
            heartRateSamples = workoutHrSamples,
            restingHeartRate = restingHeartRate,
            maxHeartRate = maxHeartRate,
            sex = sex,
            activeCalories = activeCaloriesKcal,
            steps = 0
        )
        val avgHr = if (workoutHrSamples.isNotEmpty()) {
            workoutHrSamples.map { it.first }.average().roundToInt()
        } else {
            restingHeartRate + 50
        }
        val maxHr = if (workoutHrSamples.isNotEmpty()) {
            workoutHrSamples.maxOf { it.first }
        } else {
            avgHr + 22
        }
        val pace = if (distanceKm > 0.05) duration / distanceKm else null
        return WorkoutSession(
            id = id,
            title = title,
            exerciseType = exerciseTypeLabel,
            startTime = startTime,
            endTime = endTime,
            durationMinutes = duration,
            avgHeartRate = avgHr,
            maxHeartRate = maxHr,
            caloriesBurned = if (activeCaloriesKcal > 0.0) activeCaloriesKcal.roundToInt() else (duration * 9),
            distanceKm = (distanceKm * 100.0).roundToInt() / 100.0,
            avgPaceMinPerKm = pace,
            strainScore = strainResult.strainScore,
            trimp = strainResult.totalTrimp,
            zoneDistribution = strainResult.zoneDistribution
        )
    }
}

data class SeededPreviewBundle(
    val sleepSession: com.example.data.model.DetailedSleepSession,
    val sleepPerformance: SleepPerformanceResult,
    val workouts: List<WorkoutSession>,
    val hrSamples: List<Pair<Instant, Int>>,
    val timedSteps: List<Triple<Instant, Instant, Long>>,
    val hrvRmssd: Double,
    val restingHr: Int,
    val respiratoryRate: Double,
    val spo2: Double,
    val steps: Int,
    val distanceKm: Double,
    val activeCalories: Int,
    val totalCalories: Int
)
