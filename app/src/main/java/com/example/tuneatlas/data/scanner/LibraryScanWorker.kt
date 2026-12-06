package com.example.tuneatlas.data.scanner

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.tuneatlas.TuneAtlasApplication

class LibraryScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? TuneAtlasApplication ?: return Result.failure()
        val scanResult = app.container.libraryScanner.scanAll(includeMediaStore = true)
        return if (scanResult.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        private const val WORK_NAME = "tuneatlas_library_scan"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<LibraryScanWorker>().build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
