package com.example.data.engine

import androidx.health.connect.client.records.SleepSessionRecord
import com.example.data.model.DetailedSleepSession
import com.example.data.model.SleepContinuityMetrics
import com.example.data.model.SleepHeartRatePoint
import com.example.data.model.SleepStageInterval
import com.example.data.model.SleepStageType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object SleepEngine {

    private const val NAP_MAX_MINUTES = 180L

    /**
     * Upgraded Sleep Performance Score Formula (0 - 100%):
     * - 50% Duration Score: min(100, (Time Asleep / Sleep Need) * 100)
     * - 25% Restorative Stages Score: min(100, (RestorativeRatio / 0.42) * 100) where RestorativeRatio = (Deep + REM) / Time Asleep
     * - 15% Sleep Efficiency Score: (Time Asleep / Total Time in Bed) * 100
     * - 10% Continuity Score: max(0, 100 - 15 * FullInterruptions(>5m) - 3 * BriefWakeUps(<=5m))
     */
    fun calculateSleepPerformance(
        totalAsleepMinutes: Int,
        timeInBedMinutes: Int,
        sleepNeedMinutes: Int,
        deepMinutes: Int,
        remMinutes: Int,
        lightMinutes: Int,
        awakeMinutes: Int,
        fullInterruptionsCount: Int = 0,
        briefWakeUpsCount: Int = 0,
        napMinutes: Int = 0
    ): SleepPerformanceResult {
        if (totalAsleepMinutes <= 0) {
            val totalSleepCredit = max(0, napMinutes)
            return SleepPerformanceResult(
                sleepScore = 0,
                efficiencyPercent = 0,
                sleepDebtMinutes = max(0, sleepNeedMinutes - totalSleepCredit),
                deepPercent = 0,
                remPercent = 0,
                awakePercent = if (timeInBedMinutes > 0) 100 else 0,
                durationScoreComponent = 0,
                restorativeScoreComponent = 0,
                efficiencyScoreComponent = 0,
                continuityScoreComponent = 100
            )
        }

        // 1. Duration Score (50%)
        val durationPct = min(100.0, (totalAsleepMinutes.toDouble() / max(60, sleepNeedMinutes)) * 100.0)
        val durationScore = durationPct * 0.50

        // 2. Restorative Stages Score (25%) - benchmark 40%-45% (0.42 target)
        val restorativeRatio = (deepMinutes + remMinutes).toDouble() / max(1, totalAsleepMinutes)
        val restorativePct = min(100.0, (restorativeRatio / 0.42) * 100.0)
        val restorativeScore = restorativePct * 0.25

        // 3. Sleep Efficiency Score (15%)
        val safeTimeInBed = max(totalAsleepMinutes, timeInBedMinutes)
        val efficiencyPct = ((totalAsleepMinutes.toDouble() / max(1, safeTimeInBed)) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
        val efficiencyScore = efficiencyPct * 0.15

        // 4. Continuity Penalty (10%)
        val continuityPct = (100 - (15 * fullInterruptionsCount) - (3 * briefWakeUpsCount)).coerceIn(0, 100)
        val continuityScore = continuityPct * 0.10

        val totalScore = (durationScore + restorativeScore + efficiencyScore + continuityScore)
            .roundToInt()
            .coerceIn(1, 100)

        val effectiveSleepTotal = totalAsleepMinutes + max(0, napMinutes)
        val sleepDebt = max(0, sleepNeedMinutes - effectiveSleepTotal)

        val totalStageBasis = max(1, deepMinutes + remMinutes + lightMinutes + awakeMinutes).toDouble()
        val deepPct = ((deepMinutes / totalStageBasis) * 100.0).roundToInt()
        val remPct = ((remMinutes / totalStageBasis) * 100.0).roundToInt()
        val awakePct = ((awakeMinutes / totalStageBasis) * 100.0).roundToInt()

        return SleepPerformanceResult(
            sleepScore = totalScore,
            efficiencyPercent = efficiencyPct,
            sleepDebtMinutes = sleepDebt,
            deepPercent = deepPct,
            remPercent = remPct,
            awakePercent = awakePct,
            durationScoreComponent = durationPct.roundToInt(),
            restorativeScoreComponent = restorativePct.roundToInt(),
            efficiencyScoreComponent = efficiencyPct,
            continuityScoreComponent = continuityPct
        )
    }

    /**
     * Parses Health Connect SleepSessionRecord list into a separated Main Overnight Sleep
     * session and Naps, calculating stage timeline, Latency, WASO, interruptions, and HR dip.
     */
    fun parseSleepSessions(
        sessions: List<SleepSessionRecord>,
        hrCurve: List<SleepHeartRatePoint> = emptyList(),
        daytimeRhr: Int = 58
    ): ParsedSleepBundle {
        if (sessions.isEmpty()) {
            return ParsedSleepBundle(mainSession = null, napMinutes = 0, napCount = 0)
        }

        val sortedByDuration = sessions.sortedByDescending {
            ChronoUnit.MINUTES.between(it.startTime, it.endTime)
        }
        val mainRecord = sortedByDuration.first()
        val mainDuration = ChronoUnit.MINUTES.between(mainRecord.startTime, mainRecord.endTime).coerceAtLeast(0L)

        // Separate naps (< 3h or shorter secondary sessions)
        var napMins = 0
        var napCount = 0
        for (session in sortedByDuration) {
            if (session == mainRecord && mainDuration >= NAP_MAX_MINUTES) continue
            val dur = ChronoUnit.MINUTES.between(session.startTime, session.endTime).toInt().coerceAtLeast(0)
            if (dur > 0) {
                if (session == mainRecord && mainDuration < NAP_MAX_MINUTES && sortedByDuration.size == 1) {
                    // Only a short nap exists today; credit toward sleep debt without replacing main overnight architecture
                    napMins += dur
                    napCount++
                    return ParsedSleepBundle(mainSession = null, napMinutes = napMins, napCount = napCount)
                } else if (session != mainRecord) {
                    napMins += dur
                    napCount++
                }
            }
        }

        // Parse main overnight session stages chronologically
        val parsedIntervals = parseStageIntervals(mainRecord)
        val continuity = analyzeStageContinuity(parsedIntervals)

        var deepMins = 0
        var remMins = 0
        var lightMins = 0
        var awakeMins = 0

        for (interval in parsedIntervals) {
            when (interval.stage) {
                SleepStageType.DEEP -> deepMins += interval.durationMinutes
                SleepStageType.REM -> remMins += interval.durationMinutes
                SleepStageType.LIGHT -> lightMins += interval.durationMinutes
                SleepStageType.AWAKE -> awakeMins += interval.durationMinutes
            }
        }

        val totalAsleep = (deepMins + remMins + lightMins).coerceAtLeast(0)
        val timeInBed = mainDuration.toInt().coerceAtLeast(totalAsleep + awakeMins)
        val efficiency = if (timeInBed > 0) ((totalAsleep.toDouble() / timeInBed) * 100.0).roundToInt().coerceIn(0, 100) else 0

        val validHr = hrCurve.filter { it.bpm in 30..180 }
        val lowestHr = validHr.minOfOrNull { it.bpm } ?: 0
        val avgHr = if (validHr.isNotEmpty()) validHr.map { it.bpm }.average().roundToInt() else 0
        val hrDipPct = if (lowestHr > 0 && daytimeRhr > 0) {
            (((daytimeRhr - lowestHr).toDouble() / daytimeRhr) * 100.0).coerceIn(-15.0, 45.0)
        } else {
            0.0
        }

        val totalStageBasis = max(1, totalAsleep + awakeMins).toDouble()
        val detail = DetailedSleepSession(
            id = mainRecord.metadata.id.ifBlank { mainRecord.startTime.toEpochMilli().toString() },
            startTime = mainRecord.startTime,
            endTime = mainRecord.endTime,
            totalSleepMinutes = totalAsleep,
            timeInBedMinutes = timeInBed,
            sleepEfficiency = efficiency,
            stages = parsedIntervals,
            deepMinutes = deepMins,
            remMinutes = remMins,
            lightMinutes = lightMins,
            awakeMinutes = awakeMins,
            napMinutes = napMins,
            napCount = napCount,
            continuity = continuity,
            hrCurve = validHr,
            lowestOvernightHr = lowestHr,
            avgSleepingHr = avgHr,
            overnightHrDipPercent = (hrDipPct * 10.0).roundToInt() / 10.0,
            deepPercentage = ((deepMins / totalStageBasis) * 100.0).roundToInt(),
            remPercentage = ((remMins / totalStageBasis) * 100.0).roundToInt(),
            lightPercentage = ((lightMins / totalStageBasis) * 100.0).roundToInt(),
            awakePercentage = ((awakeMins / totalStageBasis) * 100.0).roundToInt(),
            interruptionsCount = continuity.fullInterruptionsCount + continuity.briefWakeUpsCount,
            isSamplePreview = false
        )

        return ParsedSleepBundle(
            mainSession = detail,
            napMinutes = napMins,
            napCount = napCount
        )
    }

    private fun parseStageIntervals(record: SleepSessionRecord): List<SleepStageInterval> {
        if (record.stages.isNotEmpty()) {
            return record.stages
                .sortedBy { it.startTime }
                .mapNotNull { stage ->
                    val mins = ChronoUnit.MINUTES.between(stage.startTime, stage.endTime).toInt()
                    if (mins <= 0) return@mapNotNull null
                    val mapped = when (stage.stage) {
                        SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStageType.DEEP
                        SleepSessionRecord.STAGE_TYPE_REM -> SleepStageType.REM
                        SleepSessionRecord.STAGE_TYPE_AWAKE,
                        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStageType.AWAKE
                        else -> SleepStageType.LIGHT
                    }
                    SleepStageInterval(
                        stage = mapped,
                        startTime = stage.startTime,
                        endTime = stage.endTime,
                        durationMinutes = mins
                    )
                }
        }

        // Synthesize realistic stage distribution if provider wrote a SleepSessionRecord without stage annotations
        val totalMins = ChronoUnit.MINUTES.between(record.startTime, record.endTime).toInt().coerceAtLeast(1)
        val deep = (totalMins * 0.20).toInt()
        val rem = (totalMins * 0.23).toInt()
        val awake = (totalMins * 0.04).toInt()
        val light = (totalMins - deep - rem - awake).coerceAtLeast(0)

        val result = mutableListOf<SleepStageInterval>()
        var cursor = record.startTime
        fun append(type: SleepStageType, mins: Int) {
            if (mins <= 0) return
            val next = cursor.plus(mins.toLong(), ChronoUnit.MINUTES)
            result.add(SleepStageInterval(type, cursor, next, mins))
            cursor = next
        }
        append(SleepStageType.AWAKE, min(awake, 4))
        append(SleepStageType.LIGHT, light / 2)
        append(SleepStageType.DEEP, deep)
        append(SleepStageType.REM, rem / 2)
        append(SleepStageType.LIGHT, light - (light / 2))
        append(SleepStageType.REM, rem - (rem / 2))
        if (awake > 4) append(SleepStageType.AWAKE, awake - 4)
        return result
    }

    /**
     * Derives Latency, WASO, Full Interruptions (> 5 min), and Brief Wake-ups (<= 5 min)
     * from chronologically sorted sleep stage intervals.
     */
    fun analyzeStageContinuity(intervals: List<SleepStageInterval>): SleepContinuityMetrics {
        if (intervals.isEmpty()) return SleepContinuityMetrics()
        val sorted = intervals.sortedBy { it.startTime }

        val firstAsleepIdx = sorted.indexOfFirst { it.stage != SleepStageType.AWAKE }
        val lastAsleepIdx = sorted.indexOfLast { it.stage != SleepStageType.AWAKE }
        if (firstAsleepIdx == -1 || lastAsleepIdx == -1) {
            return SleepContinuityMetrics(latencyMinutes = sorted.sumOf { it.durationMinutes })
        }

        // Initial AWAKE block(s) starting from bedtime -> Sleep Latency
        val latency = sorted.take(firstAsleepIdx)
            .filter { it.stage == SleepStageType.AWAKE }
            .sumOf { it.durationMinutes }

        // Mid-sleep AWAKE intervals strictly between sleep onset and final wake onset -> WASO
        var waso = 0
        var fullCount = 0
        var fullMins = 0
        var briefCount = 0
        var briefMins = 0

        for (i in (firstAsleepIdx + 1) until lastAsleepIdx) {
            val interval = sorted[i]
            if (interval.stage == SleepStageType.AWAKE && interval.durationMinutes > 0) {
                waso += interval.durationMinutes
                if (interval.durationMinutes > 5) {
                    fullCount++
                    fullMins += interval.durationMinutes
                } else {
                    briefCount++
                    briefMins += interval.durationMinutes
                }
            }
        }

        return SleepContinuityMetrics(
            latencyMinutes = latency,
            wasoMinutes = waso,
            fullInterruptionsCount = fullCount,
            fullInterruptionsMinutes = fullMins,
            briefWakeUpsCount = briefCount,
            briefWakeUpsMinutes = briefMins
        )
    }

    /**
     * Generates a clean preview Sleep Architecture dataset matching:
     * 7h 53m (473m) asleep, 1h 58m (118m) REM, 4h 22m (262m) Light,
     * 1h 33m (93m) Deep, 8m Awake, window 2:44 AM - 10:45 AM.
     */
    fun generatePreviewSleepData(date: LocalDate = LocalDate.now()): DetailedSleepSession {
        val zone = ZoneId.systemDefault()
        val start = date.atTime(2, 44).atZone(zone).toInstant()
        val end = date.atTime(10, 45).atZone(zone).toInstant() // 481 mins total

        // Sum verification:
        // Awake: 4 + 2 + 2 = 8m (Latency 4m, WASO 4m from 2 brief wake-ups)
        // Light: 24 + 48 + 42 + 46 + 50 + 52 = 262m (4h 22m)
        // Deep:  38 + 32 + 23 = 93m (1h 33m)
        // REM:   22 + 30 + 34 + 32 = 118m (1h 58m)
        // Total Asleep = 262 + 93 + 118 = 473m (7h 53m); Total Time in Bed = 481m (8h 01m)
        val specs = listOf(
            SleepStageType.AWAKE to 4,
            SleepStageType.LIGHT to 24,
            SleepStageType.DEEP to 38,
            SleepStageType.LIGHT to 48,
            SleepStageType.REM to 22,
            SleepStageType.AWAKE to 2,
            SleepStageType.LIGHT to 42,
            SleepStageType.DEEP to 32,
            SleepStageType.LIGHT to 46,
            SleepStageType.REM to 30,
            SleepStageType.DEEP to 23,
            SleepStageType.LIGHT to 50,
            SleepStageType.REM to 34,
            SleepStageType.AWAKE to 2,
            SleepStageType.LIGHT to 52,
            SleepStageType.REM to 32
        )

        val stages = mutableListOf<SleepStageInterval>()
        var cursor = start
        for ((type, mins) in specs) {
            val next = cursor.plus(mins.toLong(), ChronoUnit.MINUTES)
            stages.add(SleepStageInterval(type, cursor, next, mins))
            cursor = next
        }

        // Smooth aligned sleeping heart rate curve (lower during deep SWS, mild rise in REM/wake)
        val hrValues = listOf(
            64, 62, 58, 55, 53, 52, 54, 57, 60, 58,
            56, 53, 52, 54, 56, 59, 61, 57, 55, 54,
            56, 58, 60, 59, 57, 56, 58, 61, 63
        )
        val totalSpanMs = ChronoUnit.MILLIS.between(start, end).coerceAtLeast(1L)
        val hrCurve = hrValues.mapIndexed { idx, bpm ->
            val t = start.toEpochMilli() + (totalSpanMs * idx / (hrValues.size - 1))
            SleepHeartRatePoint(t, bpm)
        }

        val continuity = analyzeStageContinuity(stages)
        return DetailedSleepSession(
            id = "preview_${date}",
            startTime = start,
            endTime = end,
            totalSleepMinutes = 473,
            timeInBedMinutes = 481,
            sleepEfficiency = 98,
            stages = stages,
            deepMinutes = 93,
            remMinutes = 118,
            lightMinutes = 262,
            awakeMinutes = 8,
            napMinutes = 0,
            napCount = 0,
            continuity = continuity,
            hrCurve = hrCurve,
            lowestOvernightHr = 52,
            avgSleepingHr = 57,
            overnightHrDipPercent = 12.0,
            deepPercentage = 19,
            remPercentage = 25,
            lightPercentage = 54,
            awakePercentage = 2,
            interruptionsCount = continuity.fullInterruptionsCount + continuity.briefWakeUpsCount,
            isSamplePreview = true
        )
    }
}

data class ParsedSleepBundle(
    val mainSession: DetailedSleepSession?,
    val napMinutes: Int,
    val napCount: Int
)

data class SleepPerformanceResult(
    val sleepScore: Int,
    val efficiencyPercent: Int,
    val sleepDebtMinutes: Int,
    val deepPercent: Int,
    val remPercent: Int,
    val awakePercent: Int,
    val durationScoreComponent: Int = 0,
    val restorativeScoreComponent: Int = 0,
    val efficiencyScoreComponent: Int = 0,
    val continuityScoreComponent: Int = 100
)
