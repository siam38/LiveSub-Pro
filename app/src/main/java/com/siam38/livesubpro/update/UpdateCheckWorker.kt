package com.siam38.livesubpro.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.siam38.livesubpro.BuildConfig
import com.siam38.livesubpro.LiveSubApp
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!BuildConfig.GITHUB_SELF_UPDATE_ENABLED) return Result.success()
        val container = (applicationContext as? LiveSubApp)?.container
        val settings = container?.settingsRepository?.settingsFlow?.first()
        val includePre = settings?.includePrereleaseUpdates == true
        val dismissedTag = settings?.dismissedUpdateTag.orEmpty()
        val checker = container?.updateChecker ?: UpdateChecker()
        val info = checker.check(includePrereleases = includePre) ?: return Result.success()
        if (dismissedTag.isNotBlank() && info.tagName == dismissedTag) return Result.success()
        val notifier = container?.updateNotifier ?: UpdateNotifier(applicationContext)
        notifier.notifyIfNew(info)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_NAME = "livesub_pro_update_check"

        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            if (!BuildConfig.GITHUB_SELF_UPDATE_ENABLED) {
                wm.cancelUniqueWork(UNIQUE_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(
                12, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .setInitialDelay(15, TimeUnit.MINUTES)
                .build()

            wm.enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
