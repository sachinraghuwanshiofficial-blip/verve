# Verve — Athletic Recovery, Strain, Sleep & AI Performance Companion

Verve is a native Android biometric analytics and workout tracking application built with **Kotlin**, **Jetpack Compose**, and **Material Design 3**. Designed with a high-density dark telemetry interface inspired by **WHOOP** and **Bevel**, Verve ingests wearable and smartphone sensor data from **Android Health Connect** (Fitbit, Google Fit, and compatible trackers) alongside live GPS/Fused Location telemetry and **Gemini AI** coaching to guide daily training readiness, sleep optimization, and cardiovascular load management.

---

## App Screenshots

### Core Daily Intelligence
| Today Focus Dashboard | Recovery & Health Monitor | Cardio, Strain & ACWR | Sleep Architecture |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/today_dashboard.png" alt="Today Focus Dashboard" width="220"/> | <img src="docs/screenshots/recovery_analysis.png" alt="Recovery Analysis" width="220"/> | <img src="docs/screenshots/strain_cardio.png" alt="Cardio and Strain" width="220"/> | <img src="docs/screenshots/sleep_architecture.png" alt="Sleep Architecture" width="220"/> |

### Live Tracking, Post-Workout Analytics, Drill-Downs & AI Coach
| Live Activity Tracker | Post-Workout Summary | Multi-Timeframe Drill-Down | Verve AI Coach |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/live_workout_tracker.png" alt="Live Activity Tracker" width="220"/> | <img src="docs/screenshots/post_workout_summary.png" alt="Post-Workout Summary" width="220"/> | <img src="docs/screenshots/metric_drilldown.png" alt="Interactive Metric Drill-Down" width="220"/> | <img src="docs/screenshots/ai_coach.png" alt="Verve AI Coach" width="220"/> |

---

## Key Features

### 1. Customizable "Today" Focus Dashboard (`TodayScreen`, `EditFocusSheet`)
- **Modular Tile Grid:** Mixes full-width **Hero/Large Tiles** (Daily Readiness Rings, Energy Bank Trajectory, Sleep Architecture, Cardio Load Ring, Stress vs. Movement) with half-width **Compact Tiles** (Steps, Calories Burned, Distance, Zone Minutes, Active Recovery/Vitals).
- **Edit Focus Customization Modal:** Tap the edit icon in the Today top bar to toggle **Standard View** vs. **Expanded View** density, add (`+`) or remove (`-`) focus tiles, drag/reorder active tiles, or reset defaults with persistent local state.
- **Live Sync Status & Quick Actions:** Top bar displays live sync freshness (e.g., `Synced 2m ago`), manual refresh trigger, Settings, and quick access to the raw Health Connect Data Inspector and biometric quick-logging.
- **Auto-Detected Activity Review Banner:** Surfaces newly detected walks or runs directly at the top of Today for one-tap review, editing, and saving.

### 2. Autonomic Recovery & Health Monitor (`RecoveryDetailScreen`, `RecoveryEngine`)
- **Daily Recovery Score (`0–99%`):** Weighted physiological readiness index categorized into **Green (Primed)**, **Yellow (Baseline)**, and **Red (Restorative)** states based on overnight **ln-rMSSD HRV**, **Resting Heart Rate (RHR)** vs. 30-day rolling baseline, **Sleep Performance**, and **Respiratory Rate**.
- **Health Monitor (`X/4 In Range`):** Tracks HRV, Resting HR, Respiratory Rate, and Blood Oxygen (SpO2) against personal 30-day norms with 7-day micro-sparklines and an **Available Sensors** toggle to filter missing hardware metrics cleanly.
- **Energy Bank & Stress vs. Movement:** Intraday Energy Bank battery curve overlaying workout expenditure and recovery periods alongside a 24-hour Stress vs. Movement breakdown.

### 3. Cardio Strain, HR Zones & ACWR Balance (`StrainDetailScreen`, `StrainEngine`)
- **0–21 Banister TRIMP Strain Scale:** Logarithmic daily cardiovascular strain gauge paired with a recovery-adjusted **Target Strain Range**.
- **Personalized Heart Rate Zones (Zones 1–5):** Uses the **Tanaka formula** (`208 - 0.7 * age`) from onboarding rather than generic defaults.
- **Data Integrity Guards:** Caps inter-sample `dt` at `<= 5 minutes` so sparse background Health Connect gaps never inflate Zone 5 or NEAT strain, and filters isolated non-workout optical spikes (`> 185 bpm` outside an active `ExerciseSessionRecord`).
- **ACWR & NEAT Breakdown:** Computes **7-day Acute** vs. **28-day Chronic Cardio Load** (Acute:Chronic Workload Ratio) and separates **Workout Strain** from daily **NEAT Strain**.

### 4. Sleep Architecture & Continuity Analytics (`SleepDetailScreen`, `SleepEngine`)
- **Cross-Source Overlap Deduplication:** Sweep-line interval merging with source prioritization (`Fitbit` > `Google Fit`) eliminates double-counted overlapping `SleepSessionRecord` windows across synced wearables.
- **Nap vs. Main Sleep Separation:** Daytime naps (`< 3 hours`) credit toward reducing **7-Day Sleep Debt** without overwriting the primary overnight Sleep Architecture view.
- **Full Hypnogram & Overnight HR Dip:** Visualizes every `SleepSessionRecord.Stage` interval (`AWAKE`, `LIGHT`, `DEEP`, `REM`) alongside sleeping HR trajectory and nocturnal **HR Dip (%)**.
- **Continuity & Fragmentation Metrics:** Computes **Sleep Latency**, **WASO (Wake After Sleep Onset)**, full interruptions (`> 5 min`), brief wake-ups (`<= 5 min`), **Sleep Efficiency (%)**, and **7-Day Sleep Consistency**.

### 5. Dual-Mode Live Activity Tracker (`ActivityTrackerScreen`, `ActivityTrackingService`)
- **Foreground GPS + Indoor Modes:** Supports **Running**, **Walking**, and **Cycling** via `FusedLocationProviderClient` inside an Android foreground service (`ActivityTrackingService`) with persistent live notification, plus an indoor MET fallback when GPS is disabled.
- **Compact vs. Expanded Telemetry:**
  - *Compact View:* Large stopwatch (`MM:SS` / `HH:MM:SS`), live Heart Rate Zone ring (Zones 1–5), stabilized **Current Pace (`min/km`)**, distance (`km`), and thumb-friendly **Pause / Resume / Finish & Save / Discard** controls.
  - *Expanded Splits View:* Full telemetry grid (Distance, Live Pace, Avg Pace, Speed `km/h`, Elevation Gain, Active Calories, Live TRIMP/Strain) and a live **Kilometer Splits Table** appended automatically at every `1.0 km` boundary.
- **Warmup & Pace Smoothing Algorithm:** Filters erratic initial GPS jitter for the first **10 seconds and 10 meters**, then applies exponential moving average (EMA) + rolling window velocity weighting for smooth, realistic pacing.
- **Health Connect Write-Back:** Saves completed workouts locally in Room and writes `ExerciseSessionRecord`, `DistanceRecord`, and `ActiveCaloriesBurnedRecord` back to Health Connect when permissions are granted.

### 6. Post-Workout Summary (`PostWorkoutSummaryScreen`)
- Displays session hero metrics (**Distance**, **Duration**, **Active Calories**, **TRIMP / Strain**), **Kilometer Splits** with automatic **Fastest Lap** highlighting, **5-Zone Heart Rate Distribution**, and a **30-Day Same-Activity Historical Comparison**.
- Includes one-tap **Ask AI Coach** deep-linking directly with workout context.

### 7. Automatic Activity Recognition (AAR) & Background Sync (`HealthSyncWorker`, `ActivityRecognitionEngine`)
- **Periodic WorkManager Polling:** `HealthSyncWorker` runs every **30 minutes** (with `READ_HEALTH_DATA_IN_BACKGROUND`) to ingest new `ExerciseSessionRecord`, `StepsRecord`, `SleepSessionRecord`, and biometric records written by Fitbit, Google Fit, or wearables.
- **Heuristic Walk/Run Detection:** Evaluates continuous cadence (`> 110 steps/min` for `> 3 minutes`) paired with elevated heart rate to detect untracked walks/runs, fire an actionable push notification (`AarNotificationHelper`), and open a pre-filled editable **Post-Workout Review** screen to confirm or discard.
- **Cross-Source Deduplication:** Prevents duplicate workouts across live-tracked (`verve_`), auto-detected (`aar_`), and imported Health Connect (`hc_`) sessions.

### 8. Interactive Multi-Timeframe Drill-Downs & `(i)` Info Sheets (`MetricDetailScreen`, `MetricInfoBottomSheet`)
- Tap any Today tile or biometric card to open interactive **1D / 3D / 7D / 30D** charts with touch scrubbing, shaded personal 30-day baseline bands, period summary stats (`Avg / Min / Max / Trend`), and contextual guidance.
- Every major metric card includes a `(i)` info button opening a plain-English sports-science explanation sheet.

### 9. Biometric AI Performance Coach (`AiCoachScreen`, `GeminiCoachService`)
- Context-aware conversational coach grounded in today's Recovery, HRV delta vs. 30-day baseline, RHR, Sleep Debt, Respiratory Rate, SpO2, and Strain targets.
- Integrates **Gemini 2.5 Flash** (`gemini-2.5-flash`) when `GEMINI_API_KEY` is configured via `BuildConfig`, with an intelligent on-device sports-science fallback when offline or unconfigured.

### 10. Personalized Onboarding & Raw Health Inspector (`OnboardingScreen`, `HealthDataInspectorScreen`)
- **3-Step Onboarding:** Captures age, biological sex, height/weight (metric or imperial), and primary goal (`Build Fitness`, `Daily Wellness`, `Improve Sleep`, `Fat Loss & Tone`) to compute personalized **Tanaka Max HR**, **Mifflin-St Jeor BMR**, active calorie targets, and sleep need, then requests Health Connect permissions.
- **Health Data Inspector:** Transparently inspects raw aggregated Health Connect records, source packages, and payload breakdowns directly inside the app.

---

## Tech Stack & Architecture

- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3, Compose Navigation
- **Architecture:** MVVM + Pure Domain Analytics Engines (`RecoveryEngine`, `StrainEngine`, `SleepEngine`, `ActivityRecognitionEngine`, `HealthConnectAnalyticsEngine`)
- **Local Persistence:** Room (`2.7.0`) + KSP, SharedPreferences for dashboard tile layout and user profile
- **Health & Sensors:** Android Health Connect SDK (`1.1.0`), Google Play Services Location (`FusedLocationProviderClient`), Foreground Location Service
- **Background Execution:** AndroidX WorkManager (`2.10.0`)
- **Networking & AI:** OkHttp, Retrofit, Moshi, Gemini REST API (`gemini-2.5-flash`) via Secrets Gradle Plugin
- **Testing:** JUnit 4, Kotlinx Coroutines Test, Robolectric (`4.16.1`), Compose UI Test (`androidx.compose.ui:ui-test-junit4`)

### Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt
├── data/
│   ├── ai/                 # GeminiCoachService (Gemini 2.5 Flash + offline coach fallback)
│   ├── engine/             # RecoveryEngine, StrainEngine, SleepEngine, ActivityRecognitionEngine, HealthConnectAnalyticsEngine
│   ├── healthconnect/      # HealthConnectManager (read/write records, aggregate metrics, permissions)
│   ├── local/              # Room database, DAOs, Entities, TypeConverters
│   ├── model/              # Domain models, metric catalog, dashboard config, AAR candidates
│   └── repository/         # HealthRepository (sync orchestration, deduplication, persistence)
├── service/                # ActivityTrackingService (GPS/MET tracker) & AarNotificationHelper
├── ui/
│   ├── VerveViewModel.kt   # StateFlows, live tracker actions, AAR review, Edit Focus mutations
│   ├── components/         # RingsIndicator, SleepHypnogram, BaselineBandChart, ZoneBarChart, EditFocusSheet, TodayDashboardTiles
│   ├── navigation/         # Screen routes & bottom navigation items
│   ├── screens/            # Today, Recovery, Strain, Sleep, AI Coach, Live Tracker, Post-Workout, Metric Detail, Onboarding, Settings, Inspector
│   └── theme/              # Bevel/WHOOP-inspired dark ColorScheme, Typography, Shapes
└── worker/                 # HealthSyncWorker & HealthSyncScheduler (30-min periodic polling)
```

---

## Setup, Configuration & Testing

### 1. API Key Configuration (Optional AI Cloud Mode)
Verve uses the Secrets Gradle Plugin configured with `.env` / `.env.example`.
- Add `GEMINI_API_KEY` via the **Secrets panel in AI Studio** (or a local `.env` file, never committed to source control).
- If no API key is provided, Verve AI Coach automatically uses its on-device biometric sports-science engine.

### 2. Health Connect Permissions
On Android 14+ (and Android 13 via Health Connect app), grant read/write permissions for Heart Rate, HRV, Resting Heart Rate, Sleep, Respiratory Rate, SpO2, Steps, Distance, Exercise Sessions, Active/Total Calories, and Background Health Data Read during onboarding or in Settings.

### 3. Build & Unit Tests
```bash
# Assemble debug APK
gradle :app:assembleDebug

# Run unit & Robolectric tests (including engine, repository, AAR, and Compose UI tests)
gradle :app:testDebugUnitTest
```
