package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.MetricType
import com.example.service.AarNotificationHelper
import com.example.ui.VerveViewModel
import com.example.ui.navigation.Screen
import com.example.ui.screens.ActivityTrackerScreen
import com.example.ui.screens.AiCoachScreen
import com.example.ui.screens.HealthDataInspectorScreen
import com.example.ui.screens.MetricDetailScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PostWorkoutSummaryScreen
import com.example.ui.screens.RecoveryDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepDetailScreen
import com.example.ui.screens.StrainDetailScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.VerveTheme
import com.example.worker.HealthSyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingReviewActivityIdFlow = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        HealthSyncScheduler.schedulePeriodicSync(this)
        handleNotificationIntent(intent)
        setContent {
            VerveTheme {
                val pendingId by pendingReviewActivityIdFlow.collectAsState()
                VerveApp(
                    initialDetectedActivityId = pendingId,
                    onConsumedDetectedActivity = { pendingReviewActivityIdFlow.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val candidateId = intent?.getStringExtra(AarNotificationHelper.EXTRA_DETECTED_ACTIVITY_ID)
        if (!candidateId.isNullOrBlank()) {
            pendingReviewActivityIdFlow.value = candidateId
        }
    }
}

@Composable
fun VerveApp(
    viewModel: VerveViewModel = viewModel(),
    initialDetectedActivityId: String? = null,
    onConsumedDetectedActivity: () -> Unit = {}
) {
    val userProfile by viewModel.userProfile.collectAsState()
    var currentScreen by remember {
        mutableStateOf<Screen>(
            if (userProfile.hasCompletedOnboarding) Screen.Today else Screen.Onboarding
        )
    }
    var previousScreen by remember { mutableStateOf<Screen>(Screen.Today) }
    var coachInitialPrompt by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialDetectedActivityId) {
        if (!initialDetectedActivityId.isNullOrBlank()) {
            viewModel.openDetectedActivityReview(initialDetectedActivityId) { id ->
                previousScreen = Screen.Today
                currentScreen = Screen.PostWorkoutSummary(id)
                onConsumedDetectedActivity()
            }
        }
    }

    val openMetricDetail: (MetricType) -> Unit = { metricType ->
        if (currentScreen !is Screen.MetricDetail) {
            previousScreen = currentScreen
        }
        currentScreen = Screen.MetricDetail(metricType)
    }

    // Refresh Health Connect permissions and sync whenever returning from system settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var skipInitialResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (skipInitialResume) {
                    skipInitialResume = false
                } else {
                    viewModel.checkPermissions()
                    viewModel.refreshData()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Back handling for sub-screens
    if (currentScreen != Screen.Today && currentScreen != Screen.Onboarding) {
        BackHandler {
            currentScreen = when (currentScreen) {
                is Screen.MetricDetail -> previousScreen
                is Screen.PostWorkoutSummary -> Screen.Strain
                Screen.HealthInspector -> Screen.Settings
                else -> Screen.Today
            }
        }
    } else if (currentScreen == Screen.Onboarding && userProfile.hasCompletedOnboarding) {
        BackHandler {
            currentScreen = previousScreen
        }
    }

    val showBottomBar = currentScreen in Screen.bottomNavItems || currentScreen == Screen.Trends

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = DarkSurface,
                    tonalElevation = 8.dp
                ) {
                    Screen.bottomNavItems.forEach { screen ->
                        val selected = currentScreen == screen
                        val itemColor = when (screen) {
                            Screen.Recovery -> RecoveryGreen
                            Screen.Strain -> StrainOrange
                            Screen.Sleep -> SleepCyan
                            else -> MaterialTheme.colorScheme.primary
                        }

                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (screen == Screen.Coach) {
                                    coachInitialPrompt = null
                                }
                                currentScreen = screen
                            },
                            icon = {
                                Icon(
                                    imageVector = screen.icon,
                                    contentDescription = screen.title
                                )
                            },
                            label = {
                                Text(
                                    text = screen.title,
                                    fontSize = 11.sp
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = itemColor,
                                selectedTextColor = itemColor,
                                indicatorColor = itemColor.copy(alpha = 0.15f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_item_${screen.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)

        when (val screen = currentScreen) {
            Screen.Today -> TodayScreen(
                viewModel = viewModel,
                onNavigate = { destination ->
                    previousScreen = Screen.Today
                    currentScreen = destination
                },
                onOpenMetricDetail = openMetricDetail,
                modifier = contentModifier
            )

            Screen.Recovery -> RecoveryDetailScreen(
                viewModel = viewModel,
                onNavigateBack = { currentScreen = Screen.Today },
                onOpenAiCoach = { prompt ->
                    coachInitialPrompt = prompt
                    currentScreen = Screen.Coach
                },
                onOpenMetricDetail = openMetricDetail,
                modifier = contentModifier
            )

            Screen.Strain -> StrainDetailScreen(
                viewModel = viewModel,
                onNavigateBack = { currentScreen = Screen.Today },
                onOpenAiCoach = { prompt ->
                    coachInitialPrompt = prompt
                    currentScreen = Screen.Coach
                },
                onStartActivity = {
                    previousScreen = Screen.Strain
                    currentScreen = Screen.TrackActivity
                },
                onOpenMetricDetail = openMetricDetail,
                onOpenWorkoutSummary = { workout ->
                    viewModel.openSavedWorkoutSummary(workout) {
                        previousScreen = Screen.Strain
                        currentScreen = Screen.PostWorkoutSummary(workout.id)
                    }
                },
                modifier = contentModifier
            )

            Screen.Sleep -> SleepDetailScreen(
                viewModel = viewModel,
                onNavigateBack = { currentScreen = Screen.Today },
                onOpenAiCoach = { prompt ->
                    coachInitialPrompt = prompt
                    currentScreen = Screen.Coach
                },
                onOpenMetricDetail = openMetricDetail,
                modifier = contentModifier
            )

            Screen.Coach -> AiCoachScreen(
                viewModel = viewModel,
                initialPrompt = coachInitialPrompt,
                onNavigateBack = { currentScreen = Screen.Today },
                modifier = contentModifier
            )

            Screen.Trends -> TrendsScreen(
                viewModel = viewModel,
                modifier = contentModifier
            )

            Screen.Settings -> SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { currentScreen = Screen.Today },
                onOpenOnboarding = {
                    previousScreen = Screen.Settings
                    currentScreen = Screen.Onboarding
                },
                onOpenHealthInspector = {
                    previousScreen = Screen.Settings
                    currentScreen = Screen.HealthInspector
                },
                modifier = contentModifier
            )

            Screen.Onboarding -> OnboardingScreen(
                viewModel = viewModel,
                onCompleteOnboarding = {
                    currentScreen = if (previousScreen == Screen.Settings) Screen.Settings else Screen.Today
                },
                modifier = contentModifier
            )

            Screen.TrackActivity -> ActivityTrackerScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    currentScreen = if (previousScreen == Screen.Strain) Screen.Strain else Screen.Today
                },
                onWorkoutSaved = { workoutId ->
                    currentScreen = Screen.PostWorkoutSummary(workoutId)
                },
                modifier = contentModifier
            )

            Screen.HealthInspector -> HealthDataInspectorScreen(
                viewModel = viewModel,
                onNavigateBack = { currentScreen = Screen.Settings },
                modifier = contentModifier
            )

            is Screen.MetricDetail -> MetricDetailScreen(
                metricType = screen.metricType,
                viewModel = viewModel,
                onNavigateBack = { currentScreen = previousScreen },
                modifier = contentModifier
            )

            is Screen.PostWorkoutSummary -> PostWorkoutSummaryScreen(
                viewModel = viewModel,
                onDone = { currentScreen = Screen.Strain },
                onAskAiCoach = { prompt ->
                    coachInitialPrompt = prompt
                    currentScreen = Screen.Coach
                },
                modifier = contentModifier
            )
        }
    }
}
