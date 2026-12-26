package com.siam38.livesubpro.data

import com.siam38.livesubpro.settings.CaptionSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settingsFlow: Flow<CaptionSettings>
    suspend fun update(transform: (CaptionSettings) -> CaptionSettings)
}
