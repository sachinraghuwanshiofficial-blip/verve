package com.example.data.model

import java.time.LocalDate

enum class RecoveryState {
    GREEN,    // 67-99%
    YELLOW,   // 34-66%
    RED       // 1-33%
}

data class DailySummary(
    val date: LocalDate,
    val recoveryScore: Int, // 1 - 99%
    val recoveryState: RecoveryState,
    val strainScore: Double, // 0.0 - 21.0
    val targetStrainMin: Double, // e.g., 10.0
    val targetStrainMax: Double, // e.g., 14.5
    val sleepScore: Int, // 0 - 100%
    
    // Core Vitals
    val hrvRmssd: Double, // ms (nightly average)
    val hrvBaselineMean: Double,
    val hrvBaselineStdDev: Double,
    val restingHeartRate: Int, // bpm
    val rhrBaselineMean: Double,
    val respiratoryRate: Double, // brpm
    val spo2: Double, // %
    val skinTempDeltaCelsius: Double, // +/- °C
    
    // Activity & Strain
    val steps: Int,
    val distanceKm: Double = 0.0,
    val activeCalories: Int,
    val totalCalories: Int,
    val activeMinutes: Int,
    val cardioLoad: Double = 0.0,
    val acuteCardioLoad: Double = 0.0,
    val chronicCardioLoad: Double = 0.0,
    val targetCardioLoadMin: Double = 25.0,
    val targetCardioLoadMax: Double = 85.0,
    val zoneRestMinutes: Int = 0,
    val zone1Minutes: Int = 0,
    val zone2Minutes: Int = 0,
    val zone3Minutes: Int = 0,
    val zone4Minutes: Int = 0,
    val zone5Minutes: Int = 0,

    // Sleep breakdown & Sleep Architecture
    val totalSleepMinutes: Int,
    val sleepNeedMinutes: Int,
    val sleepEfficiencyPercent: Int,
    val deepSleepMinutes: Int,
    val remSleepMinutes: Int,
    val lightSleepMinutes: Int,
    val awakeMinutes: Int,
    val sleepDebtMinutes: Int,
    val sleepStartTimeMillis: Long = 0L,
    val sleepEndTimeMillis: Long = 0L,
    val napSleepMinutes: Int = 0,
    val napCount: Int = 0,
    val sleepLatencyMinutes: Int = 0,
    val wasoMinutes: Int = 0,
    val fullInterruptionsCount: Int = 0,
    val fullInterruptionsMinutes: Int = 0,
    val briefWakeUpsCount: Int = 0,
    val briefWakeUpsMinutes: Int = 0,
    val lowestOvernightHr: Int = 0,
    val avgSleepingHr: Int = 0,
    val overnightHrDipPercent: Double = 0.0,
    val sleepStagesJson: String = "",
    val sleepHrCurveJson: String = "",

    // Calibration flag
    val isCalibrated: Boolean = true,
    val calibrationDaysCount: Int = 14,
    val isLiveHealthConnect: Boolean = false,
    val dataSourceNote: String = ""
)
