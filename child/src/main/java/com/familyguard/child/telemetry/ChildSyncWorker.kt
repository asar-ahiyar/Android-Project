package com.familyguard.child.telemetry

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.familyguard.child.data.ChildPairingStore
import com.familyguard.child.data.ChildRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class ChildSyncWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val store = ChildPairingStore(applicationContext)
    val pairing = store.pairingState.first()
    if (!pairing.isPaired) return Result.success()

    val repo = ChildRepository(applicationContext)
    val syncResult = repo.syncTelemetryNow(pairing, store)
    return if (syncResult.isSuccess) Result.success() else Result.retry()
  }

  companion object {
    private const val WORK_NAME = "familyguard_child_periodic_sync"

    fun schedule(context: Context) {
      val constraints =
        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
      val request =
        PeriodicWorkRequestBuilder<ChildSyncWorker>(15, TimeUnit.MINUTES)
          .setConstraints(constraints)
          .build()
      WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
  }
}
