package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.health.connect.client.records.ExerciseSessionRecord
import com.example.MainActivity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.Locale

enum class ActivityKind(
    val label: String,
    val exerciseTypeCode: Int,
    val metValue: Double,
    val isOutdoorDefault: Boolean
) {
    RUNNING("Running", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, 9.8, true),
    WALKING("Walking", ExerciseSessionRecord.EXERCISE_TYPE_WALKING, 3.8, true),
    CYCLING("Cycling", ExerciseSessionRecord.EXERCISE_TYPE_BIKING, 7.5, true),
    HIIT("HIIT / Cardio", ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING, 8.5, false),
    STRENGTH("Strength Training", ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, 6.0, false)
}

data class ActiveWorkoutState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val activityKind: ActivityKind = ActivityKind.RUNNING,
    val startTime: Instant? = null,
    val elapsedSeconds: Long = 0L,
    val distanceMeters: Double = 0.0,
    val currentSpeedMps: Double = 0.0,
    val lastAccuracyMeters: Float? = null,
    val gpsPointsCount: Int = 0,
    val isGpsEnabled: Boolean = false,
    val userWeightKg: Double = 72.0
) {
    val distanceKm: Double
        get() = distanceMeters / 1000.0

    val avgSpeedMps: Double
        get() = if (elapsedSeconds > 0 && distanceMeters > 0) distanceMeters / elapsedSeconds else 0.0

    val avgPaceMinPerKm: Double?
        get() = if (distanceMeters >= 5.0 && elapsedSeconds >= 2) (elapsedSeconds / 60.0) / distanceKm else null

    val paceMinPerKm: Double?
        get() = when {
            currentSpeedMps >= 0.35 -> (1000.0 / currentSpeedMps) / 60.0
            else -> avgPaceMinPerKm
        }

    val currentSpeedKmh: Double
        get() = when {
            currentSpeedMps > 0.1 -> currentSpeedMps * 3.6
            avgSpeedMps > 0.1 -> avgSpeedMps * 3.6
            else -> 0.0
        }

    val estimatedActiveCalories: Int
        get() {
            val effectiveSpeedMps = if (currentSpeedMps > 0.5) currentSpeedMps else avgSpeedMps
            val metAdjusted = if (isGpsEnabled && effectiveSpeedMps > 0.5 && activityKind == ActivityKind.RUNNING) {
                (effectiveSpeedMps * 3.6).coerceIn(5.0, 18.0)
            } else {
                activityKind.metValue
            }
            val hours = elapsedSeconds / 3600.0
            return (metAdjusted * userWeightKg * hours).toInt()
        }
}

object WorkoutTrackerController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private var lastLocation: Location? = null
    private var lastLocationTimeMs: Long = 0L

    private val _state = MutableStateFlow(ActiveWorkoutState())
    val state: StateFlow<ActiveWorkoutState> = _state.asStateFlow()

    fun selectActivityKind(kind: ActivityKind) {
        if (!_state.value.isActive) {
            _state.value = _state.value.copy(activityKind = kind)
        }
    }

    fun startWorkout(kind: ActivityKind, useGps: Boolean, weightKg: Double) {
        lastLocation = null
        lastLocationTimeMs = 0L
        _state.value = ActiveWorkoutState(
            isActive = true,
            isPaused = false,
            activityKind = kind,
            startTime = Instant.now(),
            elapsedSeconds = 0L,
            distanceMeters = 0.0,
            currentSpeedMps = 0.0,
            lastAccuracyMeters = null,
            gpsPointsCount = 0,
            isGpsEnabled = useGps,
            userWeightKg = weightKg
        )
        startTimerLoop()
    }

    fun togglePause() {
        val current = _state.value
        if (!current.isActive) return
        val nextPaused = !current.isPaused
        if (nextPaused) {
            lastLocation = null
            lastLocationTimeMs = 0L
            _state.value = current.copy(isPaused = true, currentSpeedMps = 0.0)
        } else {
            _state.value = current.copy(isPaused = false)
        }
    }

    fun onLocationUpdate(location: Location) {
        val current = _state.value
        if (!current.isActive || current.isPaused || !current.isGpsEnabled) return
        if (location.hasAccuracy() && location.accuracy > 50f) return

        val nowMs = if (location.time > 0L) location.time else System.currentTimeMillis()
        val prev = lastLocation
        var addedMeters = 0.0
        var derivedSpeedMps = 0.0

        if (prev == null) {
            lastLocation = location
            lastLocationTimeMs = nowMs
        } else {
            val delta = prev.distanceTo(location).toDouble()
            // Accumulate once user moves >= 0.8m (do NOT discard sub-threshold moves by overwriting prev)
            if (delta in 0.8..200.0) {
                addedMeters = delta
                val dtSec = ((nowMs - lastLocationTimeMs) / 1000.0).coerceAtLeast(0.5)
                derivedSpeedMps = delta / dtSec
                lastLocation = location
                lastLocationTimeMs = nowMs
            } else if (delta > 200.0) {
                // Reset anchor after large jump without adding teleport distance
                lastLocation = location
                lastLocationTimeMs = nowMs
            }
        }

        val resolvedSpeed = when {
            location.hasSpeed() && location.speed > 0.25f -> location.speed.toDouble()
            derivedSpeedMps > 0.25 -> derivedSpeedMps
            else -> current.currentSpeedMps
        }

        _state.value = current.copy(
            distanceMeters = current.distanceMeters + addedMeters,
            currentSpeedMps = resolvedSpeed.coerceIn(0.0, 25.0),
            lastAccuracyMeters = if (location.hasAccuracy()) location.accuracy else current.lastAccuracyMeters,
            gpsPointsCount = current.gpsPointsCount + 1
        )
    }

    fun stopAndReset(): ActiveWorkoutState {
        val finalSnapshot = _state.value
        timerJob?.cancel()
        timerJob = null
        lastLocation = null
        lastLocationTimeMs = 0L
        _state.value = ActiveWorkoutState(activityKind = finalSnapshot.activityKind)
        return finalSnapshot
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val current = _state.value
                if (current.isActive && !current.isPaused) {
                    _state.value = current.copy(elapsedSeconds = current.elapsedSeconds + 1L)
                }
            }
        }
    }
}

class ActivityTrackingService : Service() {

    private var fusedLocationClient: FusedLocationProviderClient? = null
    private var locationCallback: LocationCallback? = null
    private var notificationUpdateJob: Job? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopLocationUpdates()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val hasLocationPerm = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasLocationPerm) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification(WorkoutTrackerController.state.value))
        startLocationUpdates()
        observeNotificationUpdates()

        return START_STICKY
    }

    private fun startLocationUpdates() {
        val client = fusedLocationClient ?: return
        val hasPerm = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .setMinUpdateDistanceMeters(0f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (loc in result.locations) {
                    WorkoutTrackerController.onLocationUpdate(loc)
                }
            }
        }
        locationCallback = callback
        try {
            client.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    WorkoutTrackerController.onLocationUpdate(loc)
                }
            }
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            // Permission revoked mid-run
        }
    }

    private fun stopLocationUpdates() {
        notificationUpdateJob?.cancel()
        notificationUpdateJob = null
        val callback = locationCallback
        if (callback != null) {
            fusedLocationClient?.removeLocationUpdates(callback)
        }
        locationCallback = null
    }

    private fun observeNotificationUpdates() {
        notificationUpdateJob?.cancel()
        notificationUpdateJob = serviceScope.launch {
            WorkoutTrackerController.state.collect { snapshot ->
                if (snapshot.isActive) {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, buildNotification(snapshot))
                }
            }
        }
    }

    private fun buildNotification(snapshot: ActiveWorkoutState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mins = snapshot.elapsedSeconds / 60
        val secs = snapshot.elapsedSeconds % 60
        val timeText = String.format(Locale.US, "%02d:%02d", mins, secs)
        val distText = String.format(Locale.US, "%.2f km", snapshot.distanceKm)
        val status = if (snapshot.isPaused) "Paused" else "Active"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("${snapshot.activityKind.label} ($status)")
            .setContentText("$timeText • $distText • ${snapshot.estimatedActiveCalories} kcal")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Workout Tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Displays live workout time and distance while tracking activities"
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        stopLocationUpdates()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.START_WORKOUT"
        const val ACTION_STOP = "com.example.action.STOP_WORKOUT"
        private const val CHANNEL_ID = "verve_workout_tracking"
        private const val NOTIFICATION_ID = 4102

        fun start(context: Context) {
            val intent = Intent(context, ActivityTrackingService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ActivityTrackingService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (e: Exception) {
                // Service may not be running
            }
        }
    }
}
