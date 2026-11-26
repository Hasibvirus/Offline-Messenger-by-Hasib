package com.example.service

import android.content.Context
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import java.util.concurrent.TimeUnit

class LocalCleanupWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    return runCatching {
        val db = AppDatabase.getInstance(applicationContext)
        val sevenDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7)
        db.seenMessageDao().pruneOlderThan(sevenDaysAgo)

        val twentyFourHoursAgo = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(24)
        applicationContext.cacheDir.listFiles()?.forEach { file ->
          if (file.isFile && file.name.startsWith("nearby_tmp_") && file.lastModified() < twentyFourHoursAgo) {
            file.delete()
          }
        }
        Result.success()
      }
      .getOrElse { Result.retry() }
  }

  companion object {
    private const val WORK_NAME = "offline_messenger_local_cleanup"

    fun schedule(context: Context) {
      runCatching {
        if (!WorkManager.isInitialized()) {
          WorkManager.initialize(context.applicationContext, Configuration.Builder().build())
        }
        val request = PeriodicWorkRequestBuilder<LocalCleanupWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(context.applicationContext)
          .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
      }
    }
  }
}
