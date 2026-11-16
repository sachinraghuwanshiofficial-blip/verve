package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.MetricType

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Today : Screen("today", "Today", Icons.Default.Home)
    data object Recovery : Screen("recovery", "Recovery", Icons.Default.Favorite)
    data object Strain : Screen("strain", "Cardio", Icons.Default.Bolt)
    data object Sleep : Screen("sleep", "Sleep", Icons.Default.Bedtime)
    data object Coach : Screen("coach", "AI Coach", Icons.Default.AutoAwesome)
    data object Trends : Screen("trends", "Trends", Icons.Default.QueryStats)
    data object Settings : Screen("settings", "Settings", Icons.Default.Settings)
    data object Onboarding : Screen("onboarding", "Welcome", Icons.Default.Favorite)
    data object TrackActivity : Screen("track_activity", "Track Workout", Icons.AutoMirrored.Filled.DirectionsRun)
    data object HealthInspector : Screen("health_inspector", "Health Data", Icons.Default.HealthAndSafety)
    data class MetricDetail(val metricType: MetricType) :
        Screen("metric_detail_${metricType.routeKey}", metricType.displayTitle, Icons.Default.QueryStats)
    data class PostWorkoutSummary(val workoutId: String) :
        Screen("post_workout_$workoutId", "Workout Summary", Icons.AutoMirrored.Filled.DirectionsRun)

    companion object {
        val bottomNavItems: List<Screen>
            get() = listOf(Today, Recovery, Strain, Sleep, Coach)
    }
}
