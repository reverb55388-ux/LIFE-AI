package com.example.reminder

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.CloudSyncRepository
import com.example.data.LifeAiDatabase
import com.example.data.LifeAiRepository

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = LifeAiDatabase.getInstance(applicationContext)
        val cloud = CloudSyncRepository(applicationContext)
        if (cloud.currentUserIdOrNull() == null) {
            return Result.success()
        }
        val repo = LifeAiRepository(applicationContext, db.lifeAiDao(), cloud)
        val syncResult = repo.syncWithCloud()
        return if (syncResult.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        private const val UNIQUE_SYNC_WORK = "life_ai_cloud_sync_queue"

        fun enqueueWhenOnline(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_SYNC_WORK, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
