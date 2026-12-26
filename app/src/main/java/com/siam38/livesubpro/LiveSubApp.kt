package com.siam38.livesubpro

import android.app.Application
import com.siam38.livesubpro.di.AppContainer
import com.siam38.livesubpro.update.UpdateCheckWorker
import kotlinx.coroutines.launch

class LiveSubApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        container.updateDownloader.cleanupStaleApks()
        container.appScope.launch { UpdateCheckWorker.schedule(this@LiveSubApp) }
    }
}
