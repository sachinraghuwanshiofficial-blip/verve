package com.example.data.engine

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.example.data.model.BiologicalSex
import com.example.data.model.DetectedActivityCandidate
import com.example.data.model.WorkoutSession
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

data class WorkoutDeduplicationResult(
    val kept: List<WorkoutSession>,
    val duplicateIdsToDelete: List<String>
)

/**
 * Heuristic Automatic Activity Recognition (AAR) & Workout Deduplication engine.
 *
 * Monitors Health Connect `StepsRecord` cadence deltas over time alongside `HeartRateRecord`
 * samples. Whenever step cadence exceeds 110 steps/min continuously for > 3 minutes alongside an
 * elevated heart rate, emits a `DetectedActivityCandidate` (Walking or Running) that avoids
 * duplicating any already-logged or previously dismissed activity window.
 */
object ActivityRecognitionEngine {

    const val CADENCE_THRESHOLD_SPM = 110.0
    const val RUNNING_CADENCE_THRESHOLD_SPM = 145.0
    const val MIN_CONTINUOUS_DURATION_SECONDS = 180L // strictly > 3 minutes (> 180s)
    const val MAX_BUCKET_GAP_SECONDS = 120L

    private data class CadenceBucket(
        val start: Instant,
        val end: Instant,
        val steps: Long,
        val durationSeconds: Long,
        val cadenceSpm: Double
    )

    fun detectActivities(
        timedSteps: List<Triple<Instant, Instant, Long>>,
        hrSamples: List<Pair<Instant, Int>>,
        restingHeartRate: Int,
        maxHeartRate: Int,
        userWeightKg: Double,
        biologicalSex: BiologicalSex,
        existingWorkouts: List<WorkoutSession> = emptyList(),
        dismissedStartEpochSeconds: Set<Long> = emptySet(),
        now: Instant = Instant.now()
    ): List<DetectedActivityCandidate> {
        if (timedSteps.isEmpty()) return emptyList()

        val safeRhr = restingHeartRate.coerceIn(38, 100)
        val safeMaxHr = maxHeartRate.coerceIn(130, 215)
        val elevatedHrFloor = max(
            safeRhr + 18,
            (safeRhr + (safeMaxHr - safeRhr) * 0.25).roundToInt()
        )

        val buckets = timedSteps
            .mapNotNull { (start, end, count) ->
                val durSec = Duration.between(start, end).seconds
                if (durSec <= 0L || count <= 0L) return@mapNotNull null
                val cadence = count.toDouble() / (durSec / 60.0)
                if (cadence > CADENCE_THRESHOLD_SPM && cadence <= 260.0) {
                    CadenceBucket(start, end, count, durSec, cadence)
                } else {
                    null
                }
            }
            .sortedBy { it.start }

        if (buckets.isEmpty()) return emptyList()

        // Group consecutive >110 spm intervals separated by <= MAX_BUCKET_GAP_SECONDS
        val clusters = mutableListOf<MutableList<CadenceBucket>>()
        for (bucket in buckets) {
            val currentCluster = clusters.lastOrNull()
            if (currentCluster == null) {
                clusters.add(mutableListOf(bucket))
            } else {
                val lastEnd = currentCluster.last().end
                val gapSec = Duration.between(lastEnd, bucket.start).seconds
                if (gapSec <= MAX_BUCKET_GAP_SECONDS) {
                    currentCluster.add(bucket)
                } else {
                    clusters.add(mutableListOf(bucket))
                }
            }
        }

        val sortedHr = hrSamples.filter { it.second in 35..220 }.sortedBy { it.first }
        val candidates = mutableListOf<DetectedActivityCandidate>()
        val zone = ZoneId.systemDefault()

        for (cluster in clusters) {
            val activeDurationSec = cluster.sumOf { it.durationSeconds }
            // Must exceed 3 minutes continuously (> 180 seconds)
            if (activeDurationSec <= MIN_CONTINUOUS_DURATION_SECONDS) continue

            val startTime = cluster.first().start
            val endTime = cluster.last().end
            val totalSteps = cluster.sumOf { it.steps }
            val avgCadence = totalSteps.toDouble() / (activeDurationSec / 60.0)
            if (avgCadence <= CADENCE_THRESHOLD_SPM) continue

            // Check if window overlaps an existing workout or dismissed detection
            if (overlapsExistingWorkout(startTime, endTime, existingWorkouts)) continue
            if (dismissedStartEpochSeconds.any { abs(it - startTime.epochSecond) <= 180L }) continue

            // Verify elevated heart rate alongside the high-cadence interval
            val windowStartPad = startTime.minusSeconds(60)
            val windowEndPad = endTime.plusSeconds(60)
            val windowHr = sortedHr.filter { (ts, _) ->
                !ts.isBefore(windowStartPad) && !ts.isAfter(windowEndPad)
            }
            if (windowHr.isEmpty()) continue

            val avgHr = windowHr.map { it.second }.average().roundToInt()
            val peakHr = windowHr.maxOf { it.second }
            val isElevatedHr = avgHr >= elevatedHrFloor || peakHr >= (elevatedHrFloor + 6)
            if (!isElevatedHr) continue

            val hrPctMax = avgHr.toDouble() / safeMaxHr
            val isRunning = avgCadence >= RUNNING_CADENCE_THRESHOLD_SPM || hrPctMax >= 0.72
            val exerciseType = if (isRunning) "Running" else "Walking"
            val exerciseCode = if (isRunning) {
                ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
            } else {
                ExerciseSessionRecord.EXERCISE_TYPE_WALKING
            }

            // Stride length calibration: ~1.08m running, ~0.76m brisk walking
            val strideMeters = if (isRunning) 1.08 else 0.76
            val distanceKm = round(((totalSteps * strideMeters) / 1000.0) * 100.0) / 100.0
            val durationMinutes = (activeDurationSec / 60.0).roundToInt().coerceAtLeast(4)
            val avgPace = if (distanceKm > 0.05) (activeDurationSec / 60.0) / distanceKm else null

            val metValue = if (isRunning) 9.2 else 4.0
            val activeCalories = (metValue * userWeightKg.coerceIn(40.0, 200.0) * (activeDurationSec / 3600.0))
                .roundToInt()
                .coerceAtLeast(15)

            val weightedHr = StrainEngine.computeWeightedHrSamples(
                rawSamples = windowHr,
                activeWorkoutWindows = listOf(startTime to endTime)
            )
            val strainResult = StrainEngine.calculateStrain(
                heartRateSamples = weightedHr.ifEmpty { listOf(avgHr to activeDurationSec.toInt()) },
                restingHeartRate = safeRhr,
                maxHeartRate = safeMaxHr,
                sex = biologicalSex,
                activeCalories = activeCalories.toDouble(),
                steps = totalSteps.toInt()
            )

            val localHour = startTime.atZone(zone).hour
            val timeOfDayPrefix = when (localHour) {
                in 5..11 -> "Morning"
                in 12..16 -> "Afternoon"
                in 17..20 -> "Evening"
                else -> "Night"
            }
            val noun = if (isRunning) "Run" else "Walk"

            candidates.add(
                DetectedActivityCandidate(
                    id = "aar_${startTime.epochSecond}",
                    title = "$timeOfDayPrefix $noun",
                    exerciseType = exerciseType,
                    exerciseTypeCode = exerciseCode,
                    startTime = startTime,
                    endTime = endTime,
                    durationSeconds = activeDurationSec,
                    totalSteps = totalSteps,
                    avgCadenceSpm = round(avgCadence * 10.0) / 10.0,
                    distanceKm = distanceKm,
                    avgHeartRate = avgHr,
                    maxHeartRate = peakHr,
                    caloriesBurned = activeCalories,
                    avgPaceMinPerKm = avgPace,
                    strainScore = strainResult.strainScore,
                    trimp = round(strainResult.totalTrimp * 10.0) / 10.0,
                    zoneDistribution = strainResult.zoneDistribution,
                    detectedAtMillis = now.toEpochMilli()
                )
            )
        }

        // Return newest candidate first
        return candidates.sortedByDescending { it.endTime }
    }

    /**
     * Deduplicates overlapping workouts across local manual sessions (`verve_*`),
     * confirmed AAR sessions (`aar_*`), and external Health Connect imports (`hc_*`),
     * returning the surviving canonical workouts and IDs to purge from Room.
     */
    fun deduplicateWorkouts(workouts: List<WorkoutSession>): WorkoutDeduplicationResult {
        if (workouts.size <= 1) return WorkoutDeduplicationResult(workouts, emptyList())

        val sorted = workouts.sortedWith(
            compareByDescending<WorkoutSession> { workoutPriorityScore(it) }
                .thenByDescending { it.splits.size }
                .thenByDescending { it.distanceKm }
                .thenByDescending { it.startTime }
        )

        val kept = mutableListOf<WorkoutSession>()
        val duplicateIds = mutableListOf<String>()

        for (candidate in sorted) {
            val isDuplicate = kept.any { existing ->
                areWorkoutsSameSession(existing, candidate)
            }
            if (isDuplicate) {
                duplicateIds.add(candidate.id)
            } else {
                kept.add(candidate)
            }
        }

        return WorkoutDeduplicationResult(
            kept = kept.sortedByDescending { it.startTime },
            duplicateIdsToDelete = duplicateIds
        )
    }

    private fun workoutPriorityScore(workout: WorkoutSession): Int = when {
        workout.id.startsWith("verve_") -> 400
        workout.id.startsWith("aar_") -> 350
        workout.id.startsWith("hc_") -> 200
        else -> 100
    }

    fun areWorkoutsSameSession(a: WorkoutSession, b: WorkoutSession): Boolean {
        val startDiffSec = abs(Duration.between(a.startTime, b.startTime).seconds)
        val endDiffSec = abs(Duration.between(a.endTime, b.endTime).seconds)
        if (startDiffSec <= 120L && endDiffSec <= 180L) return true

        val overlapStart = if (a.startTime.isAfter(b.startTime)) a.startTime else b.startTime
        val overlapEnd = if (a.endTime.isBefore(b.endTime)) a.endTime else b.endTime
        val overlapSec = Duration.between(overlapStart, overlapEnd).seconds
        if (overlapSec <= 0L) return false

        val minDurSec = min(
            Duration.between(a.startTime, a.endTime).seconds.coerceAtLeast(60L),
            Duration.between(b.startTime, b.endTime).seconds.coerceAtLeast(60L)
        )
        return overlapSec.toDouble() / minDurSec.toDouble() >= 0.50
    }

    private fun overlapsExistingWorkout(
        startTime: Instant,
        endTime: Instant,
        existingWorkouts: List<WorkoutSession>
    ): Boolean {
        if (existingWorkouts.isEmpty()) return false
        val candidateDurSec = Duration.between(startTime, endTime).seconds.coerceAtLeast(60L)
        return existingWorkouts.any { existing ->
            val startDiff = abs(Duration.between(existing.startTime, startTime).seconds)
            if (startDiff <= 120L) return@any true

            val overlapStart = if (startTime.isAfter(existing.startTime)) startTime else existing.startTime
            val overlapEnd = if (endTime.isBefore(existing.endTime)) endTime else existing.endTime
            val overlapSec = Duration.between(overlapStart, overlapEnd).seconds
            if (overlapSec <= 0L) return@any false

            val existingDur = Duration.between(existing.startTime, existing.endTime).seconds.coerceAtLeast(60L)
            val minDur = min(candidateDurSec, existingDur)
            overlapSec.toDouble() / minDur.toDouble() >= 0.30
        }
    }
}
