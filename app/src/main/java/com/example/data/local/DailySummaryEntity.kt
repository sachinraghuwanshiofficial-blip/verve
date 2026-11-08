package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.DailySummary
import com.example.data.model.RecoveryState
import java.time.LocalDate

@Entity(tableName = "daily_summaries")
data class DailySummaryEntity(
    @PrimaryKey
    val date: LocalDate,
    val recoveryScore: Int,
    val recoveryState: RecoveryState,
    val strainScore: Double,
    val targetStrainMin: Double,
    val targetStrainMax: Double,
    val sleepScore: Int,
    
    val hrvRmssd: Double,
    val hrvBaselineMean: Double,
    val hrvBaselineStdDev: Double,
    val restingHeartRate: Int,
    val rhrBaselineMean: Double,
    val respiratoryRate: Double,
    val spo2: Double,
    val skinTempDeltaCelsius: Double,
    
    val steps: Int,
    val activeCalories: Int,
    val totalCalories: Int,
    val activeMinutes: Int,
    
    val totalSleepMinutes: Int,
    val sleepNeedMinutes: Int,
    val sleepEfficiencyPercent: Int,
    val deepSleepMinutes: Int,
    val remSleepMinutes: Int,
    val lightSleepMinutes: Int,
    val awakeMinutes: Int,
    val sleepDebtMinutes: Int,
    
    val isCalibrated: Boolean,
    val calibrationDaysCount: Int
) {
    fun toDomain(): DailySummary = DailySummary(
        date = date,
        recoveryScore = recoveryScore,
        recoveryState = recoveryState,
        strainScore = strainScore,
        targetStrainMin = targetStrainMin,
        targetStrainMax = targetStrainMax,
        sleepScore = sleepScore,
        hrvRmssd = hrvRmssd,
        hrvBaselineMean = hrvBaselineMean,
        hrvBaselineStdDev = hrvBaselineStdDev,
        restingHeartRate = restingHeartRate,
        rhrBaselineMean = rhrBaselineMean,
        respiratoryRate = respiratoryRate,
        spo2 = spo2,
        skinTempDeltaCelsius = skinTempDeltaCelsius,
        steps = steps,
        activeCalories = activeCalories,
        totalCalories = totalCalories,
        activeMinutes = activeMinutes,
        totalSleepMinutes = totalSleepMinutes,
        sleepNeedMinutes = sleepNeedMinutes,
        sleepEfficiencyPercent = sleepEfficiencyPercent,
        deepSleepMinutes = deepSleepMinutes,
        remSleepMinutes = remSleepMinutes,
        lightSleepMinutes = lightSleepMinutes,
        awakeMinutes = awakeMinutes,
        sleepDebtMinutes = sleepDebtMinutes,
        isCalibrated = isCalibrated,
        calibrationDaysCount = calibrationDaysCount
    )

    companion object {
        fun fromDomain(domain: DailySummary): DailySummaryEntity = DailySummaryEntity(
            date = domain.date,
            recoveryScore = domain.recoveryScore,
            recoveryState = domain.recoveryState,
            strainScore = domain.strainScore,
            targetStrainMin = domain.targetStrainMin,
            targetStrainMax = domain.targetStrainMax,
            sleepScore = domain.sleepScore,
            hrvRmssd = domain.hrvRmssd,
            hrvBaselineMean = domain.hrvBaselineMean,
            hrvBaselineStdDev = domain.hrvBaselineStdDev,
            restingHeartRate = domain.restingHeartRate,
            rhrBaselineMean = domain.rhrBaselineMean,
            respiratoryRate = domain.respiratoryRate,
            spo2 = domain.spo2,
            skinTempDeltaCelsius = domain.skinTempDeltaCelsius,
            steps = domain.steps,
            activeCalories = domain.activeCalories,
            totalCalories = domain.totalCalories,
            activeMinutes = domain.activeMinutes,
            totalSleepMinutes = domain.totalSleepMinutes,
            sleepNeedMinutes = domain.sleepNeedMinutes,
            sleepEfficiencyPercent = domain.sleepEfficiencyPercent,
            deepSleepMinutes = domain.deepSleepMinutes,
            remSleepMinutes = domain.remSleepMinutes,
            lightSleepMinutes = domain.lightSleepMinutes,
            awakeMinutes = domain.awakeMinutes,
            sleepDebtMinutes = domain.sleepDebtMinutes,
            isCalibrated = domain.isCalibrated,
            calibrationDaysCount = domain.calibrationDaysCount
        )
    }
}
