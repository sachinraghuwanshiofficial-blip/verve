package com.example

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.ui.VerveViewModel
import com.example.ui.screens.ActivityTrackerScreen
import com.example.ui.screens.AiCoachScreen
import com.example.ui.screens.HealthDataInspectorScreen
import com.example.ui.screens.RecoveryDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepDetailScreen
import com.example.ui.screens.StrainDetailScreen
import com.example.ui.screens.TrendsScreen
import kotlinx.coroutines.flow.first
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test recovery detail screen renders`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        composeTestRule.setContent {
            RecoveryDetailScreen(
                viewModel = viewModel,
                onNavigateBack = {},
                onOpenAiCoach = {}
            )
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `test strain detail screen renders`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        composeTestRule.setContent {
            StrainDetailScreen(
                viewModel = viewModel,
                onNavigateBack = {},
                onOpenAiCoach = {}
            )
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `test sleep detail screen renders`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        composeTestRule.setContent {
            SleepDetailScreen(
                viewModel = viewModel,
                onNavigateBack = {},
                onOpenAiCoach = {}
            )
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `test ai coach screen renders`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        composeTestRule.setContent {
            AiCoachScreen(
                viewModel = viewModel,
                onNavigateBack = {}
            )
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `test clicking all bottom nav items and cards in VerveApp`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        kotlinx.coroutines.runBlocking {
            viewModel.repository.seedInitialHistoricalData()
            viewModel.updateProfile(viewModel.userProfile.value.copy(hasCompletedOnboarding = true))
        }

        org.robolectric.shadows.ShadowLog.stream = System.out
        composeTestRule.setContent {
            VerveApp(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        // 1. Click Recovery chip on TodayScreen -> navigates to RecoveryDetailScreen
        composeTestRule.onNodeWithTag("legend_chip_recovery").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recovery_detail_screen").assertExists()

        // Navigate back to Today
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_screen").assertExists()

        // 2. Click Strain chip on TodayScreen -> navigates to Cardio (StrainDetailScreen)
        composeTestRule.onNodeWithTag("legend_chip_strain").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("strain_detail_screen").assertExists()

        // Navigate back to Today
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_screen").assertExists()

        // 3. Click Sleep chip on TodayScreen -> navigates to SleepDetailScreen
        composeTestRule.onNodeWithTag("legend_chip_sleep").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sleep_detail_screen").assertExists()

        // Navigate back to Today
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_screen").assertExists()

        // 4. Scroll and click AI Coach card -> navigates to AiCoachScreen
        composeTestRule.onNodeWithTag("today_screen").performScrollToNode(hasTestTag("ai_coach_card"))
        composeTestRule.onNodeWithTag("ai_coach_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_coach_screen").assertExists()
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.waitForIdle()

        // 5. Scroll and click Energy Bank card -> opens MetricDetailScreen & switches 1D/3D/7D/30D
        composeTestRule.onNodeWithTag("today_screen").performScrollToNode(hasTestTag("energy_bank_card"))
        composeTestRule.onNodeWithTag("energy_bank_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("metric_detail_screen").assertExists()
        composeTestRule.onNodeWithTag("timeframe_pill_3D").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("timeframe_pill_7D").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("timeframe_pill_30D").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("metric_detail_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_screen").assertExists()

        // 6. Click Bottom Navigation items
        composeTestRule.onNodeWithTag("nav_item_recovery").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recovery_detail_screen").assertExists()

        composeTestRule.onNodeWithTag("nav_item_strain").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("strain_detail_screen").assertExists()

        composeTestRule.onNodeWithTag("nav_item_sleep").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sleep_detail_screen").assertExists()

        composeTestRule.onNodeWithTag("nav_item_coach").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_coach_screen").assertExists()

        composeTestRule.onNodeWithTag("nav_item_today").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_screen").assertExists()

        // 7. Click Settings button -> navigates to SettingsScreen -> open Edit Profile
        composeTestRule.onNodeWithTag("settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertExists()
        composeTestRule.onNodeWithTag("edit_profile_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_screen").assertExists()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_back_step").assertExists()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_explore_demo_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertExists()
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_screen").assertExists()

        // 8. Verify primary action buttons on TodayScreen are present and clickable
        composeTestRule.onNodeWithTag("manual_entry_button").assertHasClickAction()
        composeTestRule.onNodeWithTag("refresh_button").assertHasClickAction()
        composeTestRule.onNodeWithTag("settings_button").assertHasClickAction()
    }

    @Test
    fun `test trends screen renders and switches filter tabs`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        kotlinx.coroutines.runBlocking {
            viewModel.repository.seedInitialHistoricalData()
        }
        composeTestRule.setContent {
            TrendsScreen(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("trends_screen").assertExists()
        composeTestRule.onNodeWithText("Past 30 Days").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Past 7 Days").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `test settings screen renders`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        composeTestRule.setContent {
            SettingsScreen(viewModel = viewModel, onNavigateBack = {})
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertExists()
        composeTestRule.onNodeWithTag("settings_profile_card").assertExists()
    }

    @Test
    fun `test sample data is purged cleanly when live data is written`() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        val repo = viewModel.repository
        repo.deleteAllData()
        repo.seedInitialHistoricalData()

        val seeded = repo.getRecentSummaries(30).first()
        assertTrue("Sample data should exist initially", seeded.isNotEmpty())
        assertTrue("Sample data should be marked non-live", seeded.all { !it.isLiveHealthConnect })

        val saved = repo.saveManualBiometrics(hrv = 64.0, rhr = 52, sleepHours = 8.0, steps = 11200, activeCalories = 540)
        assertTrue("Saved live summary must be marked isLiveHealthConnect = true", saved.isLiveHealthConnect)

        repo.database.dailySummaryDao().deleteSampleSummaries()
        repo.database.workoutDao().deleteSampleWorkouts()

        val afterPurge = repo.getRecentSummaries(30).first()
        assertEquals("Only live summaries should remain after purging sample data", 1, afterPurge.size)
        assertEquals(11200, afterPurge.first().steps)
    }

    @Test
    fun `test activity tracker screen renders and switches activities`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        com.example.service.WorkoutTrackerController.stopAndReset()

        composeTestRule.setContent {
            ActivityTrackerScreen(
                viewModel = viewModel,
                onNavigateBack = {}
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("activity_tracker_screen").assertExists()
        composeTestRule.onNodeWithTag("activity_chip_walking").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("start_activity_button").assertHasClickAction()
    }

    @Test
    fun `test health data inspector screen renders and loads raw report`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        composeTestRule.setContent {
            HealthDataInspectorScreen(
                viewModel = viewModel,
                onNavigateBack = {}
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("health_inspector_screen").assertExists()
        composeTestRule.onNodeWithTag("refresh_inspector_button").assertHasClickAction()
    }

    @Test
    fun `test saving tracked activity updates distance calories and cardio load`() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        val repo = viewModel.repository
        repo.deleteAllData()
        repo.seedInitialHistoricalData()

        val before = repo.getTodaySummary().first()!!
        val now = Instant.now()
        val (workout, _) = repo.saveTrackedActivity(
            title = "Evening 5K Run",
            exerciseTypeLabel = "Running",
            exerciseTypeCode = androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            startTime = now.minusSeconds(1800),
            endTime = now,
            durationSeconds = 1800L,
            distanceKm = 5.0,
            activeCalories = 350,
            avgSpeedMps = 2.78
        )

        assertEquals(5.0, workout.distanceKm, 0.01)
        val after = repo.getTodaySummary().first()!!
        assertEquals(before.distanceKm + 5.0, after.distanceKm, 0.02)
        assertEquals(before.activeCalories + 350, after.activeCalories)
        assertTrue("Cardio load should increase after saving a workout", after.cardioLoad > before.cardioLoad)
    }

    @Test
    fun `test upgraded sleep architecture screen shows hero pills hypnogram continuity and insights`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        kotlinx.coroutines.runBlocking {
            viewModel.repository.deleteAllData()
            viewModel.repository.seedInitialHistoricalData()
        }

        composeTestRule.setContent {
            SleepDetailScreen(
                viewModel = viewModel,
                onNavigateBack = {},
                onOpenAiCoach = {}
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sleep_detail_screen").assertExists()
        composeTestRule.onNodeWithTag("sleep_hero_card").assertExists()
        composeTestRule.onNodeWithTag("sleep_window_pill", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("hr_dip_pill", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("sleep_hypnogram_card").assertExists()

        composeTestRule.onNodeWithTag("sleep_detail_screen")
            .performScrollToNode(hasTestTag("sleep_continuity_card"))
        composeTestRule.onNodeWithTag("sleep_continuity_card").assertExists()

        composeTestRule.onNodeWithTag("sleep_detail_screen")
            .performScrollToNode(hasTestTag("sleep_consistency_card"))
        composeTestRule.onNodeWithTag("sleep_consistency_card").assertExists()

        composeTestRule.onNodeWithTag("sleep_detail_screen")
            .performScrollToNode(hasTestTag("restorative_insights_card"))
        composeTestRule.onNodeWithTag("restorative_insights_card").assertExists()
        composeTestRule.onNodeWithTag("sleep_debt_insight").assertExists()
    }

    @Test
    fun `test command center cards deduplication, recovery sensors toggle, and cardio sub-filters`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        kotlinx.coroutines.runBlocking {
            viewModel.repository.deleteAllData()
            viewModel.repository.seedInitialHistoricalData()
            viewModel.updateProfile(viewModel.userProfile.value.copy(hasCompletedOnboarding = true))
        }

        composeTestRule.setContent {
            VerveApp(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        // TodayScreen renders Energy Bank & Stress/Movement without duplicated HealthMonitorGrid
        composeTestRule.onNodeWithTag("today_screen")
            .performScrollToNode(hasTestTag("energy_bank_card"))
        composeTestRule.onNodeWithTag("energy_bank_card").assertExists()

        composeTestRule.onNodeWithTag("today_screen")
            .performScrollToNode(hasTestTag("stress_movement_card"))
        composeTestRule.onNodeWithTag("stress_movement_card").assertExists()
        composeTestRule.onNodeWithTag("health_monitor_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("optional_health_modules_card").assertDoesNotExist()

        // Switch to Recovery tab: Health Monitor & Available Sensors toggle live here
        composeTestRule.onNodeWithTag("nav_item_recovery").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recovery_detail_screen")
            .performScrollToNode(hasTestTag("health_monitor_card"))
        composeTestRule.onNodeWithTag("health_monitor_card").assertExists()
        composeTestRule.onNodeWithTag("recovery_detail_screen")
            .performScrollToNode(hasTestTag("available_sensors_card"))
        composeTestRule.onNodeWithTag("available_sensors_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recovery_detail_screen")
            .performScrollToNode(hasTestTag("optional_health_modules_card"))
        composeTestRule.onNodeWithTag("optional_health_modules_card").assertExists()

        // Switch to Cardio (Strain) tab and verify ACWR gauge + sub-filter chips
        composeTestRule.onNodeWithTag("nav_item_strain").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cardio_filter_workouts").assertExists()
        composeTestRule.onNodeWithTag("cardio_filter_hr_zones").assertExists()
        composeTestRule.onNodeWithTag("cardio_filter_activity").assertExists()
        composeTestRule.onNodeWithTag("strain_detail_screen")
            .performScrollToNode(hasTestTag("training_status_gauge_card"))
        composeTestRule.onNodeWithTag("training_status_gauge_card").assertExists()
    }

    @Test
    fun `test 3-step onboarding flow personalizes baselines and completes to today screen`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        kotlinx.coroutines.runBlocking {
            viewModel.repository.deleteAllData()
            viewModel.repository.seedInitialHistoricalData()
            viewModel.updateProfile(viewModel.userProfile.value.copy(hasCompletedOnboarding = false))
        }

        composeTestRule.setContent {
            VerveApp(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        // Step 1: Age & Biological Sex
        composeTestRule.onNodeWithTag("onboarding_screen").assertExists()
        composeTestRule.onNodeWithTag("onboarding_age_plus").performClick()
        composeTestRule.onNodeWithTag("onboarding_sex_female").performClick()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 2: Height & Weight with unit toggles
        composeTestRule.onNodeWithTag("height_unit_right").performClick()
        composeTestRule.onNodeWithTag("weight_unit_right").performClick()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 3: Primary Goal & Personalized Baselines Preview
        composeTestRule.onNodeWithTag("onboarding_goal_build_fitness").performClick()
        composeTestRule.onNodeWithTag("onboarding_baselines_preview").assertExists()
        composeTestRule.onNodeWithTag("onboarding_explore_demo_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("today_screen").assertExists()
        assertTrue(viewModel.userProfile.value.hasCompletedOnboarding)
        assertEquals(com.example.data.model.BiologicalSex.FEMALE, viewModel.userProfile.value.biologicalSex)
        assertEquals(com.example.data.model.PrimaryGoal.BUILD_FITNESS, viewModel.userProfile.value.primaryGoal)
    }

    @Test
    fun `test universal info bottom sheet opens and drills down to metric chart`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        kotlinx.coroutines.runBlocking {
            viewModel.repository.deleteAllData()
            viewModel.repository.seedInitialHistoricalData()
            viewModel.updateProfile(viewModel.userProfile.value.copy(hasCompletedOnboarding = true))
        }

        composeTestRule.setContent {
            VerveApp(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        // Tap (i) icon on Today's Readiness Rings card -> opens MetricInfoBottomSheet
        composeTestRule.onNodeWithTag("info_button_today_recovery").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("metric_info_bottom_sheet").assertExists()
        composeTestRule.onNodeWithTag("sheet_open_chart_button").performClick()
        composeTestRule.waitForIdle()

        // Navigates straight into 1D/3D/7D/30D chart drill-down screen
        composeTestRule.onNodeWithTag("metric_detail_screen").assertExists()
        composeTestRule.onNodeWithTag("metric_detail_chart_card").assertExists()
        composeTestRule.onNodeWithTag("metric_summary_stats_card").assertExists()
    }

    @Test
    fun `test dual-mode live activity tracker toggles between compact and expanded splits`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        com.example.service.WorkoutTrackerController.stopAndReset()

        composeTestRule.setContent {
            ActivityTrackerScreen(
                viewModel = viewModel,
                onNavigateBack = {},
                onWorkoutSaved = {}
            )
        }
        composeTestRule.waitForIdle()

        // Start an indoor HIIT session so no runtime location permission dialog is triggered
        composeTestRule.onNodeWithTag("activity_chip_hiit").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("start_activity_button").performClick()
        composeTestRule.waitForIdle()

        // Default Compact Mode renders stopwatch, glowing HR zone ring, pace, and distance
        composeTestRule.onNodeWithTag("live_mode_compact").assertExists()
        composeTestRule.onNodeWithTag("workout_timer_text").assertExists()
        composeTestRule.onNodeWithTag("hr_zone_glow_ring").assertExists()
        composeTestRule.onNodeWithTag("live_pace_value").assertExists()
        composeTestRule.onNodeWithTag("live_distance_value").assertExists()

        // Switch to Expanded Mode -> verifies 8-metric dashboard & Live Kilometer Splits table
        composeTestRule.onNodeWithTag("mode_toggle_expanded").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("live_mode_expanded").assertExists()
        composeTestRule.onNodeWithTag("expanded_telemetry_grid").assertExists()
        composeTestRule.onNodeWithTag("live_splits_table").assertExists()

        com.example.service.WorkoutTrackerController.stopAndReset()
    }

    @Test
    fun `test workout tracker controller computes km splits elevation and comparison`() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = com.example.data.repository.HealthRepository(context)

        // Verify WorkoutSplitsSerializer round-trip
        val sampleSplits = listOf(
            com.example.data.model.KilometerSplit(1, 312L, 5.20, 152, 8.5),
            com.example.data.model.KilometerSplit(2, 294L, 4.90, 161, 14.0)
        )
        val encoded = com.example.data.model.WorkoutSplitsSerializer.encode(sampleSplits)
        val decoded = com.example.data.model.WorkoutSplitsSerializer.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals(294L, decoded[1].splitDurationSeconds)

        // Verify 30-day historical comparison math
        val now = Instant.now()
        val currentRun = com.example.data.model.WorkoutSession(
            id = "cur_run",
            title = "Morning 5K",
            exerciseType = "Running",
            startTime = now.minusSeconds(1560),
            endTime = now,
            durationMinutes = 26,
            avgHeartRate = 158,
            maxHeartRate = 176,
            caloriesBurned = 390,
            distanceKm = 5.20,
            avgPaceMinPerKm = 5.00,
            strainScore = 11.4,
            trimp = 68.0,
            zoneDistribution = com.example.data.model.HeartRateZoneDistribution(0, 2, 6, 10, 7, 1),
            elevationGainMeters = 42.0,
            splits = sampleSplits
        )
        val peers = listOf(
            currentRun.copy(
                id = "peer_1",
                startTime = now.minusSeconds(86400 * 3),
                endTime = now.minusSeconds(86400 * 3 - 1260),
                distanceKm = 4.00,
                avgPaceMinPerKm = 5.25, // 5:15 /km -> current is 15s/km faster
                avgHeartRate = 154
            ),
            currentRun.copy(
                id = "peer_2",
                startTime = now.minusSeconds(86400 * 7),
                endTime = now.minusSeconds(86400 * 7 - 1260),
                distanceKm = 4.00,
                avgPaceMinPerKm = 5.25,
                avgHeartRate = 156
            )
        )
        val comparison = repo.computeHistoricalComparison(currentRun, peers)
        assertEquals(2, comparison.comparableSessionCount)
        assertEquals(1.20, comparison.distanceDeltaKm ?: 0.0, 0.01)
        assertEquals(-15, comparison.paceDeltaSecondsPerKm)
        assertTrue(comparison.headlineSummary.contains("1.20 km farther"))
        assertTrue(comparison.headlineSummary.contains("15s/km faster"))

        // Verify Android Location GPS distance + elevation + split trigger
        val controller = com.example.service.WorkoutTrackerController
        controller.stopAndReset()
        controller.startWorkout(
            kind = com.example.service.ActivityKind.RUNNING,
            useGps = true,
            weightKg = 72.0,
            restingHeartRate = 55,
            maxHeartRate = 188
        )

        val locStart = android.location.Location("gps").apply {
            latitude = 37.4220
            longitude = -122.0841
            altitude = 10.0
            accuracy = 4.0f
            time = System.currentTimeMillis()
        }
        controller.onLocationUpdate(locStart)

        // Feed ~105m steps across 11 updates (>1100m total, with gradual 2m climbs per step)
        var lat = 37.4220
        var alt = 10.0
        var ts = locStart.time
        for (step in 1..11) {
            lat += 0.00095 // ~105.5 m northward
            alt += 2.0
            ts += 30_000L
            val nextLoc = android.location.Location("gps").apply {
                latitude = lat
                longitude = -122.0841
                altitude = alt
                accuracy = 4.0f
                speed = 3.5f
                time = ts
            }
            controller.onLocationUpdate(nextLoc)
        }
        val tracked = controller.stopAndReset()
        assertTrue("GPS should accumulate > 1000m", tracked.distanceMeters >= 1000.0)
        assertTrue("Elevation gain should accumulate > 0m", tracked.elevationGainMeters > 0.0)
        assertTrue("Crossing 1000m should emit at least 1 kilometer split", tracked.kmSplits.isNotEmpty())
        assertEquals(1, tracked.kmSplits.first().splitIndex)
    }

    @Test
    fun `test post workout summary screen renders splits fastest lap hr zones and comparison`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        val splits = listOf(
            com.example.data.model.KilometerSplit(1, 315L, 5.25, 151, 6.0),
            com.example.data.model.KilometerSplit(2, 288L, 4.80, 163, 12.0),
            com.example.data.model.KilometerSplit(3, 305L, 5.08, 168, 9.0)
        )
        val now = Instant.now()
        kotlinx.coroutines.runBlocking {
            viewModel.repository.deleteAllData()
            viewModel.repository.seedInitialHistoricalData()
            val (saved, _) = viewModel.repository.saveTrackedActivity(
                title = "Tempo River Run",
                exerciseTypeLabel = "Running",
                exerciseTypeCode = androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
                startTime = now.minusSeconds(960),
                endTime = now,
                durationSeconds = 960L,
                distanceKm = 3.15,
                activeCalories = 290,
                avgSpeedMps = 3.28,
                elevationGainMeters = 27.0,
                splits = splits
            )
            var ready = false
            viewModel.openSavedWorkoutSummary(saved) { ready = true }
            val deadline = System.currentTimeMillis() + 3000L
            while (!ready && System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(50L)
            }
        }

        composeTestRule.setContent {
            com.example.ui.screens.PostWorkoutSummaryScreen(
                viewModel = viewModel,
                onDone = {},
                onAskAiCoach = {}
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("post_workout_summary_screen").assertExists()
        composeTestRule.onNodeWithTag("post_workout_header_card").assertExists()
        composeTestRule.onNodeWithTag("post_workout_hc_sync_badge").assertExists()
        composeTestRule.onNodeWithTag("post_workout_splits_card").assertExists()
        composeTestRule.onNodeWithTag("fastest_lap_badge").assertExists()
        composeTestRule.onNodeWithTag("post_workout_summary_list")
            .performScrollToNode(hasTestTag("post_workout_hr_zones_card"))
        composeTestRule.onNodeWithTag("post_workout_hr_zones_card").assertExists()
        composeTestRule.onNodeWithTag("post_workout_summary_list")
            .performScrollToNode(hasTestTag("post_workout_comparison_card"))
        composeTestRule.onNodeWithTag("post_workout_comparison_card").assertExists()
        composeTestRule.onNodeWithTag("comparison_headline_text").assertExists()
    }

    @Test
    fun `test customizable today dashboard tiles, tap-to-drill-down, info sheet, and edit focus persistence`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        kotlinx.coroutines.runBlocking {
            viewModel.repository.deleteAllData()
            viewModel.repository.seedInitialHistoricalData()
            viewModel.updateProfile(viewModel.userProfile.value.copy(hasCompletedOnboarding = true))
            viewModel.resetDashboardDefaults()
        }

        composeTestRule.setContent {
            VerveApp(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        // Top bar controls + default Small & Large tiles
        composeTestRule.onNodeWithTag("edit_focus_button").assertExists()
        composeTestRule.onNodeWithTag("refresh_button").assertExists()
        composeTestRule.onNodeWithTag("settings_button").assertExists()
        composeTestRule.onNodeWithTag("live_status_badge").assertExists()

        composeTestRule.onNodeWithTag("today_screen")
            .performScrollToNode(hasTestTag("today_tile_steps"))
        composeTestRule.onNodeWithTag("today_tile_steps").assertExists()
        composeTestRule.onNodeWithTag("today_tile_cal_burned").assertExists()

        // Tap (i) icon on Steps small tile -> opens MetricInfoBottomSheet
        composeTestRule.onNodeWithTag("info_button_tile_steps").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("metric_info_bottom_sheet").assertExists()
        composeTestRule.onNodeWithTag("sheet_open_chart_button").performClick()
        composeTestRule.waitForIdle()

        // Navigates straight into Steps 1D/3D/7D/30D drill-down screen and back
        composeTestRule.onNodeWithTag("metric_detail_screen").assertExists()
        composeTestRule.onNodeWithTag("metric_detail_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_screen").assertExists()

        // Tap Edit Pencil -> opens Edit Focus modal sheet
        composeTestRule.onNodeWithTag("edit_focus_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_focus_sheet").assertExists()

        // Toggle Expanded View
        composeTestRule.onNodeWithTag("density_toggle_expanded").performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            com.example.data.model.DashboardViewDensity.EXPANDED,
            viewModel.dashboardConfig.value.viewDensity
        )

        // Remove Steps from Active Focus and add HRV Vitals from Add Tiles library
        composeTestRule.onNodeWithTag("edit_focus_list")
            .performScrollToNode(hasTestTag("remove_tile_steps"))
        composeTestRule.onNodeWithTag("remove_tile_steps").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_focus_list")
            .performScrollToNode(hasTestTag("add_tile_vitals_hrv"))
        composeTestRule.onNodeWithTag("add_tile_vitals_hrv").performClick()
        composeTestRule.waitForIdle()

        // Close Edit Focus modal
        composeTestRule.onNodeWithTag("edit_focus_done_button").performClick()
        composeTestRule.waitForIdle()

        // Verify persisted preferences and updated Today grid
        val reloaded = viewModel.repository.loadDashboardConfig()
        assertEquals(com.example.data.model.DashboardViewDensity.EXPANDED, reloaded.viewDensity)
        assertTrue(com.example.data.model.DashboardTileId.STEPS !in reloaded.activeTiles)
        assertTrue(com.example.data.model.DashboardTileId.VITALS_HRV in reloaded.activeTiles)

        composeTestRule.onNodeWithTag("today_screen")
            .performScrollToNode(hasTestTag("today_tile_vitals_hrv"))
        composeTestRule.onNodeWithTag("today_tile_vitals_hrv").assertExists()
        composeTestRule.onNodeWithTag("today_tile_steps").assertDoesNotExist()
    }

    @Test
    fun `test WorkManager periodic schedule, AAR notification, live sync status badge, and prefilled workout review confirm or discard`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()

        // 1. Verify WorkManager 30-min PeriodicWorkRequest & AAR Notification channel + PendingIntent
        val periodicReq = com.example.worker.HealthSyncScheduler.buildPeriodicRequest()
        assertTrue(periodicReq.workSpec.isPeriodic)
        assertEquals(30L * 60_000L, periodicReq.workSpec.intervalDuration)

        val t0 = Instant.ofEpochMilli(System.currentTimeMillis() - 1_200_000L)
        val candidate = com.example.data.model.DetectedActivityCandidate(
            id = "aar_${t0.epochSecond}",
            title = "Afternoon Walk",
            exerciseType = "Walking",
            exerciseTypeCode = androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
            startTime = t0,
            endTime = t0.plusSeconds(900),
            durationSeconds = 900L,
            totalSteps = 1800L,
            avgCadenceSpm = 120.0,
            distanceKm = 1.37,
            avgHeartRate = 118,
            maxHeartRate = 126,
            caloriesBurned = 72,
            avgPaceMinPerKm = 10.95,
            strainScore = 4.2,
            trimp = 18.5,
            zoneDistribution = com.example.data.model.HeartRateZoneDistribution(0, 10, 5, 0, 0, 0)
        )
        val serializedCandidate = com.example.data.model.DetectedActivitySerializer.encode(candidate)
        assertEquals(candidate, com.example.data.model.DetectedActivitySerializer.decode(serializedCandidate))
        com.example.service.AarNotificationHelper.ensureChannel(context)
        val nm = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        assertTrue(nm.getNotificationChannel(com.example.service.AarNotificationHelper.CHANNEL_ID) != null)
        // Robolectric grants manifest permissions or skips cleanly; calling notifyDetectedActivity must not throw
        com.example.service.AarNotificationHelper.notifyDetectedActivity(context, candidate)

        // 2. Seed DB, set sync timestamp 2 minutes ago, trigger pending AAR candidate, and launch VerveApp
        val viewModel = VerveViewModel(context)
        kotlinx.coroutines.runBlocking {
            viewModel.repository.deleteAllData()
            viewModel.repository.seedInitialHistoricalData()
            viewModel.updateProfile(viewModel.userProfile.value.copy(hasCompletedOnboarding = true))
            val syncDeadline = System.currentTimeMillis() + 3000L
            while (viewModel.isSyncing.value && System.currentTimeMillis() < syncDeadline) {
                kotlinx.coroutines.delay(40L)
            }
            viewModel.repository.recordSyncTimestamp(System.currentTimeMillis() - 125_000L)
            viewModel.triggerPreviewDetectedActivity(candidate, postNotification = false)
        }

        composeTestRule.setContent {
            VerveApp(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        // Verify live sync indicator badge in Today header shows "Synced 2m ago"
        composeTestRule.onNodeWithTag("header_sync_status_text").assertExists()
        composeTestRule.onNodeWithTag("header_sync_status_text").assertTextEquals("Synced 2m ago")

        // Verify AAR notification banner displays exact message and opens pre-filled Post-Workout Summary
        composeTestRule.onNodeWithTag("pending_aar_banner").assertExists()
        composeTestRule.onNodeWithText("We noticed a 15-minute walk! Tap to review and save.").assertExists()
        composeTestRule.onNodeWithTag("pending_aar_review_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 3000L) {
            composeTestRule.onAllNodesWithTag("post_workout_summary_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Pre-filled editable review screen renders
        composeTestRule.onNodeWithTag("post_workout_summary_screen").assertExists()
        composeTestRule.onNodeWithTag("aar_review_edit_card").assertExists()
        composeTestRule.onNodeWithTag("aar_edit_title_input").performTextReplacement("Brisk River Walk")
        composeTestRule.waitForIdle()

        // Confirm & Save persists to Room, clears pending banner, and deduplicates overlapping HC copy
        composeTestRule.onNodeWithTag("aar_confirm_save_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 3000L) {
            viewModel.pendingDetectedActivity.value == null
        }
        composeTestRule.waitForIdle()

        kotlinx.coroutines.runBlocking {
            val todayWorkouts = viewModel.repository.database.workoutDao().getWorkoutsForDateSync(java.time.LocalDate.now())
            assertTrue("Confirmed AAR workout must be saved in Room", todayWorkouts.any { it.title == "Brisk River Walk" })

            // Insert overlapping HC duplicate and verify deduplicateWorkoutsForDate removes the duplicate
            val hcDup = com.example.data.local.WorkoutEntity.fromDomain(
                candidate.toWorkoutSession().copy(
                    id = "hc_dup_${t0.epochSecond}",
                    startTime = t0.plusSeconds(15),
                    endTime = t0.plusSeconds(910)
                ),
                java.time.LocalDate.now()
            )
            viewModel.repository.database.workoutDao().insertWorkouts(listOf(hcDup))
            val removedCount = viewModel.repository.deduplicateWorkoutsForDate(java.time.LocalDate.now())
            assertEquals(1, removedCount)
            val afterDedup = viewModel.repository.database.workoutDao().getWorkoutsForDateSync(java.time.LocalDate.now())
            assertTrue(afterDedup.none { it.id == hcDup.id })
            assertTrue(afterDedup.any { it.title == "Brisk River Walk" })
        }

        // Verify Discard flow clears pending candidate cleanly
        val candidate2 = candidate.copy(
            id = "aar_${t0.minusSeconds(3600).epochSecond}",
            startTime = t0.minusSeconds(3600),
            endTime = t0.minusSeconds(2700),
            title = "Evening Walk"
        )
        viewModel.triggerPreviewDetectedActivity(candidate2, postNotification = false)
        composeTestRule.waitForIdle()
        var reviewReady = false
        viewModel.openDetectedActivityReview(candidate2.id) { reviewReady = true }
        kotlinx.coroutines.runBlocking {
            val deadline = System.currentTimeMillis() + 2000L
            while (!reviewReady && System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(40L)
            }
            var discarded = false
            viewModel.discardAutoDetectedWorkout { discarded = true }
            val deadline2 = System.currentTimeMillis() + 2000L
            while (!discarded && System.currentTimeMillis() < deadline2) {
                kotlinx.coroutines.delay(40L)
            }
            assertEquals(null, viewModel.pendingDetectedActivity.value)
        }
    }
}
