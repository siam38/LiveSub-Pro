package com.siam38.livesubpro.di

import android.content.Context
import com.siam38.livesubpro.data.CaptionProfileRepository
import com.siam38.livesubpro.data.FileCaptionProfileRepository
import com.siam38.livesubpro.data.FileGlossaryRepository
import com.siam38.livesubpro.data.GlossaryRepository
import com.siam38.livesubpro.data.SettingsDataStore
import com.siam38.livesubpro.data.SettingsRepository
import com.siam38.livesubpro.data.TranscriptHistoryStore
import com.siam38.livesubpro.service.CaptionRuntimeStore
import com.siam38.livesubpro.speech.LocalSherpaSttClient
import com.siam38.livesubpro.speech.LocalTinyAsrSttClient
import com.siam38.livesubpro.speech.SherpaModelStore
import com.siam38.livesubpro.speech.TinyAsrModelStore
import com.siam38.livesubpro.translation.LanguageCatalogStore
import com.siam38.livesubpro.translation.LibreTranslateRepository
import com.siam38.livesubpro.translation.MlKitTranslationRepository
import com.siam38.livesubpro.translation.RoutingTranslationRepository
import com.siam38.livesubpro.translation.TranslationRepository
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository
import com.siam38.livesubpro.update.UpdateChecker
import com.siam38.livesubpro.update.UpdateDownloader
import com.siam38.livesubpro.update.UpdateNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {

    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsRepository: SettingsRepository = SettingsDataStore(context.applicationContext)
    val runtimeStore: CaptionRuntimeStore = CaptionRuntimeStore()
    private val libreTranslationRepository: TranslationRepository = LibreTranslateRepository(settingsRepository)
    private val mlKitTranslationRepository: MlKitTranslationRepository = MlKitTranslationRepository()
    val translationRepository: TranslationRepository = RoutingTranslationRepository(
        settingsRepository = settingsRepository,
        mlKit = mlKitTranslationRepository,
        libre = libreTranslationRepository
    )
    val transcriptHistory: TranscriptHistoryStore = TranscriptHistoryStore(context.applicationContext)
    val captionProfiles: CaptionProfileRepository = FileCaptionProfileRepository(context.applicationContext)
    val glossary: GlossaryRepository = FileGlossaryRepository(context.applicationContext)
    val sherpaModelStore: SherpaModelStore = SherpaModelStore(context.applicationContext)
    val localSherpaClient: LocalSherpaSttClient = LocalSherpaSttClient(sherpaModelStore)
    val tinyAsrModelStore: TinyAsrModelStore = TinyAsrModelStore(context.applicationContext)
    val localTinyAsrClient: LocalTinyAsrSttClient = LocalTinyAsrSttClient(tinyAsrModelStore)
    val languageCatalogStore: LanguageCatalogStore = LanguageCatalogStore(settingsRepository, appScope)
    val updateChecker: UpdateChecker = UpdateChecker()
    val updateDownloader: UpdateDownloader = UpdateDownloader(context.applicationContext, appScope)

    // Share the singleton ML Kit repository instead of constructing an unclosed duplicate instance.
    val uiLocalization: UiLocalizationRepository = UiLocalizationRepository(
        context = context.applicationContext,
        settingsRepository = settingsRepository,
        scope = appScope,
        translator = mlKitTranslationRepository,
        fallbackTranslator = libreTranslationRepository
    )
    val updateNotifier: UpdateNotifier = UpdateNotifier(
        context.applicationContext,
        uiStringsProvider = { uiLocalization.latestStrings() }
    )

    init {
        appScope.launch { uiLocalization.restore() }
    }
}
