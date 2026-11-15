package com.example

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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

        // 2. Click Strain chip on TodayScreen -> navigates to StrainDetailScreen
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

        // 5. Scroll and click Overnight HRV card -> navigates to RecoveryDetailScreen
        composeTestRule.onNodeWithTag("today_screen").performScrollToNode(hasTestTag("metric_card_overnight_hrv"))
        composeTestRule.onNodeWithTag("metric_card_overnight_hrv").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recovery_detail_screen").assertExists()
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.waitForIdle()

        // 6. Scroll and click all remaining metric cards -> verify zero crashes
        val metricCardDestinations = listOf(
            "metric_card_resting_hr" to "recovery_detail_screen",
            "metric_card_sleep_duration" to "sleep_detail_screen",
            "metric_card_respiratory_rate" to "recovery_detail_screen",
            "metric_card_daily_steps" to "strain_detail_screen",
            "metric_card_distance" to "strain_detail_screen",
            "metric_card_calories_burned" to "strain_detail_screen",
            "metric_card_cardio_load" to "strain_detail_screen",
            "metric_card_blood_oxygen" to "recovery_detail_screen"
        )
        for ((cardTag, destTag) in metricCardDestinations) {
            composeTestRule.onNodeWithTag("today_screen").performScrollToNode(hasTestTag(cardTag))
            composeTestRule.onNodeWithTag(cardTag).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(destTag).assertExists()
            composeTestRule.onNodeWithContentDescription("Back").performClick()
            composeTestRule.waitForIdle()
        }

        // 7. Click Bottom Navigation items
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

        // 8. Click Settings button -> navigates to SettingsScreen
        composeTestRule.onNodeWithTag("settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertExists()
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_screen").assertExists()

        // 9. Verify primary action buttons on TodayScreen are present and clickable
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
        composeTestRule.onNodeWithTag("sleep_window_pill").assertExists()
        composeTestRule.onNodeWithTag("hr_dip_pill").assertExists()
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
    fun `test bevel command center cards render on Today and ACWR gauge renders on Strain`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = VerveViewModel(context)
        kotlinx.coroutines.runBlocking {
            viewModel.repository.deleteAllData()
            viewModel.repository.seedInitialHistoricalData()
        }

        composeTestRule.setContent {
            VerveApp(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("today_screen")
            .performScrollToNode(hasTestTag("energy_bank_card"))
        composeTestRule.onNodeWithTag("energy_bank_card").assertExists()

        composeTestRule.onNodeWithTag("today_screen")
            .performScrollToNode(hasTestTag("health_monitor_card"))
        composeTestRule.onNodeWithTag("health_monitor_card").assertExists()

        composeTestRule.onNodeWithTag("today_screen")
            .performScrollToNode(hasTestTag("stress_movement_card"))
        composeTestRule.onNodeWithTag("stress_movement_card").assertExists()

        composeTestRule.onNodeWithTag("today_screen")
            .performScrollToNode(hasTestTag("optional_health_modules_card"))
        composeTestRule.onNodeWithTag("optional_health_modules_card").assertExists()

        // Switch to Strain tab and verify ACWR Training Status Gauge renders
        composeTestRule.onNodeWithTag("nav_item_strain").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("strain_detail_screen")
            .performScrollToNode(hasTestTag("training_status_gauge_card"))
        composeTestRule.onNodeWithTag("training_status_gauge_card").assertExists()
    }
}
