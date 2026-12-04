package com.example.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.OneSpaceDatabase
import com.example.data.remote.OneSpaceRepository
import java.util.concurrent.TimeUnit

class OfflineSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val localDb = OneSpaceDatabase.getInstance(applicationContext)
        val pendingDao = localDb.pendingMessageDao()
        val pending = pendingDao.getAllPending()
        if (pending.isEmpty()) return Result.success()

        val repository = OneSpaceRepository(applicationContext)
        var anyFailed = false

        for (item in pending) {
            val participants = item.participantUidsCsv.split(",").filter { it.isNotBlank() }
            pendingDao.markRetry(item.localId, "SENDING", "")
            val result = repository.sendEncryptedTextMessage(
                conversationId = item.conversationId,
                senderName = item.senderName,
                participantUids = participants,
                plaintext = item.plaintext,
                localQueueId = item.localId
            )
            if (result.isFailure) {
                anyFailed = true
                val err = result.exceptionOrNull()?.localizedMessage ?: "Network retry scheduled"
                pendingDao.markRetry(item.localId, "FAILED", err)
            }
        }

        return if (anyFailed) Result.retry() else Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "onespace_offline_message_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<OfflineSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
