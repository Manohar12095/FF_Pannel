package com.dripclient.app.data.license

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dripclient.app.DripApp
import java.util.concurrent.TimeUnit

/**
 * 12-hourly license re-validation (docs/PRODUCT_SPEC.md 6, docs/ARCHITECTURE.md 1).
 * No polling loop in the overlay service.
 */
class LicenseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? DripApp)?.container ?: return Result.success()
        return try {
            container.licenseRepository.refresh()
            container.licenseRepository.validateNow()
            Result.success()
        } catch (_: Exception) {
            // Offline or server down: the 72 h grace window covers it; the next run tries again.
            Result.success()
        }
    }

    companion object {
        private const val UNIQUE_NAME = "license-revalidate"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<LicenseWorker>(12, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
