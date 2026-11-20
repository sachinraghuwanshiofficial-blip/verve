package com.example.data.healthconnect

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import com.example.data.engine.OptionalBiometricsSnapshot
import com.example.data.model.SleepHeartRatePoint
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale

class HealthConnectManager(private val context: Context) {

    val readPermissions = setOf(
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(RespiratoryRateRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
    )

    val writePermissions = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(DistanceRecord::class),
        HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class)
    )

    val backgroundReadPermission: String = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND

    val permissions = readPermissions + writePermissions

    fun isBackgroundReadSupported(): Boolean {
        val client = getClient() ?: return false
        return try {
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        } catch (e: Throwable) {
            false
        }
    }

    suspend fun isBackgroundReadGranted(): Boolean {
        val granted = getGrantedPermissions()
        return granted.any { it.endsWith("READ_HEALTH_DATA_IN_BACKGROUND") }
    }

    fun getPermissionsToRequest(): Set<String> {
        return if (isBackgroundReadSupported()) {
            permissions + backgroundReadPermission
        } else {
            permissions
        }
    }

    fun getSdkStatus(): Int {
        return try {
            HealthConnectClient.getSdkStatus(context)
        } catch (e: Throwable) {
            try {
                HealthConnectClient.getSdkStatus(context, "com.google.android.apps.healthdata")
            } catch (e2: Throwable) {
                HealthConnectClient.SDK_UNAVAILABLE
            }
        }
    }

    fun isHealthConnectAvailable(): Boolean {
        return getSdkStatus() == HealthConnectClient.SDK_AVAILABLE
    }

    fun getClient(): HealthConnectClient? {
        return try {
            if (isHealthConnectAvailable()) {
                HealthConnectClient.getOrCreate(context)
            } else {
                null
            }
        } catch (e: Throwable) {
            null
        }
    }

    suspend fun getGrantedPermissions(): Set<String> {
        val client = getClient() ?: return emptySet()
        return try {
            client.permissionController.getGrantedPermissions()
        } catch (e: Throwable) {
            emptySet()
        }
    }

    suspend fun hasAllPermissions(): Boolean {
        val granted = getGrantedPermissions()
        if (granted.isEmpty()) return false
        val targetSuffixes = readPermissions.map { it.substringAfterLast('.') }.toSet()
        val grantedSuffixes = granted.map { it.substringAfterLast('.') }.toSet()
        return targetSuffixes.all { it in grantedSuffixes }
    }

    suspend fun hasAnyPermission(): Boolean {
        val granted = getGrantedPermissions()
        if (granted.isEmpty()) return false
        val targetSuffixes = readPermissions.map { it.substringAfterLast('.') }.toSet()
        val grantedSuffixes = granted.map { it.substringAfterLast('.') }.toSet()
        return targetSuffixes.any { it in grantedSuffixes }
    }

    suspend fun hasWritePermissions(): Boolean {
        val granted = getGrantedPermissions()
        if (granted.isEmpty()) return false
        val writeSuffixes = writePermissions.map { it.substringAfterLast('.') }.toSet()
        val grantedSuffixes = granted.map { it.substringAfterLast('.') }.toSet()
        return writeSuffixes.all { it in grantedSuffixes }
    }

    suspend fun readHeartRateSamples(
        startTime: Instant,
        endTime: Instant,
        activeWorkoutWindows: List<Pair<Instant, Instant>> = emptyList()
    ): List<Pair<Int, Int>> {
        val client = getClient() ?: return emptyList()
        if (startTime.isAfter(endTime)) return emptyList()
        return try {
            val rawSamples = mutableListOf<Pair<Instant, Int>>()
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = HeartRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                        pageToken = pageToken
                    )
                )
                for (record in response.records) {
                    for (sample in record.samples) {
                        val bpm = sample.beatsPerMinute.toInt()
                        if (bpm in 30..220) {
                            rawSamples.add(Pair(sample.time, bpm))
                        }
                    }
                }
                pageToken = response.pageToken
                pages++
            } while (pageToken != null && pages < 12)

            com.example.data.engine.StrainEngine.computeWeightedHrSamples(
                rawSamples = rawSamples,
                activeWorkoutWindows = activeWorkoutWindows
            )
        } catch (e: Throwable) {
            emptyList()
        }
    }

    /**
     * Reads HeartRateRecord within [startTime, endTime] and bins samples into ~10-minute buckets
     * for aligned hypnogram + sleeping HR visualization and overnight HR dip calculations.
     */
    suspend fun readSleepHeartRateCurve(startTime: Instant, endTime: Instant): List<SleepHeartRatePoint> {
        val client = getClient() ?: return emptyList()
        if (startTime.isAfter(endTime)) return emptyList()
        return try {
            val rawSamples = mutableListOf<Pair<Instant, Int>>()
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = HeartRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                        pageToken = pageToken
                    )
                )
                for (record in response.records) {
                    for (sample in record.samples) {
                        val bpm = sample.beatsPerMinute.toInt()
                        if (bpm in 30..180) {
                            rawSamples.add(Pair(sample.time, bpm))
                        }
                    }
                }
                pageToken = response.pageToken
                pages++
            } while (pageToken != null && pages < 10)

            if (rawSamples.isEmpty()) return emptyList()
            rawSamples.sortBy { it.first }

            // Bin into 10-minute intervals for smooth sparkline aligned across [startTime, endTime]
            val bucketMillis = 10 * 60 * 1000L
            val grouped = rawSamples.groupBy { (it.first.toEpochMilli() / bucketMillis) * bucketMillis }
            grouped.entries
                .sortedBy { it.key }
                .map { (bucketTs, points) ->
                    val avgBpm = points.map { it.second }.average().toInt()
                    SleepHeartRatePoint(timestampMillis = bucketTs, bpm = avgBpm)
                }
        } catch (e: Throwable) {
            emptyList()
        }
    }

    suspend fun readNightlyHrv(startTime: Instant, endTime: Instant): Double? {
        val client = getClient() ?: return null
        if (startTime.isAfter(endTime)) return null
        return try {
            val values = mutableListOf<Double>()
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = HeartRateVariabilityRmssdRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                        pageToken = pageToken
                    )
                )
                values.addAll(response.records.map { it.heartRateVariabilityMillis }.filter { it > 0.0 && !it.isNaN() })
                pageToken = response.pageToken
                pages++
            } while (pageToken != null && pages < 5)

            if (values.isNotEmpty()) values.average() else null
        } catch (e: Throwable) {
            null
        }
    }

    suspend fun readRestingHeartRate(startTime: Instant, endTime: Instant): Int? {
        val client = getClient() ?: return null
        if (startTime.isAfter(endTime)) return null
        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = RestingHeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )
            val validRhr = response.records.map { it.beatsPerMinute }.filter { it in 30..130 }
            if (validRhr.isNotEmpty()) {
                return validRhr.average().toInt()
            }

            // Fallback: Estimate resting HR from lowest 5th percentile of HR samples
            val hrSamples = readHeartRateSamples(startTime, endTime)
            if (hrSamples.isNotEmpty()) {
                val sorted = hrSamples.map { it.first }.sorted()
                val percentileIndex = (sorted.size * 0.05).toInt().coerceIn(0, sorted.size - 1)
                val estimatedRhr = sorted[percentileIndex]
                if (estimatedRhr in 35..110) return estimatedRhr
            }
            null
        } catch (e: Throwable) {
            null
        }
    }

    suspend fun readSleepSessions(startTime: Instant, endTime: Instant): List<SleepSessionRecord> {
        val client = getClient() ?: return emptyList()
        if (startTime.isAfter(endTime)) return emptyList()
        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )
            response.records.sortedByDescending { it.endTime }
        } catch (e: Throwable) {
            emptyList()
        }
    }

    suspend fun readSteps(startTime: Instant, endTime: Instant): Long {
        val client = getClient() ?: return 0L
        if (startTime.isAfter(endTime)) return 0L
        return try {
            val aggregateResult = client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )
            val aggregatedSteps = aggregateResult[StepsRecord.COUNT_TOTAL]
            if (aggregatedSteps != null && aggregatedSteps > 0L) {
                return aggregatedSteps
            }

            // Fallback to summing records directly with pagination
            var total = 0L
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = StepsRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                        pageToken = pageToken
                    )
                )
                total += response.records.sumOf { it.count }
                pageToken = response.pageToken
                pages++
            } while (pageToken != null && pages < 10)
            total
        } catch (e: Throwable) {
            0L
        }
    }

    suspend fun readDistanceKm(startTime: Instant, endTime: Instant): Double {
        val client = getClient() ?: return 0.0
        if (startTime.isAfter(endTime)) return 0.0
        return try {
            val aggregateResult = client.aggregate(
                AggregateRequest(
                    metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )
            val aggregatedKm = aggregateResult[DistanceRecord.DISTANCE_TOTAL]?.inKilometers
            if (aggregatedKm != null && aggregatedKm > 0.0 && !aggregatedKm.isNaN()) {
                return aggregatedKm
            }

            var totalKm = 0.0
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = DistanceRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                        pageToken = pageToken
                    )
                )
                totalKm += response.records.sumOf { it.distance.inKilometers }
                pageToken = response.pageToken
                pages++
            } while (pageToken != null && pages < 10)
            totalKm
        } catch (e: Throwable) {
            0.0
        }
    }

    suspend fun readActiveCalories(startTime: Instant, endTime: Instant): Double {
        val client = getClient() ?: return 0.0
        if (startTime.isAfter(endTime)) return 0.0
        return try {
            val aggregateResult = client.aggregate(
                AggregateRequest(
                    metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )
            val aggregated = aggregateResult[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
            if (aggregated != null && aggregated > 0.0) {
                return aggregated
            }

            var total = 0.0
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = ActiveCaloriesBurnedRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                        pageToken = pageToken
                    )
                )
                total += response.records.sumOf { it.energy.inKilocalories }
                pageToken = response.pageToken
                pages++
            } while (pageToken != null && pages < 10)
            total
        } catch (e: Throwable) {
            0.0
        }
    }

    suspend fun readTotalCalories(startTime: Instant, endTime: Instant): Double {
        val client = getClient() ?: return 0.0
        if (startTime.isAfter(endTime)) return 0.0
        return try {
            val aggregateResult = client.aggregate(
                AggregateRequest(
                    metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )
            val aggregated = aggregateResult[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
            if (aggregated != null && aggregated > 0.0) {
                return aggregated
            }

            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = TotalCaloriesBurnedRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )
            response.records.sumOf { it.energy.inKilocalories }
        } catch (e: Throwable) {
            0.0
        }
    }

    suspend fun readWorkouts(startTime: Instant, endTime: Instant): List<ExerciseSessionRecord> {
        val client = getClient() ?: return emptyList()
        if (startTime.isAfter(endTime)) return emptyList()
        return try {
            val all = mutableListOf<ExerciseSessionRecord>()
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = ExerciseSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                        pageToken = pageToken
                    )
                )
                all.addAll(response.records)
                pageToken = response.pageToken
                pages++
            } while (!pageToken.isNullOrEmpty() && pages < 8)
            all
        } catch (e: Throwable) {
            emptyList()
        }
    }

    data class ExternalWorkoutRecord(
        val hcId: String,
        val clientRecordId: String?,
        val sourcePackage: String,
        val title: String?,
        val notes: String?,
        val exerciseType: Int,
        val startTime: Instant,
        val endTime: Instant
    )

    suspend fun readWorkoutRecordsWithMetadata(startTime: Instant, endTime: Instant): List<ExternalWorkoutRecord> {
        return readWorkouts(startTime, endTime).map { rec ->
            ExternalWorkoutRecord(
                hcId = rec.metadata.id,
                clientRecordId = rec.metadata.clientRecordId,
                sourcePackage = rec.metadata.dataOrigin.packageName,
                title = rec.title,
                notes = rec.notes,
                exerciseType = rec.exerciseType,
                startTime = rec.startTime,
                endTime = rec.endTime
            )
        }
    }

    suspend fun readRespiratoryRate(startTime: Instant, endTime: Instant): Double? {
        val client = getClient() ?: return null
        if (startTime.isAfter(endTime)) return null
        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = RespiratoryRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )
            response.records.lastOrNull()?.rate
        } catch (e: Throwable) {
            null
        }
    }

    suspend fun readOxygenSaturation(startTime: Instant, endTime: Instant): Double? {
        val client = getClient() ?: return null
        if (startTime.isAfter(endTime)) return null
        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = OxygenSaturationRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )
            response.records.lastOrNull()?.percentage?.value
        } catch (e: Throwable) {
            null
        }
    }

    /**
     * Reads raw timestamped HeartRateRecord samples {time, beatsPerMinute} for Energy Bank &
     * 15-minute daytime stress/movement classification.
     */
    suspend fun readTimestampedHeartRateSamples(startTime: Instant, endTime: Instant): List<Pair<Instant, Int>> {
        val client = getClient() ?: return emptyList()
        if (startTime.isAfter(endTime)) return emptyList()
        return try {
            val rawSamples = mutableListOf<Pair<Instant, Int>>()
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = HeartRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                        pageToken = pageToken
                    )
                )
                for (record in response.records) {
                    for (sample in record.samples) {
                        val bpm = sample.beatsPerMinute.toInt()
                        if (bpm in 30..220) {
                            rawSamples.add(Pair(sample.time, bpm))
                        }
                    }
                }
                pageToken = response.pageToken
                pages++
            } while (pageToken != null && pages < 12)
            rawSamples.sortedBy { it.first }
        } catch (e: Throwable) {
            emptyList()
        }
    }

    /**
     * Reads step intervals {startTime, endTime, count} to cross-reference movement vs stress blocks.
     */
    suspend fun readTimedSteps(startTime: Instant, endTime: Instant): List<Triple<Instant, Instant, Long>> {
        val client = getClient() ?: return emptyList()
        if (startTime.isAfter(endTime)) return emptyList()
        return try {
            val intervals = mutableListOf<Triple<Instant, Instant, Long>>()
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = StepsRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                        pageToken = pageToken
                    )
                )
                for (rec in response.records) {
                    if (rec.count > 0) {
                        intervals.add(Triple(rec.startTime, rec.endTime, rec.count))
                    }
                }
                pageToken = response.pageToken
                pages++
            } while (pageToken != null && pages < 10)
            intervals
        } catch (e: Throwable) {
            emptyList()
        }
    }

    /**
     * Future-ready optional permissions adapter: safely queries Vo2MaxRecord, SkinTemperatureRecord,
     * WeightRecord, BodyFatRecord, HydrationRecord, and NutritionRecord only when granted,
     * degrading gracefully without crashing on unsupported devices or ungranted permissions.
     */
    suspend fun readOptionalBiometrics(startTime: Instant, endTime: Instant): OptionalBiometricsSnapshot {
        val client = getClient() ?: return OptionalBiometricsSnapshot()
        if (startTime.isAfter(endTime)) return OptionalBiometricsSnapshot()

        val grantedSuffixes = getGrantedPermissions().map { it.substringAfterLast('.') }.toSet()
        val grantedModules = mutableListOf<String>()
        val lookback30d = startTime.minus(30, ChronoUnit.DAYS)

        val vo2Max = if ("READ_VO2_MAX" in grantedSuffixes) {
            grantedModules.add("VO2 Max")
            runCatching {
                client.readRecords(ReadRecordsRequest(Vo2MaxRecord::class, TimeRangeFilter.between(lookback30d, endTime)))
                    .records.lastOrNull()?.vo2MillilitersPerMinuteKilogram
            }.getOrNull()
        } else null

        val skinTempDelta = if ("READ_SKIN_TEMPERATURE" in grantedSuffixes) {
            grantedModules.add("Skin Temp")
            runCatching {
                val rec = client.readRecords(ReadRecordsRequest(SkinTemperatureRecord::class, TimeRangeFilter.between(startTime.minus(24, ChronoUnit.HOURS), endTime)))
                    .records.lastOrNull()
                rec?.deltas?.map { it.delta.inCelsius }?.takeIf { it.isNotEmpty() }?.average()
            }.getOrNull()
        } else null

        val weightKg = if ("READ_WEIGHT" in grantedSuffixes) {
            grantedModules.add("Weight")
            runCatching {
                client.readRecords(ReadRecordsRequest(WeightRecord::class, TimeRangeFilter.between(lookback30d, endTime)))
                    .records.lastOrNull()?.weight?.inKilograms
            }.getOrNull()
        } else null

        val bodyFatPct = if ("READ_BODY_FAT" in grantedSuffixes) {
            grantedModules.add("Body Fat")
            runCatching {
                client.readRecords(ReadRecordsRequest(BodyFatRecord::class, TimeRangeFilter.between(lookback30d, endTime)))
                    .records.lastOrNull()?.percentage?.value
            }.getOrNull()
        } else null

        val hydrationLiters = if ("READ_HYDRATION" in grantedSuffixes) {
            grantedModules.add("Hydration")
            runCatching {
                client.readRecords(ReadRecordsRequest(HydrationRecord::class, TimeRangeFilter.between(startTime, endTime)))
                    .records.sumOf { it.volume.inLiters }
            }.getOrNull()?.takeIf { it > 0.0 }
        } else null

        val nutritionCals = if ("READ_NUTRITION" in grantedSuffixes) {
            grantedModules.add("Nutrition")
            runCatching {
                client.readRecords(ReadRecordsRequest(NutritionRecord::class, TimeRangeFilter.between(startTime, endTime)))
                    .records.sumOf { it.energy?.inKilocalories ?: 0.0 }
            }.getOrNull()?.takeIf { it > 0.0 }
        } else null

        return OptionalBiometricsSnapshot(
            vo2MaxMlKgMin = vo2Max,
            skinTempDeltaC = skinTempDelta,
            weightKg = weightKg,
            bodyFatPercent = bodyFatPct,
            hydrationLiters = hydrationLiters,
            nutritionCalories = nutritionCals,
            grantedModules = grantedModules
        )
    }

    suspend fun writeWorkoutSession(
        clientRecordId: String,
        title: String,
        exerciseTypeInt: Int,
        startTime: Instant,
        endTime: Instant,
        distanceKm: Double,
        activeCaloriesKcal: Double
    ): Boolean {
        val client = getClient() ?: return false
        if (!hasWritePermissions()) return false
        return try {
            val zoneOffset = ZoneId.systemDefault().rules.getOffset(startTime)
            val endOffset = ZoneId.systemDefault().rules.getOffset(endTime)
            val device = Device(type = Device.TYPE_PHONE)
            val records = mutableListOf<androidx.health.connect.client.records.Record>()

            records.add(
                ExerciseSessionRecord(
                    startTime = startTime,
                    startZoneOffset = zoneOffset,
                    endTime = endTime,
                    endZoneOffset = endOffset,
                    exerciseType = exerciseTypeInt,
                    title = title,
                    metadata = Metadata.activelyRecorded(
                        device = device,
                        clientRecordId = "${clientRecordId}_session"
                    )
                )
            )

            if (distanceKm > 0.005) {
                records.add(
                    DistanceRecord(
                        startTime = startTime,
                        startZoneOffset = zoneOffset,
                        endTime = endTime,
                        endZoneOffset = endOffset,
                        distance = Length.kilometers(distanceKm),
                        metadata = Metadata.activelyRecorded(
                            device = device,
                            clientRecordId = "${clientRecordId}_distance"
                        )
                    )
                )
            }

            if (activeCaloriesKcal > 1.0) {
                records.add(
                    ActiveCaloriesBurnedRecord(
                        startTime = startTime,
                        startZoneOffset = zoneOffset,
                        endTime = endTime,
                        endZoneOffset = endOffset,
                        energy = Energy.kilocalories(activeCaloriesKcal),
                        metadata = Metadata.activelyRecorded(
                            device = device,
                            clientRecordId = "${clientRecordId}_cals"
                        )
                    )
                )
            }

            client.insertRecords(records)
            true
        } catch (e: Throwable) {
            false
        }
    }

    suspend fun inspectAllHealthConnectData(): HealthConnectRawReport {
        val sdkStatus = getSdkStatus()
        val sdkLabel = when (sdkStatus) {
            HealthConnectClient.SDK_AVAILABLE -> "Available (SDK_AVAILABLE)"
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "Provider Update Required"
            else -> "Unavailable on Device"
        }

        val client = getClient()
        val granted = getGrantedPermissions()
        val grantedSuffixes = granted.map { it.substringAfterLast('.') }.toSet()
        val grantedList = grantedSuffixes.sorted()
        val missingList = permissions.map { it.substringAfterLast('.') }
            .filter { it !in grantedSuffixes }
            .distinct()
            .sorted()

        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now()
        val startOfDay = today.atStartOfDay(zoneId).toInstant()
        val now = Instant.now()
        val endOfDay = if (now.isAfter(startOfDay)) now else startOfDay.plusSeconds(3600)
        val lookback7d = startOfDay.minus(7, ChronoUnit.DAYS)

        val dumps = mutableListOf<HealthDataTypeDump>()
        val sourcePackages = linkedSetOf<String>()
        val rootJson = JSONObject()
        rootJson.put("sdkStatus", sdkLabel)
        rootJson.put("inspectedAt", now.toString())
        rootJson.put("windowToday", "${startOfDay}..${endOfDay}")
        rootJson.put("grantedPermissions", JSONArray(grantedList))
        rootJson.put("missingPermissions", JSONArray(missingList))

        val dataJson = JSONObject()

        if (client != null && grantedSuffixes.isNotEmpty()) {
            // 1. Steps
            val stepsGranted = "READ_STEPS" in grantedSuffixes
            val stepsToday = if (stepsGranted) readSteps(startOfDay, endOfDay) else 0L
            val stepRecords7d = if (stepsGranted) {
                runCatching {
                    client.readRecords(ReadRecordsRequest(StepsRecord::class, TimeRangeFilter.between(lookback7d, endOfDay))).records
                }.getOrDefault(emptyList())
            } else emptyList()
            stepRecords7d.forEach { sourcePackages.add(it.metadata.dataOrigin.packageName) }
            dumps.add(
                HealthDataTypeDump(
                    dataType = "StepsRecord",
                    isGranted = stepsGranted,
                    recordsLast7Days = stepRecords7d.size,
                    todaySummary = "$stepsToday steps",
                    sources = stepRecords7d.map { it.metadata.dataOrigin.packageName }.distinct(),
                    sampleJson = JSONObject().apply {
                        put("todayAggregatedSteps", stepsToday)
                        put("latestRecord", stepRecords7d.lastOrNull()?.let {
                            JSONObject().apply {
                                put("count", it.count)
                                put("startTime", it.startTime.toString())
                                put("endTime", it.endTime.toString())
                                put("source", it.metadata.dataOrigin.packageName)
                            }
                        } ?: JSONObject.NULL)
                    }.toString(2)
                )
            )
            dataJson.put("steps", JSONObject().apply {
                put("todayAggregated", stepsToday)
                put("records7dCount", stepRecords7d.size)
            })

            // 2. Distance
            val distGranted = "READ_DISTANCE" in grantedSuffixes
            val distToday = if (distGranted) readDistanceKm(startOfDay, endOfDay) else 0.0
            val distRecords7d = if (distGranted) {
                runCatching {
                    client.readRecords(ReadRecordsRequest(DistanceRecord::class, TimeRangeFilter.between(lookback7d, endOfDay))).records
                }.getOrDefault(emptyList())
            } else emptyList()
            distRecords7d.forEach { sourcePackages.add(it.metadata.dataOrigin.packageName) }
            dumps.add(
                HealthDataTypeDump(
                    dataType = "DistanceRecord",
                    isGranted = distGranted,
                    recordsLast7Days = distRecords7d.size,
                    todaySummary = String.format(Locale.US, "%.2f km", distToday),
                    sources = distRecords7d.map { it.metadata.dataOrigin.packageName }.distinct(),
                    sampleJson = JSONObject().apply {
                        put("todayAggregatedKm", String.format(Locale.US, "%.3f", distToday))
                        put("latestRecordKm", distRecords7d.lastOrNull()?.distance?.inKilometers ?: JSONObject.NULL)
                    }.toString(2)
                )
            )
            dataJson.put("distanceKm", JSONObject().apply {
                put("todayAggregatedKm", distToday)
                put("records7dCount", distRecords7d.size)
            })

            // 3. Active & Total Calories
            val activeCalGranted = "READ_ACTIVE_CALORIES_BURNED" in grantedSuffixes
            val totalCalGranted = "READ_TOTAL_CALORIES_BURNED" in grantedSuffixes
            val activeCalsToday = if (activeCalGranted) readActiveCalories(startOfDay, endOfDay) else 0.0
            val totalCalsToday = if (totalCalGranted) readTotalCalories(startOfDay, endOfDay) else 0.0
            val activeCalRecs = if (activeCalGranted) {
                runCatching {
                    client.readRecords(ReadRecordsRequest(ActiveCaloriesBurnedRecord::class, TimeRangeFilter.between(lookback7d, endOfDay))).records
                }.getOrDefault(emptyList())
            } else emptyList()
            activeCalRecs.forEach { sourcePackages.add(it.metadata.dataOrigin.packageName) }
            dumps.add(
                HealthDataTypeDump(
                    dataType = "Active & Total Calories",
                    isGranted = activeCalGranted || totalCalGranted,
                    recordsLast7Days = activeCalRecs.size,
                    todaySummary = "${activeCalsToday.toInt()} active / ${totalCalsToday.toInt()} total kcal",
                    sources = activeCalRecs.map { it.metadata.dataOrigin.packageName }.distinct(),
                    sampleJson = JSONObject().apply {
                        put("todayActiveKcal", activeCalsToday.toInt())
                        put("todayTotalKcal", totalCalsToday.toInt())
                        put("activeRecords7d", activeCalRecs.size)
                    }.toString(2)
                )
            )
            dataJson.put("calories", JSONObject().apply {
                put("todayActiveKcal", activeCalsToday)
                put("todayTotalKcal", totalCalsToday)
            })

            // 4. Heart Rate & Resting HR
            val hrGranted = "READ_HEART_RATE" in grantedSuffixes
            val rhrGranted = "READ_RESTING_HEART_RATE" in grantedSuffixes
            val hrRecs = if (hrGranted) {
                runCatching {
                    client.readRecords(ReadRecordsRequest(HeartRateRecord::class, TimeRangeFilter.between(startOfDay.minus(24, ChronoUnit.HOURS), endOfDay))).records
                }.getOrDefault(emptyList())
            } else emptyList()
            hrRecs.forEach { sourcePackages.add(it.metadata.dataOrigin.packageName) }
            val hrSamples = hrRecs.flatMap { it.samples }.map { it.beatsPerMinute }
            val rhrRecs = if (rhrGranted) {
                runCatching {
                    client.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, TimeRangeFilter.between(lookback7d, endOfDay))).records
                }.getOrDefault(emptyList())
            } else emptyList()
            rhrRecs.forEach { sourcePackages.add(it.metadata.dataOrigin.packageName) }
            dumps.add(
                HealthDataTypeDump(
                    dataType = "HeartRate & RestingHeartRate",
                    isGranted = hrGranted || rhrGranted,
                    recordsLast7Days = hrSamples.size + rhrRecs.size,
                    todaySummary = if (rhrRecs.isNotEmpty() || hrSamples.isNotEmpty()) {
                        "RHR ${rhrRecs.lastOrNull()?.beatsPerMinute ?: "--"} bpm • ${hrSamples.size} HR samples (24h)"
                    } else "0 records",
                    sources = (hrRecs.map { it.metadata.dataOrigin.packageName } + rhrRecs.map { it.metadata.dataOrigin.packageName }).distinct(),
                    sampleJson = JSONObject().apply {
                        put("hrSamples24hCount", hrSamples.size)
                        put("hrMinBpm", hrSamples.minOrNull() ?: JSONObject.NULL)
                        put("hrMaxBpm", hrSamples.maxOrNull() ?: JSONObject.NULL)
                        put("latestRestingHrBpm", rhrRecs.lastOrNull()?.beatsPerMinute ?: JSONObject.NULL)
                        put("rhrRecords7dCount", rhrRecs.size)
                    }.toString(2)
                )
            )
            dataJson.put("heartRate", JSONObject().apply {
                put("samples24h", hrSamples.size)
                put("latestRestingHr", rhrRecs.lastOrNull()?.beatsPerMinute ?: JSONObject.NULL)
            })

            // 5. HRV (rMSSD)
            val hrvGranted = "READ_HEART_RATE_VARIABILITY" in grantedSuffixes
            val hrvRecs = if (hrvGranted) {
                runCatching {
                    client.readRecords(ReadRecordsRequest(HeartRateVariabilityRmssdRecord::class, TimeRangeFilter.between(lookback7d, endOfDay))).records
                }.getOrDefault(emptyList())
            } else emptyList()
            hrvRecs.forEach { sourcePackages.add(it.metadata.dataOrigin.packageName) }
            dumps.add(
                HealthDataTypeDump(
                    dataType = "HeartRateVariabilityRmssdRecord",
                    isGranted = hrvGranted,
                    recordsLast7Days = hrvRecs.size,
                    todaySummary = hrvRecs.lastOrNull()?.let { "${it.heartRateVariabilityMillis.toInt()} ms" } ?: "0 records",
                    sources = hrvRecs.map { it.metadata.dataOrigin.packageName }.distinct(),
                    sampleJson = JSONObject().apply {
                        put("records7dCount", hrvRecs.size)
                        put("latestRmssdMs", hrvRecs.lastOrNull()?.heartRateVariabilityMillis ?: JSONObject.NULL)
                        put("latestTime", hrvRecs.lastOrNull()?.time?.toString() ?: JSONObject.NULL)
                    }.toString(2)
                )
            )
            dataJson.put("hrvRmssd", JSONObject().apply {
                put("records7dCount", hrvRecs.size)
                put("latestMs", hrvRecs.lastOrNull()?.heartRateVariabilityMillis ?: JSONObject.NULL)
            })

            // 6. Sleep Sessions
            val sleepGranted = "READ_SLEEP" in grantedSuffixes
            val sleepRecs = if (sleepGranted) readSleepSessions(lookback7d, endOfDay) else emptyList()
            sleepRecs.forEach { sourcePackages.add(it.metadata.dataOrigin.packageName) }
            val latestSleep = sleepRecs.firstOrNull()
            val latestSleepMins = latestSleep?.let { ChronoUnit.MINUTES.between(it.startTime, it.endTime) } ?: 0L
            dumps.add(
                HealthDataTypeDump(
                    dataType = "SleepSessionRecord",
                    isGranted = sleepGranted,
                    recordsLast7Days = sleepRecs.size,
                    todaySummary = if (latestSleep != null) "${latestSleepMins / 60}h ${latestSleepMins % 60}m (${latestSleep.stages.size} stages)" else "0 sessions",
                    sources = sleepRecs.map { it.metadata.dataOrigin.packageName }.distinct(),
                    sampleJson = JSONObject().apply {
                        put("sessions7dCount", sleepRecs.size)
                        put("latestSession", latestSleep?.let {
                            JSONObject().apply {
                                put("startTime", it.startTime.toString())
                                put("endTime", it.endTime.toString())
                                put("durationMinutes", latestSleepMins)
                                put("stagesCount", it.stages.size)
                                put("source", it.metadata.dataOrigin.packageName)
                            }
                        } ?: JSONObject.NULL)
                    }.toString(2)
                )
            )
            dataJson.put("sleep", JSONObject().apply {
                put("sessions7dCount", sleepRecs.size)
                put("latestDurationMinutes", latestSleepMins)
            })

            // 7. Exercise Sessions
            val exGranted = "READ_EXERCISE" in grantedSuffixes
            val workoutRecs = if (exGranted) readWorkouts(lookback7d, endOfDay) else emptyList()
            workoutRecs.forEach { sourcePackages.add(it.metadata.dataOrigin.packageName) }
            dumps.add(
                HealthDataTypeDump(
                    dataType = "ExerciseSessionRecord",
                    isGranted = exGranted,
                    recordsLast7Days = workoutRecs.size,
                    todaySummary = "${workoutRecs.size} workouts (7d)",
                    sources = workoutRecs.map { it.metadata.dataOrigin.packageName }.distinct(),
                    sampleJson = JSONObject().apply {
                        put("sessions7dCount", workoutRecs.size)
                        put("latestWorkout", workoutRecs.lastOrNull()?.let {
                            JSONObject().apply {
                                put("title", it.title ?: "Workout")
                                put("exerciseType", it.exerciseType)
                                put("startTime", it.startTime.toString())
                                put("endTime", it.endTime.toString())
                                put("source", it.metadata.dataOrigin.packageName)
                            }
                        } ?: JSONObject.NULL)
                    }.toString(2)
                )
            )
            dataJson.put("workouts", JSONObject().apply {
                put("sessions7dCount", workoutRecs.size)
            })

            // 8. Respiratory Rate & SpO2
            val rrGranted = "READ_RESPIRATORY_RATE" in grantedSuffixes
            val spo2Granted = "READ_OXYGEN_SATURATION" in grantedSuffixes
            val rrVal = if (rrGranted) readRespiratoryRate(lookback7d, endOfDay) else null
            val spo2Val = if (spo2Granted) readOxygenSaturation(lookback7d, endOfDay) else null
            dumps.add(
                HealthDataTypeDump(
                    dataType = "RespiratoryRate & SpO2",
                    isGranted = rrGranted || spo2Granted,
                    recordsLast7Days = (if (rrVal != null) 1 else 0) + (if (spo2Val != null) 1 else 0),
                    todaySummary = "RR ${rrVal?.let { String.format(Locale.US, "%.1f", it) } ?: "--"} brpm • SpO2 ${spo2Val?.let { "${it.toInt()}%" } ?: "--"}",
                    sources = emptyList(),
                    sampleJson = JSONObject().apply {
                        put("latestRespiratoryRate", rrVal ?: JSONObject.NULL)
                        put("latestOxygenSaturationPct", spo2Val ?: JSONObject.NULL)
                    }.toString(2)
                )
            )
            dataJson.put("vitals", JSONObject().apply {
                put("respiratoryRate", rrVal ?: JSONObject.NULL)
                put("spo2", spo2Val ?: JSONObject.NULL)
            })
        }

        rootJson.put("sourcePackages", JSONArray(sourcePackages.toList()))
        rootJson.put("data", dataJson)

        return HealthConnectRawReport(
            sdkStatus = sdkLabel,
            grantedPermissions = grantedList,
            missingPermissions = missingList,
            sourceApps = sourcePackages.toList(),
            dataTypes = dumps,
            rawJson = rootJson.toString(2)
        )
    }

    fun openHealthConnectSettings(ctx: Context): Boolean {
        return try {
            val intent = Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            true
        } catch (e: Exception) {
            try {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", ctx.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(intent)
                true
            } catch (e2: Exception) {
                false
            }
        }
    }

    fun openHealthConnectPlayStore(ctx: Context): Boolean {
        return try {
            val uri = Uri.parse("market://details?id=com.google.android.apps.healthdata")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            true
        } catch (e: Exception) {
            try {
                val webUri = Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")
                val intent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(intent)
                true
            } catch (e2: Exception) {
                false
            }
        }
    }
}

data class HealthSyncSummary(
    val isSuccess: Boolean,
    val steps: Long = 0,
    val distanceKm: Double = 0.0,
    val totalSleepMinutes: Int = 0,
    val restingHeartRate: Int? = null,
    val hrvRmssd: Double? = null,
    val activeCalories: Double = 0.0,
    val totalCalories: Double = 0.0,
    val workoutsCount: Int = 0,
    val isLiveHealthConnect: Boolean = false,
    val message: String = "",
    val timestamp: Instant = Instant.now()
)

data class HealthDataTypeDump(
    val dataType: String,
    val isGranted: Boolean,
    val recordsLast7Days: Int,
    val todaySummary: String,
    val sources: List<String>,
    val sampleJson: String
)

data class HealthConnectRawReport(
    val sdkStatus: String,
    val grantedPermissions: List<String>,
    val missingPermissions: List<String>,
    val sourceApps: List<String>,
    val dataTypes: List<HealthDataTypeDump>,
    val rawJson: String
)

