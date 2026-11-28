package com.aero.voice

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object AeroUpdateScheduler {
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AeroUpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "aero_release_update_check",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
