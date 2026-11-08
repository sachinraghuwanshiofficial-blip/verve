package com.example.data.model

enum class BiologicalSex {
    MALE,
    FEMALE
}

data class UserProfile(
    val age: Int = 29,
    val biologicalSex: BiologicalSex = BiologicalSex.MALE,
    val weightKg: Double = 72.0,
    val heightCm: Double = 178.0,
    val baselineRestingHeartRate: Int = 58,
    val manualMaxHeartRate: Int? = null,
    val targetSleepNeedMinutes: Int = 8 * 60, // 8 hours default
    val useDemoDataWhenNoHealthConnect: Boolean = true,
    val hasAcceptedDisclaimer: Boolean = true,
    val aiDataSharingConsent: Boolean = true
) {
    val estimatedMaxHeartRate: Int
        get() = manualMaxHeartRate ?: (208 - (0.7 * age).toInt()) // Tanaka formula
}
