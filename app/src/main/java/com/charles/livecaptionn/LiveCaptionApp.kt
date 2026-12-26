package com.charles.livecaptionn

import android.app.Application
import com.charles.livecaptionn.di.AppContainer
import com.charles.livecaptionn.update.UpdateCheckWorker
import kotlinx.coroutines.launch

class LiveCaptionApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        container.appScope.launch { UpdateCheckWorker.schedule(this@LiveCaptionApp) }
    }
}
