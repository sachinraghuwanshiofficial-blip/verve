package com.example.data.model

import java.time.Instant

enum class SleepStageType {
    AWAKE,
    LIGHT,
    DEEP,
    REM
}

data class SleepStageInterval(
    val stage: SleepStageType,
    val startTime: Instant,
    val endTime: Instant,
    val durationMinutes: Int
)

data class DetailedSleepSession(
    val id: String,
    val startTime: Instant,
    val endTime: Instant,
    val totalSleepMinutes: Int,
    val timeInBedMinutes: Int,
    val sleepEfficiency: Int,
    val stages: List<SleepStageInterval>,
    val deepPercentage: Int,
    val remPercentage: Int,
    val lightPercentage: Int,
    val awakePercentage: Int,
    val interruptionsCount: Int
)
