package com.atol.meetary.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.atol.meetary.MeetaryApp

class ChunkSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MeetaryApp ?: return Result.failure()
        val allProcessed = app.container.repository.processPendingQueue()
        return if (allProcessed) {
            Result.success()
        } else if (runAttemptCount < 12) {
            Result.retry()
        } else {
            Result.failure()
        }
    }
}
