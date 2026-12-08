package cz.tenerife.doprava.data.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cz.tenerife.doprava.DopravaTenerifeApp

/**
 * Periodic WorkManager job that silently refreshes the local Room GTFS database over Wi-Fi.
 * Existing Room data remains intact if download or parsing fails.
 */
class GtfsBackgroundSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DopravaTenerifeApp ?: return Result.failure()
        val syncResult = app.appContainer.gtfsSyncController.syncGtfs()
        return if (syncResult.isSuccess) {
            Result.success()
        } else if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
            Result.retry()
        } else {
            Result.failure()
        }
    }

    companion object {
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}
