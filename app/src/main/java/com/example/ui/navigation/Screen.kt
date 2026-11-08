package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Today : Screen("today", "Today", Icons.Default.Home)
    object Recovery : Screen("recovery", "Recovery", Icons.Default.Favorite)
    object Strain : Screen("strain", "Strain", Icons.Default.Bolt)
    object Sleep : Screen("sleep", "Sleep", Icons.Default.Bedtime)
    object Coach : Screen("coach", "AI Coach", Icons.Default.AutoAwesome)
    object Trends : Screen("trends", "Trends", Icons.Default.QueryStats)
    object Settings : Screen("settings", "Settings", Icons.Default.Settings)
    object Onboarding : Screen("onboarding", "Welcome", Icons.Default.Favorite)

    companion object {
        val bottomNavItems = listOf(Today, Recovery, Strain, Sleep, Coach)
    }
}
