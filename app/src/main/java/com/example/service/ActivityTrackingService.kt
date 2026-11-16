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
import com.example.data.engine.StrainEngine
import com.example.data.model.BiologicalSex
import com.example.data.model.HeartRateZoneDistribution
import com.example.data.model.KilometerSplit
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
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

enum class ActivityKind(
    val label: String,
    val exerciseTypeCode: Int,
    val metValue: Double,
    val isOutdoorDefault: Boolean,
    val maxRealisticSpeedMps: Double
) {
    RUNNING("Running", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, 9.8, true, 8.5),
    WALKING("Walking", ExerciseSessionRecord.EXERCISE_TYPE_WALKING, 3.8, true, 3.5),
    CYCLING("Cycling", ExerciseSessionRecord.EXERCISE_TYPE_BIKING, 7.5, true, 22.0),
    HIIT("HIIT / Cardio", ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING, 8.5, false, 8.5),
    STRENGTH("Strength Training", ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, 6.0, false, 6.0)
}

data class ActiveWorkoutState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val activityKind: ActivityKind = ActivityKind.RUNNING,
    val startTime: Instant? = null,
    val elapsedSeconds: Long = 0L,
    val distanceMeters: Double = 0.0,
    val currentSpeedMps: Double = 0.0,
    val rollingSpeedMps: Double = 0.0,
    val elevationGainMeters: Double = 0.0,
    val lastAccuracyMeters: Float? = null,
    val gpsPointsCount: Int = 0,
    val isGpsEnabled: Boolean = false,
    val userWeightKg: Double = 72.0,
    val restingHeartRate: Int = 58,
    val maxHeartRate: Int = 188,
    val biologicalSex: BiologicalSex = BiologicalSex.MALE,
    val currentHeartRateBpm: Int = 0,
    val isLiveSensorHeartRate: Boolean = false,
    val zoneRestSeconds: Int = 0,
    val zone1Seconds: Int = 0,
    val zone2Seconds: Int = 0,
    val zone3Seconds: Int = 0,
    val zone4Seconds: Int = 0,
    val zone5Seconds: Int = 0,
    val liveTrimp: Double = 0.0,
    val liveStrainScore: Double = 0.0,
    val kmSplits: List<KilometerSplit> = emptyList()
) {
    companion object {
        const val WARMUP_MIN_SECONDS = 10L
        const val WARMUP_MIN_METERS = 10.0
    }

    val distanceKm: Double
        get() = distanceMeters / 1000.0

    /**
     * Warmup / initialization gate: suppress erratic GPS pace jumps until
     * both >= 10 seconds elapsed AND >= 10 meters accumulated.
     */
    val isPaceStable: Boolean
        get() = elapsedSeconds >= WARMUP_MIN_SECONDS && distanceMeters >= WARMUP_MIN_METERS

    val avgSpeedMps: Double
        get() = if (elapsedSeconds > 0 && distanceMeters > 0) distanceMeters / elapsedSeconds else 0.0

    /**
     * Rolling time-weighted average pace once warmup thresholds are met; null during warmup (--:-- /km).
     */
    val avgPaceMinPerKm: Double?
        get() {
            if (!isPaceStable || distanceKm <= 0.005) return null
            if (rollingSpeedMps >= 0.4) {
                return (1000.0 / rollingSpeedMps) / 60.0
            }
            return (elapsedSeconds / 60.0) / distanceKm
        }

    /**
     * Smoothed live pace once warmup thresholds are met; null during warmup (--:-- /km).
     */
    val paceMinPerKm: Double?
        get() {
            if (!isPaceStable) return null
            val effectiveSpeed = when {
                currentSpeedMps >= 0.4 -> currentSpeedMps
                rollingSpeedMps >= 0.4 -> rollingSpeedMps
                else -> avgSpeedMps
            }
            return if (effectiveSpeed >= 0.4) (1000.0 / effectiveSpeed) / 60.0 else null
        }

    val currentSpeedKmh: Double
        get() = when {
            !isPaceStable -> 0.0
            currentSpeedMps > 0.1 -> currentSpeedMps * 3.6
            rollingSpeedMps > 0.1 -> rollingSpeedMps * 3.6
            avgSpeedMps > 0.1 -> avgSpeedMps * 3.6
            else -> 0.0
        }

    val currentHrZone: Int
        get() {
            val hr = currentHeartRateBpm
            val safeMax = maxHeartRate.coerceIn(120, 215)
            val pct = hr.toDouble() / safeMax
            return when {
                pct >= 0.90 -> 5
                pct >= 0.80 -> 4
                pct >= 0.70 -> 3
                pct >= 0.60 -> 2
                else -> 1
            }
        }

    val currentHrZoneLabel: String
        get() = when (currentHrZone) {
            1 -> "Z1 • ACTIVE RECOVERY"
            2 -> "Z2 • AEROBIC"
            3 -> "Z3 • TEMPO"
            4 -> "Z4 • THRESHOLD"
            else -> "Z5 • PEAK"
        }

    val zoneDistributionMinutes: HeartRateZoneDistribution
        get() = HeartRateZoneDistribution(
            restMinutes = zoneRestSeconds / 60,
            zone1Minutes = zone1Seconds / 60,
            zone2Minutes = zone2Seconds / 60,
            zone3Minutes = zone3Seconds / 60,
            zone4Minutes = zone4Seconds / 60,
            zone5Minutes = zone5Seconds / 60
        )

    val estimatedActiveCalories: Int
        get() {
            val effectiveSpeedMps = if (isPaceStable && rollingSpeedMps > 0.5) rollingSpeedMps else avgSpeedMps
            val metAdjusted = if (isGpsEnabled && effectiveSpeedMps > 0.5 && activityKind == ActivityKind.RUNNING) {
                (effectiveSpeedMps * 3.6).coerceIn(5.0, 18.0)
            } else {
                activityKind.metValue
            }
            val hours = elapsedSeconds / 3600.0
            return (metAdjusted * userWeightKg * hours).toInt()
        }
}

private data class PaceWindowSample(
    val elapsedSeconds: Long,
    val distanceMeters: Double,
    val speedMps: Double
)

object WorkoutTrackerController {
    private const val ROLLING_WINDOW_SECONDS = 25L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private var lastLocation: Location? = null
    private var lastLocationTimeMs: Long = 0L
    private var anchorAltitudeMeters: Double? = null

    private val paceWindow = ArrayDeque<PaceWindowSample>()
    private var lastSensorHrTimestampMs: Long = 0L

    // Live kilometer split accumulators
    private var nextSplitTargetMeters: Double = 1000.0
    private var splitStartElapsedSeconds: Long = 0L
    private var splitStartElevationMeters: Double = 0.0
    private var splitHrSum: Long = 0L
    private var splitHrCount: Long = 0L

    private val _state = MutableStateFlow(ActiveWorkoutState())
    val state: StateFlow<ActiveWorkoutState> = _state.asStateFlow()

    fun selectActivityKind(kind: ActivityKind) {
        if (!_state.value.isActive) {
            _state.value = _state.value.copy(activityKind = kind)
        }
    }

    fun startWorkout(
        kind: ActivityKind,
        useGps: Boolean,
        weightKg: Double,
        restingHeartRate: Int = 58,
        maxHeartRate: Int = 188,
        biologicalSex: BiologicalSex = BiologicalSex.MALE
    ) {
        resetInternalTrackers()
        val safeRhr = restingHeartRate.coerceIn(40, 100)
        val safeMax = maxHeartRate.coerceIn(130, 215)
        val initialHr = estimatePhysiologicalHr(kind, 0.0, safeRhr, safeMax, elapsedSec = 0L)

        _state.value = ActiveWorkoutState(
            isActive = true,
            isPaused = false,
            activityKind = kind,
            startTime = Instant.now(),
            elapsedSeconds = 0L,
            distanceMeters = 0.0,
            currentSpeedMps = 0.0,
            rollingSpeedMps = 0.0,
            elevationGainMeters = 0.0,
            lastAccuracyMeters = null,
            gpsPointsCount = 0,
            isGpsEnabled = useGps,
            userWeightKg = weightKg,
            restingHeartRate = safeRhr,
            maxHeartRate = safeMax,
            biologicalSex = biologicalSex,
            currentHeartRateBpm = initialHr,
            isLiveSensorHeartRate = false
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
            anchorAltitudeMeters = null
            _state.value = current.copy(isPaused = true, currentSpeedMps = 0.0)
        } else {
            _state.value = current.copy(isPaused = false)
        }
    }

    /**
     * Accepts real-time HR samples (e.g., from Health Connect wearable sync or BLE monitor).
     */
    fun onLiveHeartRateSample(bpm: Int) {
        val current = _state.value
        if (!current.isActive || bpm !in 40..220) return
        lastSensorHrTimestampMs = System.currentTimeMillis()
        _state.value = current.copy(
            currentHeartRateBpm = bpm.coerceIn(40, current.maxHeartRate),
            isLiveSensorHeartRate = true
        )
    }

    fun onLocationUpdate(location: Location) {
        val current = _state.value
        if (!current.isActive || current.isPaused || !current.isGpsEnabled) return
        if (location.hasAccuracy() && location.accuracy > 35f) return

        val nowMs = if (location.time > 0L) location.time else System.currentTimeMillis()
        val prev = lastLocation
        var addedMeters = 0.0
        var derivedSpeedMps = 0.0
        var addedElevation = 0.0

        if (prev == null) {
            lastLocation = location
            lastLocationTimeMs = nowMs
            if (location.hasAltitude()) {
                anchorAltitudeMeters = location.altitude
            }
        } else {
            val delta = prev.distanceTo(location).toDouble()
            // Accumulate once displacement >= 1.0m to filter static GPS drift
            if (delta in 1.0..180.0) {
                val dtSec = ((nowMs - lastLocationTimeMs) / 1000.0).coerceAtLeast(0.5)
                val rawDerivedSpeed = delta / dtSec
                if (rawDerivedSpeed <= current.activityKind.maxRealisticSpeedMps * 1.25) {
                    addedMeters = delta
                    derivedSpeedMps = rawDerivedSpeed
                    lastLocation = location
                    lastLocationTimeMs = nowMs

                    if (location.hasAltitude()) {
                        val baseAlt = anchorAltitudeMeters
                        if (baseAlt == null) {
                            anchorAltitudeMeters = location.altitude
                        } else {
                            val altDelta = location.altitude - baseAlt
                            if (altDelta in 0.8..25.0) {
                                addedElevation = altDelta
                                anchorAltitudeMeters = location.altitude
                            } else if (altDelta < -0.8 && altDelta > -25.0) {
                                // Track descent baseline so next climb starts from lower elevation
                                anchorAltitudeMeters = location.altitude
                            }
                        }
                    }
                }
            } else if (delta > 180.0) {
                // Reset anchor after large GPS jump without adding teleport distance
                lastLocation = location
                lastLocationTimeMs = nowMs
                if (location.hasAltitude()) anchorAltitudeMeters = location.altitude
            }
        }

        val newDistanceMeters = current.distanceMeters + addedMeters
        val newElevation = current.elevationGainMeters + addedElevation

        // Warmup filter: ignore GPS speed spikes until >= 10s elapsed AND >= 10m accumulated
        val warmupPassed = current.elapsedSeconds >= ActiveWorkoutState.WARMUP_MIN_SECONDS &&
            newDistanceMeters >= ActiveWorkoutState.WARMUP_MIN_METERS

        val smoothedSpeed: Double
        val rollingAvgSpeed: Double

        if (!warmupPassed) {
            smoothedSpeed = 0.0
            rollingAvgSpeed = 0.0
        } else {
            val rawCandidate = when {
                location.hasSpeed() && location.speed in 0.35f..(current.activityKind.maxRealisticSpeedMps.toFloat() * 1.2f) ->
                    location.speed.toDouble()
                derivedSpeedMps in 0.35..(current.activityKind.maxRealisticSpeedMps * 1.2) ->
                    derivedSpeedMps
                else -> current.currentSpeedMps
            }

            // Exponential moving average (EMA) prevents erratic instantaneous GPS spikes
            smoothedSpeed = if (current.currentSpeedMps > 0.3) {
                (current.currentSpeedMps * 0.65) + (rawCandidate * 0.35)
            } else {
                rawCandidate
            }

            rollingAvgSpeed = updateRollingPaceWindow(
                elapsedSec = current.elapsedSeconds,
                cumulativeDistMeters = newDistanceMeters,
                instSpeedMps = smoothedSpeed
            )
        }

        // Check completed full-kilometer split boundary (1.0 km, 2.0 km, ...)
        val updatedSplits = processCompletedSplits(
            newDistanceMeters = newDistanceMeters,
            prevDistanceMeters = current.distanceMeters,
            elapsedSeconds = current.elapsedSeconds,
            newElevationMeters = newElevation,
            existingSplits = current.kmSplits,
            fallbackHr = current.currentHeartRateBpm
        )

        _state.value = current.copy(
            distanceMeters = newDistanceMeters,
            currentSpeedMps = smoothedSpeed.coerceIn(0.0, current.activityKind.maxRealisticSpeedMps),
            rollingSpeedMps = rollingAvgSpeed.coerceIn(0.0, current.activityKind.maxRealisticSpeedMps),
            elevationGainMeters = newElevation,
            lastAccuracyMeters = if (location.hasAccuracy()) location.accuracy else current.lastAccuracyMeters,
            gpsPointsCount = current.gpsPointsCount + 1,
            kmSplits = updatedSplits
        )
    }

    private fun updateRollingPaceWindow(
        elapsedSec: Long,
        cumulativeDistMeters: Double,
        instSpeedMps: Double
    ): Double {
        paceWindow.addLast(PaceWindowSample(elapsedSec, cumulativeDistMeters, instSpeedMps))
        val cutoff = elapsedSec - ROLLING_WINDOW_SECONDS
        while (paceWindow.size > 2 && paceWindow.first().elapsedSeconds < cutoff) {
            paceWindow.removeFirst()
        }

        val first = paceWindow.firstOrNull() ?: return instSpeedMps
        val last = paceWindow.last()
        val windowDt = (last.elapsedSeconds - first.elapsedSeconds).toDouble()
        val windowDist = (last.distanceMeters - first.distanceMeters).coerceAtLeast(0.0)

        return if (windowDt >= 6.0 && windowDist >= 5.0) {
            // Distance-over-time across recent window weighted with cumulative speed stability
            val windowVelocity = windowDist / windowDt
            val sessionVelocity = if (elapsedSec > 0) cumulativeDistMeters / elapsedSec else windowVelocity
            (windowVelocity * 0.70) + (sessionVelocity * 0.30)
        } else {
            paceWindow.map { it.speedMps }.average()
        }
    }

    private fun processCompletedSplits(
        newDistanceMeters: Double,
        prevDistanceMeters: Double,
        elapsedSeconds: Long,
        newElevationMeters: Double,
        existingSplits: List<KilometerSplit>,
        fallbackHr: Int
    ): List<KilometerSplit> {
        if (newDistanceMeters < nextSplitTargetMeters) return existingSplits

        val mutable = existingSplits.toMutableList()
        var workingDistPrev = prevDistanceMeters
        while (newDistanceMeters >= nextSplitTargetMeters) {
            val splitNumber = (nextSplitTargetMeters / 1000.0).roundToInt().coerceAtLeast(1)
            val totalDeltaDist = (newDistanceMeters - workingDistPrev).coerceAtLeast(0.1)
            val overshootRatio = ((newDistanceMeters - nextSplitTargetMeters) / totalDeltaDist).coerceIn(0.0, 0.9)
            val estimatedCrossingSec = (elapsedSeconds - overshootRatio * 2.0).roundToInt().toLong().coerceAtLeast(splitStartElapsedSeconds + 30L)
            val splitDurationSec = (estimatedCrossingSec - splitStartElapsedSeconds).coerceAtLeast(60L)
            val splitPace = splitDurationSec / 60.0
            val splitAvgHr = if (splitHrCount > 0) (splitHrSum / splitHrCount).toInt() else fallbackHr
            val splitElev = (newElevationMeters - splitStartElevationMeters).coerceAtLeast(0.0)

            mutable.add(
                KilometerSplit(
                    splitIndex = splitNumber,
                    splitDurationSeconds = splitDurationSec,
                    paceMinPerKm = splitPace,
                    avgHeartRate = splitAvgHr,
                    elevationGainMeters = (splitElev * 10.0).roundToInt() / 10.0
                )
            )

            splitStartElapsedSeconds = estimatedCrossingSec
            splitStartElevationMeters = newElevationMeters
            splitHrSum = 0L
            splitHrCount = 0L
            workingDistPrev = nextSplitTargetMeters
            nextSplitTargetMeters += 1000.0
        }
        return mutable
    }

    fun stopAndReset(): ActiveWorkoutState {
        val finalSnapshot = _state.value
        timerJob?.cancel()
        timerJob = null
        resetInternalTrackers()
        _state.value = ActiveWorkoutState(activityKind = finalSnapshot.activityKind)
        return finalSnapshot
    }

    private fun resetInternalTrackers() {
        lastLocation = null
        lastLocationTimeMs = 0L
        anchorAltitudeMeters = null
        paceWindow.clear()
        lastSensorHrTimestampMs = 0L
        nextSplitTargetMeters = 1000.0
        splitStartElapsedSeconds = 0L
        splitStartElevationMeters = 0.0
        splitHrSum = 0L
        splitHrCount = 0L
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val current = _state.value
                if (current.isActive && !current.isPaused) {
                    val nextElapsed = current.elapsedSeconds + 1L
                    val hasRecentSensorHr = (System.currentTimeMillis() - lastSensorHrTimestampMs) <= 30_000L && current.isLiveSensorHeartRate
                    val activeBpm = if (hasRecentSensorHr) {
                        current.currentHeartRateBpm
                    } else {
                        estimatePhysiologicalHr(
                            kind = current.activityKind,
                            speedMps = if (current.isPaceStable) max(current.currentSpeedMps, current.rollingSpeedMps) else 0.0,
                            rhr = current.restingHeartRate,
                            maxHr = current.maxHeartRate,
                            elapsedSec = nextElapsed
                        )
                    }

                    splitHrSum += activeBpm
                    splitHrCount++

                    // Accumulate zone seconds and live Banister TRIMP
                    val safeMax = current.maxHeartRate.coerceIn(120, 215)
                    val safeRhr = current.restingHeartRate.coerceIn(38, 100)
                    val hrReserve = max(20, safeMax - safeRhr).toDouble()
                    val fractionHrr = ((activeBpm - safeRhr) / hrReserve).coerceIn(0.0, 1.0)
                    val k = when (current.biologicalSex) {
                        BiologicalSex.MALE -> 1.92
                        BiologicalSex.FEMALE -> 1.67
                        BiologicalSex.OTHER -> 1.80
                    }
                    val trimpTick = if (fractionHrr >= 0.25) {
                        (1.0 / 60.0) * fractionHrr * 0.64 * exp(k * fractionHrr)
                    } else {
                        0.0
                    }
                    val newTrimp = current.liveTrimp + trimpTick
                    val newStrain = ((21.0 * (1.0 - exp(-newTrimp / 90.0))) * 10.0).roundToInt() / 10.0

                    val pctMax = activeBpm.toDouble() / safeMax
                    var zRest = current.zoneRestSeconds
                    var z1 = current.zone1Seconds
                    var z2 = current.zone2Seconds
                    var z3 = current.zone3Seconds
                    var z4 = current.zone4Seconds
                    var z5 = current.zone5Seconds
                    when {
                        pctMax >= 0.90 -> z5++
                        pctMax >= 0.80 -> z4++
                        pctMax >= 0.70 -> z3++
                        pctMax >= 0.60 -> z2++
                        pctMax >= 0.50 -> z1++
                        else -> zRest++
                    }

                    _state.value = current.copy(
                        elapsedSeconds = nextElapsed,
                        currentHeartRateBpm = activeBpm,
                        isLiveSensorHeartRate = hasRecentSensorHr,
                        zoneRestSeconds = zRest,
                        zone1Seconds = z1,
                        zone2Seconds = z2,
                        zone3Seconds = z3,
                        zone4Seconds = z4,
                        zone5Seconds = z5,
                        liveTrimp = newTrimp,
                        liveStrainScore = newStrain.coerceIn(0.0, 21.0)
                    )
                }
            }
        }
    }

    private fun estimatePhysiologicalHr(
        kind: ActivityKind,
        speedMps: Double,
        rhr: Int,
        maxHr: Int,
        elapsedSec: Long
    ): Int {
        val warmupRamp = (elapsedSec / 90.0).coerceIn(0.15, 1.0)
        val baseFraction = when (kind) {
            ActivityKind.RUNNING -> when {
                speedMps >= 3.6 -> 0.82
                speedMps >= 2.7 -> 0.73
                speedMps >= 1.8 -> 0.64
                else -> 0.58
            }
            ActivityKind.WALKING -> when {
                speedMps >= 1.7 -> 0.48
                speedMps >= 1.1 -> 0.40
                else -> 0.34
            }
            ActivityKind.CYCLING -> when {
                speedMps >= 7.0 -> 0.76
                speedMps >= 4.5 -> 0.64
                else -> 0.54
            }
            ActivityKind.HIIT -> 0.75
            ActivityKind.STRENGTH -> 0.56
        }
        val effectiveFrac = baseFraction * warmupRamp + 0.15 * (1.0 - warmupRamp)
        return (rhr + (maxHr - rhr) * effectiveFrac).roundToInt().coerceIn(rhr + 12, maxHr)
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
            .setContentText("$timeText • $distText • ${snapshot.currentHeartRateBpm} bpm")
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
                description = "Displays live workout time, heart rate, and distance while tracking activities"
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
