package com.example.data.model

import java.time.Instant

data class HeartRateZoneDistribution(
    val restMinutes: Int,      // < 50% HR max
    val zone1Minutes: Int,     // 50-60% (Active Recovery)
    val zone2Minutes: Int,     // 60-70% (Aerobic / Fat Burn)
    val zone3Minutes: Int,     // 70-80% (Tempo / Aerobic Power)
    val zone4Minutes: Int,     // 80-90% (Threshold / Anaerobic)
    val zone5Minutes: Int      // 90-100% (VO2 Max / Peak)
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
    val zoneDistribution: HeartRateZoneDistribution
)
