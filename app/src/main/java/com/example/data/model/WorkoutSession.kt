package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

data class HeartRateZoneDistribution(
    val restMinutes: Int,      // < 50% HR max
    val zone1Minutes: Int,     // 50-60% (Active Recovery)
    val zone2Minutes: Int,     // 60-70% (Aerobic / Fat Burn)
    val zone3Minutes: Int,     // 70-80% (Tempo / Aerobic Power)
    val zone4Minutes: Int,     // 80-90% (Threshold / Anaerobic)
    val zone5Minutes: Int      // 90-100% (VO2 Max / Peak)
)

data class KilometerSplit(
    val splitIndex: Int,
    val splitDurationSeconds: Long,
    val paceMinPerKm: Double,
    val avgHeartRate: Int,
    val elevationGainMeters: Double = 0.0
)

data class WorkoutSession(
    val id: String,
    val title: String,
    val exerciseType: String,
    val startTime: Instant,
    val endTime: Instant,
    val durationMinutes: Int,
    val avgHeartRate: Int,
    val maxHeartRate: Int,
    val caloriesBurned: Int,
    val distanceKm: Double = 0.0,
    val avgPaceMinPerKm: Double? = null,
    val strainScore: Double, // 0.0 - 21.0
    val trimp: Double,
    val zoneDistribution: HeartRateZoneDistribution,
    val elevationGainMeters: Double = 0.0,
    val splits: List<KilometerSplit> = emptyList()
)

data class WorkoutHistoricalComparison(
    val exerciseType: String,
    val comparableSessionCount: Int,
    val avg30dDistanceKm: Double?,
    val avg30dPaceMinPerKm: Double?,
    val avg30dHeartRate: Int?,
    val distanceDeltaKm: Double?,
    val paceDeltaSecondsPerKm: Int?, // negative = faster than 30d avg
    val heartRateDeltaBpm: Int?,
    val headlineSummary: String
)

data class PostWorkoutSummaryData(
    val workout: WorkoutSession,
    val durationSeconds: Long,
    val syncedToHealthConnect: Boolean,
    val hrZoneBounds: List<HrZoneBound>,
    val fastestSplitIndex: Int?,
    val comparison: WorkoutHistoricalComparison,
    val isAutoDetectedReview: Boolean = false,
    val detectedCadenceSpm: Double? = null,
    val detectedSteps: Long? = null,
    val detectedCandidateId: String? = null
)

object WorkoutSplitsSerializer {
    fun encode(splits: List<KilometerSplit>): String {
        if (splits.isEmpty()) return ""
        val arr = JSONArray()
        for (s in splits) {
            arr.put(
                JSONObject().apply {
                    put("idx", s.splitIndex)
                    put("dur", s.splitDurationSeconds)
                    put("pace", s.paceMinPerKm)
                    put("hr", s.avgHeartRate)
                    put("elev", s.elevationGainMeters)
                }
            )
        }
        return arr.toString()
    }

    fun decode(json: String): List<KilometerSplit> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                KilometerSplit(
                    splitIndex = obj.optInt("idx", i + 1),
                    splitDurationSeconds = obj.optLong("dur", 0L),
                    paceMinPerKm = obj.optDouble("pace", 0.0),
                    avgHeartRate = obj.optInt("hr", 0),
                    elevationGainMeters = obj.optDouble("elev", 0.0)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
