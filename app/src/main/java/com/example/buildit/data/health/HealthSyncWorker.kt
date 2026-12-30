package com.example.buildit.data.health

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.buildit.BuildItApplication
import java.util.concurrent.TimeUnit

/** About every 3 hours, only if the user allowed reading in the background. */
class HealthSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as BuildItApplication).container
        val allowed = runCatching { container.healthConnect.backgroundGranted() }.getOrDefault(false)
        if (!allowed) return Result.success()
        return if (container.health.sync() == SyncResult.FAILED) Result.retry() else Result.success()
    }

    companion object {
        fun start(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "health_sync", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<HealthSyncWorker>(3, TimeUnit.HOURS).build()
            )
        }
    }
}
