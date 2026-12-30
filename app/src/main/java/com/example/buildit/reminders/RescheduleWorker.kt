package com.example.buildit.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.buildit.BuildItApplication
import java.util.concurrent.TimeUnit

/** Once a day, so reminders keep coming even if the app is not opened for days. */
class RescheduleWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as BuildItApplication).container.scheduler.reschedule()
        return Result.success()
    }

    companion object {
        fun start(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "reschedule_reminders", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<RescheduleWorker>(1, TimeUnit.DAYS).build()
            )
        }
    }
}
