package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.HeartRateZoneDistribution
import com.example.data.model.WorkoutSession
import com.example.data.model.WorkoutSplitsSerializer
import java.time.Instant
import java.time.LocalDate

@Entity(tableName = "workout_sessions")
data class WorkoutEntity(
    @PrimaryKey
    val id: String,
    val date: LocalDate,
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
    val strainScore: Double,
    val trimp: Double,
    val restMinutes: Int,
    val z1Minutes: Int,
    val z2Minutes: Int,
    val z3Minutes: Int,
    val z4Minutes: Int,
    val z5Minutes: Int,
    val elevationGainMeters: Double = 0.0,
    val splitsJson: String = ""
) {
    fun toDomain(): WorkoutSession = WorkoutSession(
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
        zoneDistribution = HeartRateZoneDistribution(
            restMinutes = restMinutes,
            zone1Minutes = z1Minutes,
            zone2Minutes = z2Minutes,
            zone3Minutes = z3Minutes,
            zone4Minutes = z4Minutes,
            zone5Minutes = z5Minutes
        ),
        elevationGainMeters = elevationGainMeters,
        splits = WorkoutSplitsSerializer.decode(splitsJson)
    )

    companion object {
        fun fromDomain(domain: WorkoutSession, date: LocalDate): WorkoutEntity = WorkoutEntity(
            id = domain.id,
            date = date,
            title = domain.title,
            exerciseType = domain.exerciseType,
            startTime = domain.startTime,
            endTime = domain.endTime,
            durationMinutes = domain.durationMinutes,
            avgHeartRate = domain.avgHeartRate,
            maxHeartRate = domain.maxHeartRate,
            caloriesBurned = domain.caloriesBurned,
            distanceKm = domain.distanceKm,
            avgPaceMinPerKm = domain.avgPaceMinPerKm,
            strainScore = domain.strainScore,
            trimp = domain.trimp,
            restMinutes = domain.zoneDistribution.restMinutes,
            z1Minutes = domain.zoneDistribution.zone1Minutes,
            z2Minutes = domain.zoneDistribution.zone2Minutes,
            z3Minutes = domain.zoneDistribution.zone3Minutes,
            z4Minutes = domain.zoneDistribution.zone4Minutes,
            z5Minutes = domain.zoneDistribution.zone5Minutes,
            elevationGainMeters = domain.elevationGainMeters,
            splitsJson = WorkoutSplitsSerializer.encode(domain.splits)
        )
    }
}
