package com.siam38.livesubpro.translation

import com.siam38.livesubpro.data.SettingsRepository
import com.siam38.livesubpro.settings.TranslationBackend
import kotlinx.coroutines.flow.first

class RoutingTranslationRepository(
    private val settingsRepository: SettingsRepository,
    private val mlKit: TranslationRepository,
    private val libre: TranslationRepository
) : TranslationRepository {

    override suspend fun translate(
        text: String,
        sourceCode: String,
        targetCode: String,
        autoDetect: Boolean
    ): String = activeDelegate().translate(text, sourceCode, targetCode, autoDetect)

    override suspend fun prewarm(sourceCode: String, targetCode: String) {
        activeDelegate().prewarm(sourceCode, targetCode)
    }

    private suspend fun activeDelegate(): TranslationRepository =
        when (settingsRepository.settingsFlow.first().translationBackend) {
            TranslationBackend.ML_KIT -> mlKit
            TranslationBackend.LIBRE_TRANSLATE -> libre
        }

    override fun close() {
        mlKit.close()
        libre.close()
    }
}
