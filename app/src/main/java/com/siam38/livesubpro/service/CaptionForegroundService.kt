package com.siam38.livesubpro.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.siam38.livesubpro.LiveSubApp
import com.siam38.livesubpro.MainActivity
import com.siam38.livesubpro.R
import com.siam38.livesubpro.data.HistoryPolicy
import com.siam38.livesubpro.data.TranscriptEntry
import com.siam38.livesubpro.data.applyGlossary
import com.siam38.livesubpro.overlay.OverlayController
import com.siam38.livesubpro.overlay.OverlayUiState
import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.LocaleMap
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.speech.AndroidSpeechRecognizerManager
import com.siam38.livesubpro.speech.PartialHypothesisStabilizer
import com.siam38.livesubpro.speech.RecognitionStatus
import com.siam38.livesubpro.speech.SpeechEngine
import com.siam38.livesubpro.speech.SpeechResult
import com.siam38.livesubpro.speech.StreamingSttEngine
import com.siam38.livesubpro.speech.SystemAudioEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class CaptionForegroundService : Service() {
    private var serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val workerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val engineLifecycleMutex = Mutex()
    private lateinit var app: LiveSubApp

    private val captionSessionActive = AtomicBoolean(false)
    private val overlayReady = MutableStateFlow(0)

    @Volatile private var speechEngine: SpeechEngine? = null
    private var engineStatusJob: Job? = null
    private var previewTranslationJob: Job? = null
    private var finalTranslationChannel: Channel<TranslationRequest>? = null

    private var activeMediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null

    private var overlayController: OverlayController? = null
    @Volatile private var paused = false
    private var failureMessage: String? = null
    private val lineIdCounter = AtomicLong(0)
    private val clauseStabilizer = PartialHypothesisStabilizer()

    private var currentAudioSource = AudioSource.MIC

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        app = application as LiveSubApp
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_START -> {
                val audioSource = intent.getStringExtra(EXTRA_AUDIO_SOURCE)
                    ?.let { runCatching { AudioSource.valueOf(it) }.getOrNull() }
                    ?: AudioSource.MIC
                currentAudioSource = audioSource
                if (enterForeground(audioSource)) startFlow()
            }
            ACTION_STOP -> stopFlow()
            ACTION_PAUSE_RESUME -> togglePause()
            ACTION_TOGGLE_MINIMIZE -> toggleMinimized()
            ACTION_UNLOCK_OVERLAY -> setOverlayLocked(false)
        }
        return START_NOT_STICKY
    }

    private fun enterForeground(audioSource: AudioSource): Boolean {
        val hasMicPermission = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        // Both Microphone AND System Audio (AudioPlaybackCapture) require RECORD_AUDIO on Android.
        if (!hasMicPermission) {
            failAndStop("Microphone permission is required for audio capture. Allow it and try again.")
            return false
        }
        if (audioSource == AudioSource.SYSTEM && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            failAndStop("System audio capture requires Android 10 (API 29) or newer. Please switch to Microphone mode.")
            return false
        }

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (audioSource) {
                AudioSource.SYSTEM -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                AudioSource.MIC -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
        } else {
            0
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, buildNotification(overlayLocked = false), type)
            } else {
                startForeground(NOTIF_ID, buildNotification(overlayLocked = false))
            }
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Unable to enter foreground", t)
            failAndStop("Captioning could not start: ${t.message ?: "foreground service permission denied"}")
            false
        }
    }

    private fun startFlow() {
        if (!captionSessionActive.compareAndSet(false, true)) return
        failureMessage = null
        paused = false
        clauseStabilizer.resetUtterance()
        if (!Settings.canDrawOverlays(this)) {
            Log.e(TAG, "Overlay permission missing.")
            failAndStop("Overlay permission is required. Enable it in system settings and try again.")
            return
        }

        serviceScope.launch {
            app.container.settingsRepository.update { it.copy(overlayMinimized = false) }
            val settings = app.container.settingsRepository.settingsFlow.first()
            app.container.transcriptHistory.setPolicy(
                HistoryPolicy(
                    maxEntries = settings.historyMaxEntries,
                    retainHistory = settings.saveHistory
                )
            )
            if (settings.audioSource != currentAudioSource) {
                currentAudioSource = settings.audioSource
                if (!enterForeground(currentAudioSource)) return@launch
            }
            val sttLanguageCode = settings.sourceLanguageCode.ifBlank { "en" }

            if (settings.sttBackend == SttBackend.LOCAL_SHERPA &&
                app.container.sherpaModelStore.installedModelFor(sttLanguageCode) == null
            ) {
                failAndStop("No speech model downloaded for '$sttLanguageCode' yet. Open Tools → Speech Models to download it.")
                return@launch
            }
            if (settings.sttBackend == SttBackend.LOCAL_TINYASR &&
                app.container.tinyAsrModelStore.installedPackFor(sttLanguageCode) == null
            ) {
                failAndStop("No speech model downloaded for '$sttLanguageCode' yet. Open Tools → Speech Models to download it.")
                return@launch
            }

            if (currentAudioSource == AudioSource.SYSTEM) {
                val mpManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                val data = MediaProjectionHolder.data
                if (data == null) {
                    Log.e(TAG, "MediaProjection data missing.")
                    failAndStop("System-audio capture permission is missing. Start again and allow capture.")
                    return@launch
                }
                val projection = mpManager.getMediaProjection(MediaProjectionHolder.resultCode, data)
                    ?: run {
                        failAndStop("System-audio capture could not be initialized. Try again.")
                        return@launch
                    }
                // Consume the one-shot MediaProjection intent immediately and register the
                // callback at the service level so hot language reloads reuse this projection.
                MediaProjectionHolder.clear()
                activeMediaProjection = projection
                val cb = object : MediaProjection.Callback() {
                    override fun onStop() {
                        if (captionSessionActive.get()) {
                            Log.w(TAG, "MediaProjection stopped externally")
                            failAndStop("System audio capture ended. Tap Start to resume.")
                        }
                    }
                }
                projectionCallback = cb
                try {
                    projection.registerCallback(cb, Handler(Looper.getMainLooper()))
                } catch (_: Throwable) {}
            }

            app.container.runtimeStore.update {
                it.copy(
                    running = true,
                    paused = false,
                    startedAtMs = System.currentTimeMillis(),
                    previewTranslatedText = "",
                    status = RecognitionStatus.IDLE,
                    lastError = null
                )
            }
            QuickCaptionTileService.requestRefresh(this@CaptionForegroundService)

            startTranslationPipeline()
            prewarmTranslation(settings.sourceLanguageCode, settings.targetLanguageCode)

            val started = startSpeechEngine(settings)
            if (!started) return@launch

            showOverlay()
            observeOverlayUpdates()
            observeLiveSettingsChanges(settings)
            startMetricsLoop()
        }
    }

    private data class LiveEngineConfig(
        val sourceLanguageCode: String,
        val targetLanguageCode: String,
        val sttBackend: SttBackend,
        val audioSource: AudioSource,
        val sttBaseUrl: String,
        val endpointSensitivity: String,
        val enableAudioAgc: Boolean,
        val enableDcFilter: Boolean,
        val tinyAsrLowCpu: Boolean,
        val tinyAsrBeamWidth: Int
    )

    private fun observeLiveSettingsChanges(@Suppress("UNUSED_PARAMETER") initial: CaptionSettings) {
        serviceScope.launch {
            app.container.settingsRepository.settingsFlow
                .map { it.overlayLocked to it.translationEnabled }
                .distinctUntilChanged()
                .collectLatest { (locked, translateOn) ->
                    refreshNotification(locked, translateOn)
                }
        }
        serviceScope.launch {
            app.container.settingsRepository.settingsFlow
                .map { it.saveHistory to it.historyMaxEntries }
                .distinctUntilChanged()
                .drop(1)
                .collectLatest { (retain, maxEntries) ->
                    app.container.transcriptHistory.setPolicy(
                        HistoryPolicy(maxEntries = maxEntries, retainHistory = retain)
                    )
                }
        }
        serviceScope.launch {
            app.container.settingsRepository.settingsFlow
                .map {
                    LiveEngineConfig(
                        sourceLanguageCode = it.sourceLanguageCode.ifBlank { "en" },
                        targetLanguageCode = it.targetLanguageCode,
                        sttBackend = it.sttBackend,
                        audioSource = it.audioSource,
                        sttBaseUrl = it.sttBaseUrl,
                        endpointSensitivity = it.endpointSensitivity,
                        enableAudioAgc = it.enableAudioAgc,
                        enableDcFilter = it.enableDcFilter,
                        tinyAsrLowCpu = it.tinyAsrLowCpu,
                        tinyAsrBeamWidth = it.tinyAsrBeamWidth
                    )
                }
                .distinctUntilChanged()
                .drop(1)
                .collectLatest { next ->
                    if (!captionSessionActive.get()) return@collectLatest
                    prewarmTranslation(next.sourceLanguageCode, next.targetLanguageCode)

                    if (next.audioSource != currentAudioSource) {
                        app.container.runtimeStore.update {
                            it.copy(lastError = "Stop and start again to switch between System Audio and Microphone.")
                        }
                        return@collectLatest
                    }

                    val settingsNow = app.container.settingsRepository.settingsFlow.first()
                    if (settingsNow.sttBackend == SttBackend.LOCAL_SHERPA &&
                        app.container.sherpaModelStore.installedModelFor(next.sourceLanguageCode) == null
                    ) {
                        app.container.runtimeStore.update {
                            it.copy(lastError = "Download the speech model for '${next.sourceLanguageCode}' before switching.")
                        }
                        return@collectLatest
                    }
                    if (settingsNow.sttBackend == SttBackend.LOCAL_TINYASR &&
                        app.container.tinyAsrModelStore.installedPackFor(next.sourceLanguageCode) == null
                    ) {
                        app.container.runtimeStore.update {
                            it.copy(lastError = "Download the speech model for '${next.sourceLanguageCode}' before switching.")
                        }
                        return@collectLatest
                    }

                    // Hot-reload the speech engine with the new source language / backend / tuning while
                    // keeping the overlay and MediaProjection uninterrupted.
                    Log.i(TAG, "Hot-reloading speech engine for lang=${next.sourceLanguageCode} backend=${next.sttBackend}")
                    clauseStabilizer.resetUtterance()
                    previewTranslationJob?.cancel()
                    startSpeechEngine(settingsNow)
                }
        }
    }

    private suspend fun startSpeechEngine(settings: CaptionSettings): Boolean {
        val sttLanguageCode = settings.sourceLanguageCode.ifBlank { "en" }
        val localeForSpeechRec = LocaleMap.bcp47(sttLanguageCode)
        val onSpeechResult: (SpeechResult) -> Unit = { result ->
            val transcript = result.text.trim()
            if (transcript.isNotEmpty() && captionSessionActive.get()) {
                val candidateId = lineIdCounter.incrementAndGet()
                var effectiveId = candidateId
                app.container.runtimeStore.update { state ->
                    val updatedLines = recordTranscriptResult(
                        lines = state.transcriptLines,
                        originalText = transcript,
                        isFinal = result.isFinal,
                        newLineId = candidateId
                    )
                    effectiveId = updatedLines.lastOrNull()?.id ?: candidateId
                    state.copy(
                        originalText = transcript,
                        transcriptLines = updatedLines,
                        status = RecognitionStatus.PROCESSING,
                        lastError = null
                    )
                }
                queueTranslation(transcript, effectiveId, result.isFinal, result.segmentEndMs)
            }
        }
        val errorSink: (String?) -> Unit = { msg ->
            app.container.runtimeStore.update { it.copy(lastError = msg) }
        }

        return engineLifecycleMutex.withLock {
            engineStatusJob?.cancel()
            engineStatusJob = null
            val previous = speechEngine
            speechEngine = null
            if (previous != null) {
                try { previous.stopAndJoin() } catch (_: Throwable) {}
            }
            if (!captionSessionActive.get()) return@withLock false

            val effectiveBackend = if (
                settings.sttBackend == SttBackend.ANDROID_BUILT_IN &&
                currentAudioSource == AudioSource.SYSTEM
            ) {
                SttBackend.REMOTE_WHISPER
            } else {
                settings.sttBackend
            }

            when (effectiveBackend) {
                SttBackend.LOCAL_TINYASR -> {
                    val glossaryPhrases = runCatching {
                        app.container.glossary.list().map { it.phrase }
                    }.getOrDefault(emptyList())
                    app.container.localTinyAsrClient.apply {
                        lowCpuMode = settings.tinyAsrLowCpu
                        beamWidth = settings.tinyAsrBeamWidth
                        enableAudioAgc = settings.enableAudioAgc
                        enableDcFilter = settings.enableDcFilter
                        contextPhrases = glossaryPhrases
                    }
                    val engine = StreamingSttEngine(
                        context = this@CaptionForegroundService,
                        audioSource = currentAudioSource,
                        mediaProjection = activeMediaProjection,
                        languageCode = sttLanguageCode,
                        sttClient = app.container.localTinyAsrClient,
                        scope = serviceScope,
                        onResult = onSpeechResult,
                        onError = errorSink,
                        ownsProjection = false,
                        onAudioLevel = { app.container.runtimeStore.updateAudioLevel(it) }
                    )
                    speechEngine = engine
                    observeEngineStatus(engine.status)
                    engine.start()
                }
                SttBackend.LOCAL_SHERPA -> {
                    app.container.localSherpaClient.apply {
                        endpointSensitivity = settings.endpointSensitivity
                        enableAudioAgc = settings.enableAudioAgc
                        enableDcFilter = settings.enableDcFilter
                    }
                    val engine = StreamingSttEngine(
                        context = this@CaptionForegroundService,
                        audioSource = currentAudioSource,
                        mediaProjection = activeMediaProjection,
                        languageCode = sttLanguageCode,
                        sttClient = app.container.localSherpaClient,
                        scope = serviceScope,
                        onResult = onSpeechResult,
                        onError = errorSink,
                        ownsProjection = false,
                        onAudioLevel = { app.container.runtimeStore.updateAudioLevel(it) }
                    )
                    speechEngine = engine
                    observeEngineStatus(engine.status)
                    engine.start()
                }
                SttBackend.REMOTE_WHISPER -> {
                    val engine = SystemAudioEngine(
                        context = this@CaptionForegroundService,
                        audioSource = currentAudioSource,
                        projection = activeMediaProjection,
                        sttUrl = settings.sttBaseUrl,
                        languageCode = if (settings.autoDetectSource) null else sttLanguageCode,
                        sttBackend = SttBackend.REMOTE_WHISPER,
                        scope = serviceScope,
                        onResult = onSpeechResult,
                        onSttError = errorSink,
                        ownsProjection = false
                    )
                    speechEngine = engine
                    observeEngineStatus(engine.status)
                    engine.start()
                }
                SttBackend.ANDROID_BUILT_IN -> {
                    val engine = AndroidSpeechRecognizerManager(
                        this@CaptionForegroundService, onSpeechResult, onError = errorSink
                    )
                    engine.setLanguage(localeForSpeechRec)
                    speechEngine = engine
                    observeEngineStatus(engine.status)
                    engine.start()
                }
            }
            if (paused) speechEngine?.pause()
            true
        }
    }

    private fun prewarmTranslation(sourceCode: String, targetCode: String) {
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                app.container.translationRepository.prewarm(sourceCode, targetCode)
            }
        }
    }

    private fun startTranslationPipeline() {
        finalTranslationChannel?.close()
        val channel = Channel<TranslationRequest>(capacity = Channel.UNLIMITED)
        finalTranslationChannel = channel
        // Single ordered consumer guarantees finalized subtitles and saved history
        // never land out of chronological order even when latencies vary.
        workerScope.launch {
            for (req in channel) {
                try {
                    translateSnapshot(req)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w(TAG, "Final translation failed", t)
                }
            }
        }
    }

    // Publishes app RAM / CPU and free device RAM into runtime state every 2s
    // strictly on Dispatchers.IO so Debug.getMemoryInfo() and /proc/self/stat
    // never block the Main thread.
    private fun startMetricsLoop() {
        serviceScope.launch(Dispatchers.IO) {
            var prevTicks = AppMetrics.readCpuTicks()
            var prevTimeMs = SystemClock.elapsedRealtime()
            while (captionSessionActive.get()) {
                val ramMb = AppMetrics.appRamMb()
                val freeMb = AppMetrics.deviceFreeMb(this@CaptionForegroundService)
                app.container.runtimeStore.update {
                    it.copy(appRamMb = ramMb, deviceFreeMb = freeMb)
                }
                delay(2000)
                val nowTicks = AppMetrics.readCpuTicks()
                val nowTimeMs = SystemClock.elapsedRealtime()
                val pct = AppMetrics.cpuPercent(prevTicks, prevTimeMs, nowTicks, nowTimeMs)
                if (pct >= 0) {
                    app.container.runtimeStore.update { it.copy(appCpuPct = pct) }
                }
                prevTicks = nowTicks
                prevTimeMs = nowTimeMs
            }
        }
    }

    private fun observeEngineStatus(statusFlow: StateFlow<RecognitionStatus>) {
        engineStatusJob?.cancel()
        engineStatusJob = serviceScope.launch {
            statusFlow.collectLatest { status ->
                app.container.runtimeStore.update { it.copy(status = status) }
            }
        }
    }

    private fun observeOverlayUpdates() {
        serviceScope.launch {
            combine(
                app.container.runtimeStore.state,
                app.container.settingsRepository.settingsFlow,
                overlayReady
            ) { runtime, settings, _ -> runtime to settings }
                .collectLatest { (runtime, settings) ->
                    val overlay = overlayController ?: return@collectLatest
                    overlay.update(buildOverlayUi(runtime, settings))
                }
        }
    }

    private fun buildOverlayUi(
        runtime: CaptionRuntimeState,
        settings: CaptionSettings
    ) = OverlayUiState(
        originalText = overlayDisplayOriginalText(runtime),
        translatedText = runtime.translatedText.ifBlank { runtime.originalText },
        transcriptText = overlayDisplayTranscriptText(runtime),
        livePartialText = overlayActivePartialText(runtime),
        status = runtime.status,
        statusDetail = runtime.lastError,
        textSizeSp = settings.textSizeSp,
        opacity = settings.overlayOpacity,
        showOriginal = settings.showOriginal,
        minimized = settings.overlayMinimized,
        sourceCode = settings.sourceLanguageCode,
        targetCode = settings.targetLanguageCode,
        translationEnabled = settings.translationEnabled,
        statsText = overlayStatsText(runtime),
        themeId = settings.overlayThemeId,
        fontId = settings.overlayFontId,
        widthPercent = settings.overlayWidthPercent,
        maxLines = settings.overlayMaxLines,
        textAlignment = settings.overlayTextAlignment,
        boldText = settings.overlayBoldText,
        textOutline = settings.overlayTextOutline,
        cornerRadiusDp = settings.overlayCornerRadiusDp,
        originalAbove = settings.overlayOriginalAbove,
        captionClearTimeoutSec = settings.captionClearTimeoutSec,
        autoHideControls = settings.overlayAutoHideControls,
        locked = settings.overlayLocked,
        positionPreset = settings.overlayPositionPreset,
        recentCues = runtime.transcriptLines
            .mapNotNull { it.translatedText.trim().takeIf { t -> t.isNotEmpty() } }
            .takeLast(4),
        lastActivityAtMs = runtime.transcriptLines.lastOrNull()?.id ?: 0L,
        uiLanguageCode = app.container.uiLocalization.state.value.resolvedLanguageCode
    )

    private fun overlayStatsText(runtime: CaptionRuntimeState): String {
        val parts = mutableListOf<String>()
        runtime.lastLatencyMs?.let { parts.add("Latency $it ms") }
        if (runtime.appCpuPct >= 0) parts.add("CPU ${runtime.appCpuPct}%")
        if (runtime.appRamMb > 0) parts.add("RAM ${runtime.appRamMb} MB")
        if (runtime.deviceFreeMb > 0) {
            parts.add("Free " + String.format(Locale.US, "%.1f GB", runtime.deviceFreeMb / 1024f))
        }
        return parts.joinToString(" · ")
    }

    @Volatile private var lastQueuedKey: String? = null

    private fun queueTranslation(
        text: String,
        lineId: Long,
        isFinal: Boolean = false,
        segmentEndMs: Long? = null
    ) {
        if (isFinal) {
            clauseStabilizer.resetUtterance()
            // Cancel any obsolete in-flight partial preview so final takes priority.
            previewTranslationJob?.cancel()
            val key = "$lineId|$text|final"
            if (key == lastQueuedKey) return
            lastQueuedKey = key
            val request = TranslationRequest(
                text = text,
                lineId = lineId,
                isFinal = true,
                saveHistory = true,
                segmentEndMs = segmentEndMs,
                receivedAtMs = SystemClock.elapsedRealtime()
            )
            finalTranslationChannel?.trySend(request)
        } else {
            val shouldEarlyTranslate = clauseStabilizer.shouldDispatchEarlyTranslation(
                stabilizedPartial = text,
                nowMs = SystemClock.elapsedRealtime()
            )
            // Conflated preview translation on Dispatchers.Default: supersedes any stale
            // preview so long utterances stay fresh without queueing redundant work.
            val prevJob = previewTranslationJob
            previewTranslationJob = serviceScope.launch(Dispatchers.Default) {
                val s = app.container.settingsRepository.settingsFlow.first()
                val directOnly = !s.translationEnabled ||
                    s.sourceLanguageCode.trim().equals(s.targetLanguageCode.trim(), ignoreCase = true)
                if (directOnly || shouldEarlyTranslate) {
                    prevJob?.cancel()
                    val key = "$lineId|$text|preview"
                    if (key != lastQueuedKey) {
                        lastQueuedKey = key
                        translateSnapshot(
                            TranslationRequest(
                                text = text,
                                lineId = lineId,
                                isFinal = false,
                                saveHistory = false
                            )
                        )
                    }
                }
            }
        }
    }

    private suspend fun translateSnapshot(request: TranslationRequest) {
        val captionSettings = app.container.settingsRepository.settingsFlow.first()
        val glossaryEntries = app.container.glossary.list()
        val preGlossaryText = applyGlossary(request.text, glossaryEntries)
        val directOnly = !captionSettings.translationEnabled ||
            captionSettings.sourceLanguageCode.trim()
                .equals(captionSettings.targetLanguageCode.trim(), ignoreCase = true)

        val translateStartMs = SystemClock.elapsedRealtime()
        val rawTranslated = if (directOnly) {
            preGlossaryText
        } else {
            app.container.translationRepository.translate(
                text = preGlossaryText,
                sourceCode = captionSettings.sourceLanguageCode,
                targetCode = captionSettings.targetLanguageCode,
                autoDetect = captionSettings.autoDetectSource && !captionSettings.sttBackend.isOnDevice
            )
        }
        if (rawTranslated.isBlank()) return
        val translateMs = SystemClock.elapsedRealtime() - translateStartMs
        val translatedWithGlossary = applyGlossary(rawTranslated, glossaryEntries)

        val shownAtMs = SystemClock.elapsedRealtime()
        val overallMs = when {
            !request.isFinal -> null
            request.segmentEndMs != null && request.segmentEndMs in 1..shownAtMs ->
                shownAtMs - request.segmentEndMs
            request.receivedAtMs > 0 -> shownAtMs - request.receivedAtMs
            else -> translateMs
        }

        if (captionSessionActive.get()) {
            app.container.runtimeStore.update { state ->
                val current = state.transcriptLines.any { line -> line.id == request.lineId }
                if (request.isFinal || directOnly) {
                    state.copy(
                        lastLatencyMs = overallMs ?: state.lastLatencyMs,
                        translatedText = if (current) translatedWithGlossary else state.translatedText,
                        previewTranslatedText = if (request.isFinal) "" else translatedWithGlossary,
                        transcriptLines = updateTranscriptTranslation(
                            state.transcriptLines,
                            request.lineId,
                            translatedWithGlossary
                        ),
                        status = if (paused) RecognitionStatus.PAUSED else RecognitionStatus.LISTENING
                    )
                } else {
                    state.copy(
                        translatedText = if (current) translatedWithGlossary else state.translatedText,
                        previewTranslatedText = if (current) translatedWithGlossary else state.previewTranslatedText,
                        status = if (paused) RecognitionStatus.PAUSED else RecognitionStatus.LISTENING
                    )
                }
            }
        }

        if (request.saveHistory && captionSettings.saveHistory) {
            val resolvedSourceLang = captionSettings.sourceLanguageCode.ifBlank { "auto" }
            val resolvedTargetLang = if (directOnly) resolvedSourceLang else captionSettings.targetLanguageCode
            app.container.transcriptHistory.add(
                TranscriptEntry(
                    originalText = request.text,
                    translatedText = translatedWithGlossary,
                    sourceLanguage = resolvedSourceLang,
                    targetLanguage = resolvedTargetLang
                )
            )
        }
    }

    private data class TranslationRequest(
        val text: String,
        val lineId: Long,
        val isFinal: Boolean,
        val saveHistory: Boolean,
        val segmentEndMs: Long? = null,
        val receivedAtMs: Long = 0
    )

    private fun showOverlay() {
        if (overlayController != null) return
        serviceScope.launch {
            val settings = app.container.settingsRepository.settingsFlow.first()
            overlayController = OverlayController(
                context = this@CaptionForegroundService,
                scope = serviceScope,
                settingsRepository = app.container.settingsRepository,
                onPauseResume = { togglePause() },
                onClose = { stopFlow() },
                onToggleMinimize = { toggleMinimized() },
                onToggleLock = { locked -> setOverlayLocked(locked) },
                uiStrings = { app.container.uiLocalization.latestStrings() }
            ).apply {
                show(settings.overlayX, settings.overlayY, settings.overlayWidthDp, settings.overlayHeightDp)
            }
            val runtime = app.container.runtimeStore.state.value
            overlayController?.update(buildOverlayUi(runtime, settings))
            overlayReady.value = overlayReady.value + 1
        }
    }

    private fun togglePause() {
        paused = !paused
        if (paused) speechEngine?.pause() else speechEngine?.resume()
        app.container.runtimeStore.update {
            it.copy(
                paused = paused,
                status = if (paused) RecognitionStatus.PAUSED else RecognitionStatus.LISTENING
            )
        }
        QuickCaptionTileService.requestRefresh(this)
    }

    private fun toggleMinimized() {
        serviceScope.launch {
            app.container.settingsRepository.update { it.copy(overlayMinimized = !it.overlayMinimized) }
        }
    }

    private fun setOverlayLocked(locked: Boolean) {
        serviceScope.launch {
            app.container.settingsRepository.update { it.copy(overlayLocked = locked) }
        }
        refreshNotification(locked)
    }

    private fun stopFlow() {
        teardownSession(errorMessage = failureMessage, preserveError = failureMessage != null)
    }

    private fun failAndStop(message: String) {
        failureMessage = message
        teardownSession(errorMessage = message, preserveError = true)
    }

    private fun teardownSession(errorMessage: String?, preserveError: Boolean) {
        captionSessionActive.set(false)
        paused = false
        lastQueuedKey = null
        previewTranslationJob?.cancel()
        previewTranslationJob = null
        engineStatusJob?.cancel()
        engineStatusJob = null
        finalTranslationChannel?.close()
        finalTranslationChannel = null

        val engineToStop = speechEngine
        speechEngine = null

        // Stop audio capture immediately, flush debounced history, and release native ASR
        // engines strictly AFTER stopAndJoin() finishes on the application-lifetime scope
        // (never workerScope, which onDestroy cancels immediately after stopSelf()).
        try { engineToStop?.stop() } catch (_: Throwable) {}
        app.container.appScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                runCatching { app.container.transcriptHistory.flush() }
                engineLifecycleMutex.withLock {
                    try { engineToStop?.stopAndJoin() } catch (_: Throwable) {}
                    if (!captionSessionActive.get()) {
                        runCatching { app.container.localSherpaClient.release() }
                        runCatching { app.container.localTinyAsrClient.release() }
                    }
                }
            }
        }

        releaseMediaProjection()

        overlayController?.hide()
        overlayController = null
        overlayReady.value = 0
        MediaProjectionHolder.clear()

        val resolvedError = errorMessage ?: failureMessage
        failureMessage = null
        app.container.runtimeStore.updateAudioLevel(0f)
        app.container.runtimeStore.update {
            if (!preserveError || resolvedError == null) CaptionRuntimeState()
            else CaptionRuntimeState(status = RecognitionStatus.ERROR, lastError = resolvedError)
        }
        QuickCaptionTileService.requestRefresh(this)

        // Always recreate serviceScope (including after failAndStop) so a subsequent
        // ACTION_START before Android destroys this Service instance works reliably.
        serviceScope.cancel()
        serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseMediaProjection() {
        val cb = projectionCallback
        projectionCallback = null
        val mp = activeMediaProjection
        activeMediaProjection = null
        if (cb != null) {
            try { mp?.unregisterCallback(cb) } catch (_: Throwable) {}
        }
        try { mp?.stop() } catch (_: Throwable) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        if (captionSessionActive.get() || speechEngine != null || overlayController != null) {
            try { teardownSession(errorMessage = null, preserveError = false) } catch (_: Throwable) {}
        }
        workerScope.cancel()
        serviceScope.cancel()
    }

    private fun refreshNotification(overlayLocked: Boolean, translationEnabled: Boolean = true) {
        if (!captionSessionActive.get()) return
        runCatching {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID, buildNotification(overlayLocked, translationEnabled))
        }
    }

    private fun buildNotification(overlayLocked: Boolean, translationEnabled: Boolean = true): Notification {
        createNotificationChannel()
        val openIntent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pauseIntent = PendingIntent.getService(
            this, 2,
            Intent(this, CaptionForegroundService::class.java).apply { action = ACTION_PAUSE_RESUME },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 3,
            Intent(this, CaptionForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val uiStrings = app.container.uiLocalization.latestStrings()
        val statusMsg = when {
            overlayLocked -> uiStrings["Overlay is locked (touch pass-through active)."]
            translationEnabled -> uiStrings["Listening and translating speech."]
            else -> uiStrings["Listening and captioning speech."]
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(uiStrings["Captioning in progress"])
            .setContentText(statusMsg)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pending)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, uiStrings["Pause/Resume"], pauseIntent)

        if (overlayLocked) {
            val unlockIntent = PendingIntent.getService(
                this, 4,
                Intent(this, CaptionForegroundService::class.java).apply { action = ACTION_UNLOCK_OVERLAY },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(android.R.drawable.ic_lock_idle_lock, uiStrings["Unlock overlay"], unlockIntent)
        }

        return builder
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, uiStrings["Stop"], stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "CaptionService"
        const val ACTION_START = "com.siam38.livesubpro.action.START"
        const val ACTION_STOP = "com.siam38.livesubpro.action.STOP"
        const val ACTION_PAUSE_RESUME = "com.siam38.livesubpro.action.PAUSE_RESUME"
        const val ACTION_TOGGLE_MINIMIZE = "com.siam38.livesubpro.action.TOGGLE_MINIMIZE"
        const val ACTION_UNLOCK_OVERLAY = "com.siam38.livesubpro.action.UNLOCK_OVERLAY"
        const val EXTRA_AUDIO_SOURCE = "com.siam38.livesubpro.extra.AUDIO_SOURCE"

        private const val CHANNEL_ID = "caption_channel"
        private const val NOTIF_ID = 2001
    }
}
