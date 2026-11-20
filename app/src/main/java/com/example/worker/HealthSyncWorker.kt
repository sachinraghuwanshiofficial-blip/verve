package com.example.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.repository.HealthRepository
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager worker running every 30–60 minutes to poll Health Connect for
 * newly written ExerciseSessionRecord, StepsRecord, and SleepSessionRecord entries from
 * external apps (Fitbit, Google Fit, wearables), merge & deduplicate local workouts,
 * and evaluate heuristic Automatic Activity Recognition (cadence > 110 spm for > 3 min + elevated HR).
 */
class HealthSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val repository = HealthRepository(applicationContext)
            val outcome = repository.performBackgroundSyncAndAar(triggerNotification = true)
            if (outcome.isTransientFailure && runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.success()
            }
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

object HealthSyncScheduler {
    const val PERIODIC_SYNC_WORK_NAME = "verve_periodic_health_sync"
    const val IMMEDIATE_SYNC_WORK_NAME = "verve_immediate_health_sync"
    const val DEFAULT_SYNC_INTERVAL_MINUTES = 30L

    fun buildPeriodicRequest(intervalMinutes: Long = DEFAULT_SYNC_INTERVAL_MINUTES) =
        PeriodicWorkRequestBuilder<HealthSyncWorker>(
            intervalMinutes.coerceIn(30L, 60L),
            TimeUnit.MINUTES
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .setRequiresBatteryNotLow(false)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
            .build()

    fun schedulePeriodicSync(context: Context, intervalMinutes: Long = DEFAULT_SYNC_INTERVAL_MINUTES) {
        try {
            val request = buildPeriodicRequest(intervalMinutes)
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_SYNC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } catch (e: Throwable) {
            // Safe no-op if WorkManager isn't initialized in an isolated test environment
        }
    }

    fun enqueueImmediateSync(context: Context) {
        try {
            val request = OneTimeWorkRequestBuilder<HealthSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_SYNC_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        } catch (e: Throwable) {
            // Safe no-op if WorkManager isn't initialized
        }
    }
}
