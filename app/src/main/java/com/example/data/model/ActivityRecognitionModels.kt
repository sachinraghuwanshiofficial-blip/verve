package com.example.data.model

import org.json.JSONObject
import java.time.Instant
import kotlin.math.roundToInt

/**
 * Candidate activity detected automatically from background Health Connect step cadence
 * (> 110 steps/min continuously for > 3 minutes) paired with elevated heart rate.
 */
data class DetectedActivityCandidate(
    val id: String,
    val title: String,
    val exerciseType: String,
    val exerciseTypeCode: Int,
    val startTime: Instant,
    val endTime: Instant,
    val durationSeconds: Long,
    val totalSteps: Long,
    val avgCadenceSpm: Double,
    val distanceKm: Double,
    val avgHeartRate: Int,
    val maxHeartRate: Int,
    val caloriesBurned: Int,
    val avgPaceMinPerKm: Double?,
    val strainScore: Double,
    val trimp: Double,
    val zoneDistribution: HeartRateZoneDistribution,
    val detectedAtMillis: Long = System.currentTimeMillis()
) {
    val durationMinutes: Int
        get() = (durationSeconds / 60.0).roundToInt().coerceAtLeast(1)

    val notificationMessage: String
        get() {
            val noun = if (exerciseType.equals("Running", ignoreCase = true)) "run" else "walk"
            return "We noticed a ${durationMinutes}-minute $noun! Tap to review and save."
        }

    fun toWorkoutSession(): WorkoutSession = WorkoutSession(
        id = id,
        title = title,
        exerciseType = exerciseType,
        startTime = startTime,
        endTime = endTime,
        durationMinutes = durationMinutes,
        avgHeartRate = avgHeartRate,
        maxHeartRate = maxHeartRate,
        caloriesBurned = caloriesBurned,
        distanceKm = distanceKm,
        avgPaceMinPerKm = avgPaceMinPerKm,
        strainScore = strainScore,
        trimp = trimp,
        zoneDistribution = zoneDistribution
    )
}

object DetectedActivitySerializer {
    fun encode(candidate: DetectedActivityCandidate): String {
        val z = candidate.zoneDistribution
        return JSONObject().apply {
            put("id", candidate.id)
            put("title", candidate.title)
            put("exerciseType", candidate.exerciseType)
            put("exerciseTypeCode", candidate.exerciseTypeCode)
            put("startMs", candidate.startTime.toEpochMilli())
            put("endMs", candidate.endTime.toEpochMilli())
            put("durationSec", candidate.durationSeconds)
            put("totalSteps", candidate.totalSteps)
            put("avgCadence", candidate.avgCadenceSpm)
            put("distanceKm", candidate.distanceKm)
            put("avgHr", candidate.avgHeartRate)
            put("maxHr", candidate.maxHeartRate)
            put("calories", candidate.caloriesBurned)
            put("avgPace", candidate.avgPaceMinPerKm ?: -1.0)
            put("strain", candidate.strainScore)
            put("trimp", candidate.trimp)
            put("zRest", z.restMinutes)
            put("z1", z.zone1Minutes)
            put("z2", z.zone2Minutes)
            put("z3", z.zone3Minutes)
            put("z4", z.zone4Minutes)
            put("z5", z.zone5Minutes)
            put("detectedAtMs", candidate.detectedAtMillis)
        }.toString()
    }

    fun decode(json: String?): DetectedActivityCandidate? {
        if (json.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(json)
            val paceRaw = obj.optDouble("avgPace", -1.0)
            DetectedActivityCandidate(
                id = obj.getString("id"),
                title = obj.getString("title"),
                exerciseType = obj.getString("exerciseType"),
                exerciseTypeCode = obj.getInt("exerciseTypeCode"),
                startTime = Instant.ofEpochMilli(obj.getLong("startMs")),
                endTime = Instant.ofEpochMilli(obj.getLong("endMs")),
                durationSeconds = obj.getLong("durationSec"),
                totalSteps = obj.getLong("totalSteps"),
                avgCadenceSpm = obj.getDouble("avgCadence"),
                distanceKm = obj.getDouble("distanceKm"),
                avgHeartRate = obj.getInt("avgHr"),
                maxHeartRate = obj.getInt("maxHr"),
                caloriesBurned = obj.getInt("calories"),
                avgPaceMinPerKm = if (paceRaw > 0.0) paceRaw else null,
                strainScore = obj.getDouble("strain"),
                trimp = obj.getDouble("trimp"),
                zoneDistribution = HeartRateZoneDistribution(
                    restMinutes = obj.optInt("zRest", 0),
                    zone1Minutes = obj.optInt("z1", 0),
                    zone2Minutes = obj.optInt("z2", 0),
                    zone3Minutes = obj.optInt("z3", 0),
                    zone4Minutes = obj.optInt("z4", 0),
                    zone5Minutes = obj.optInt("z5", 0)
                ),
                detectedAtMillis = obj.optLong("detectedAtMs", System.currentTimeMillis())
            )
        } catch (e: Exception) {
            null
        }
    }
}

object SyncStatusFormatter {
    fun formatRelativeSyncTime(
        lastSyncMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        isSyncing: Boolean = false
    ): String {
        if (isSyncing) return "Syncing…"
        if (lastSyncMillis == null || lastSyncMillis <= 0L) return "Tap to sync"
        val elapsedSec = ((nowMillis - lastSyncMillis) / 1000L).coerceAtLeast(0L)
        return when {
            elapsedSec < 60L -> "Synced just now"
            elapsedSec < 3600L -> "Synced ${elapsedSec / 60L}m ago"
            elapsedSec < 86_400L -> "Synced ${elapsedSec / 3600L}h ago"
            else -> "Synced ${elapsedSec / 86_400L}d ago"
        }
    }
}
