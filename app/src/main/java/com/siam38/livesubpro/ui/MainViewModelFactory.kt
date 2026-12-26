package com.siam38.livesubpro.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.siam38.livesubpro.di.AppContainer

class MainViewModelFactory(
    private val container: AppContainer,
    private val application: Application
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return MainViewModel(container, application) as T
    }
}
