package com.sakulokal.app.service

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sakulokal.app.domain.ai.AiSummarySchedulerPolicy
import com.sakulokal.app.domain.model.AiPeriodType
import com.sakulokal.app.domain.repository.FinanceRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

/**
 * Worker harian Summarize AI yang dijadwalkan pukul 00:00 waktu lokal dengan kendala jaringan
 * [NetworkType.CONNECTED]. Bila perangkat offline pukul 00:00, WorkManager menunda eksekusi
 * hingga koneksi internet kembali tersedia dan hanya menyegarkan sekali per tanggal.
 */
class DailyAiSummaryWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun financeRepository(): FinanceRepository
    }

    override suspend fun doWork(): Result {
        return runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                WorkerEntryPoint::class.java
            )
            val repo = entryPoint.financeRepository()
            // Segarkan periode ringkasan harian standar (Bulan Ini, Minggu Ini, Hari Ini) jika belum ada cache hari ini
            repo.refreshDailyAiSummariesIfNeeded()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "dompetku_daily_ai_summary_midnight"
        private const val CATCHUP_WORK_NAME = "dompetku_daily_ai_summary_catchup"

        fun networkConnectedConstraints(): Constraints =
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

        fun schedule(context: Context) {
            val delayMillis = AiSummarySchedulerPolicy.millisUntilNextMidnight()
            val periodicRequest = PeriodicWorkRequestBuilder<DailyAiSummaryWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setConstraints(networkConnectedConstraints())
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
        }

        fun enqueueCatchUpWhenOnline(context: Context) {
            val catchUpRequest = OneTimeWorkRequestBuilder<DailyAiSummaryWorker>()
                .setConstraints(networkConnectedConstraints())
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                CATCHUP_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                catchUpRequest
            )
        }
    }
}
