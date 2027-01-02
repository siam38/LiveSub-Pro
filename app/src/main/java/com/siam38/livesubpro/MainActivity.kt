package com.siam38.livesubpro

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.siam38.livesubpro.service.CaptionForegroundService
import com.siam38.livesubpro.service.MediaProjectionHolder
import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.speech.RecognitionStatus
import com.siam38.livesubpro.ui.HistoryScreen
import com.siam38.livesubpro.ui.MainScreen
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.MainViewModelFactory
import com.siam38.livesubpro.ui.OnboardingScreen
import com.siam38.livesubpro.ui.components.LegacyMigrationDialogHost
import com.siam38.livesubpro.ui.l10n.UiStringsProvider
import com.siam38.livesubpro.ui.theme.AppMotion
import com.siam38.livesubpro.ui.theme.LiveSubProTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal enum class AppRootStage {
    LOADING,
    ONBOARDING,
    MAIN
}

internal fun resolveAppRootStage(settings: CaptionSettings?): AppRootStage = when {
    settings == null -> AppRootStage.LOADING
    !settings.onboardingComplete -> AppRootStage.ONBOARDING
    else -> AppRootStage.MAIN
}

class MainActivity : ComponentActivity() {

    private var pendingProjectionSource: AudioSource? = null
    private var startCaptionAfterAudioGrant = false
    private var notificationPromptShown = false

    private val openUpdaterSignal = mutableIntStateOf(0)
    private val autoStartSignal = mutableIntStateOf(0)

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val shouldStart = startCaptionAfterAudioGrant
        startCaptionAfterAudioGrant = false
        if (granted && shouldStart) {
            startCaptioning()
        } else if (!granted && shouldStart) {
            (application as LiveSubApp).container.runtimeStore.update {
                it.copy(
                    status = RecognitionStatus.ERROR,
                    lastError = "Microphone permission is required for audio capture. Allow it and try again."
                )
            }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Non-blocking: captioning works even if notification posting is declined.
    }

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val source = pendingProjectionSource ?: AudioSource.SYSTEM
        pendingProjectionSource = null
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            MediaProjectionHolder.set(result.resultCode, result.data!!.clone() as Intent)
            startCaptionService(source)
        } else {
            (application as LiveSubApp).container.runtimeStore.update {
                it.copy(
                    status = RecognitionStatus.ERROR,
                    lastError = "System-audio capture permission was not granted."
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        val app = application as LiveSubApp
        setContent {
            val vm: MainViewModel = viewModel(factory = MainViewModelFactory(app.container, application))
            val vmState by vm.state.collectAsStateWithLifecycle()
            val settings by app.container.settingsRepository.settingsFlow
                .collectAsStateWithLifecycle(initialValue = null)
            val lifecycleOwner = LocalLifecycleOwner.current
            var showHistory by rememberSaveable { mutableStateOf(false) }
            var selectedTab by rememberSaveable { mutableIntStateOf(0) }

            // Re-scan installed legacy packages and permissions whenever returning from Android's uninstall dialog.
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        vm.refreshPermissionState()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            BackHandler(enabled = showHistory) {
                showHistory = false
            }

            val autoStartTick by autoStartSignal
            LaunchedEffect(autoStartTick) {
                if (autoStartTick > 0) {
                    startCaptioning()
                }
            }

            val themeMode = settings?.appThemeMode ?: "system"
            val accentTheme = settings?.appAccentTheme ?: "rose"
            val amoledDark = settings?.amoledDark ?: false
            val darkTheme = when (themeMode.lowercase()) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }

            LaunchedEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            UiStringsProvider(app.container) {
                LiveSubProTheme(
                    themeMode = themeMode,
                    accentTheme = accentTheme,
                    amoledDark = amoledDark
                ) {
                    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                        val rootStage = resolveAppRootStage(settings)
                        AnimatedContent(
                            targetState = rootStage,
                            transitionSpec = {
                                (fadeIn(AppMotion.effectsSpring()) + scaleIn(
                                    initialScale = 0.97f,
                                    animationSpec = AppMotion.spatialSpring()
                                )) togetherWith fadeOut(AppMotion.effectsSpring())
                            },
                            label = "launchStageTransition"
                        ) { stage ->
                            when (stage) {
                                AppRootStage.LOADING -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = androidx.compose.ui.Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
                                        ) {
                                            androidx.compose.foundation.Image(
                                                painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_brand_mark),
                                                contentDescription = "KitsuSub",
                                                modifier = Modifier.size(84.dp)
                                            )
                                            androidx.compose.material3.Text(
                                                text = "KitsuSub",
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                        }
                                    }
                                }
                                AppRootStage.ONBOARDING -> {
                                    OnboardingScreen(
                                        viewModel = vm,
                                        onRequestAudioPermission = { requestAudioPermission(startAfterGrant = false) },
                                        onOpenOverlaySettings = { vm.openOverlayPermissionSettings(this@MainActivity) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    // Show professional rebrand apology & uninstall flow BEFORE onboarding
                                    // whenever any predecessor app (LiveSub Pro / LiveCaptionN) is detected.
                                    if (vmState.legacyAppsInstalled.isNotEmpty() && !vmState.legacyUninstallDismissed) {
                                        LegacyMigrationDialogHost(
                                            legacyApps = vmState.legacyAppsInstalled,
                                            isPreOnboarding = true,
                                            onUninstallPackage = { pkg -> vm.requestUninstallLegacyApp(this@MainActivity, pkg) },
                                            onDismiss = { vm.dismissLegacyUninstallPrompt() }
                                        )
                                    }
                                }
                                AppRootStage.MAIN -> {
                                    AnimatedContent(
                                        targetState = showHistory,
                                        transitionSpec = {
                                            if (targetState) {
                                                (slideInHorizontally(AppMotion.spatialSpring()) { it / 5 } +
                                                    fadeIn(AppMotion.effectsSpring())) togetherWith
                                                    (slideOutHorizontally(AppMotion.snappySpatial()) { -it / 8 } +
                                                        fadeOut(AppMotion.effectsSpring()))
                                            } else {
                                                (slideInHorizontally(AppMotion.spatialSpring()) { -it / 8 } +
                                                    fadeIn(AppMotion.effectsSpring())) togetherWith
                                                    (slideOutHorizontally(AppMotion.snappySpatial()) { it / 5 } +
                                                        fadeOut(AppMotion.effectsSpring()))
                                            }
                                        },
                                        label = "mainHistoryTransition",
                                        modifier = Modifier.fillMaxSize()
                                    ) { showingHistory ->
                                        if (showingHistory) {
                                            HistoryScreen(
                                                historyStore = app.container.transcriptHistory,
                                                onBack = { showHistory = false },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            MainScreen(
                                                viewModel = vm,
                                                onRequestAudioPermission = { requestAudioPermission(startAfterGrant = false) },
                                                onStart = { startCaptioning() },
                                                onStop = { stopCaptionService() },
                                                onOpenOverlaySettings = { vm.openOverlayPermissionSettings(this@MainActivity) },
                                                onHistory = { showHistory = true },
                                                openUpdaterSignal = openUpdaterSignal.intValue,
                                                selectedTab = selectedTab,
                                                onSelectTab = { selectedTab = it },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_OPEN_UPDATER, false)) {
            intent.removeExtra(EXTRA_OPEN_UPDATER)
            openUpdaterSignal.intValue = openUpdaterSignal.intValue + 1
        }
        if (intent.getBooleanExtra(EXTRA_AUTO_START_CAPTIONS, false)) {
            intent.removeExtra(EXTRA_AUTO_START_CAPTIONS)
            autoStartSignal.intValue = autoStartSignal.intValue + 1
        }
    }

    private fun requestAudioPermission(startAfterGrant: Boolean) {
        startCaptionAfterAudioGrant = startAfterGrant
        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun maybeRequestNotificationPermission() {
        if (notificationPromptShown || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPromptShown = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun startCaptioning() {
        val app = application as LiveSubApp
        lifecycleScope.launch {
            if (!Settings.canDrawOverlays(this@MainActivity)) {
                app.container.runtimeStore.update {
                    it.copy(
                        status = RecognitionStatus.ERROR,
                        lastError = "Overlay permission is required. Enable it in system settings and try again."
                    )
                }
                return@launch
            }

            // Both Microphone and System Audio (AudioPlaybackCapture) require RECORD_AUDIO.
            val hasMic = ContextCompat.checkSelfPermission(
                this@MainActivity, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) {
                requestAudioPermission(startAfterGrant = true)
                return@launch
            }

            maybeRequestNotificationPermission()

            val settings = app.container.settingsRepository.settingsFlow.first()
            when (settings.audioSource) {
                AudioSource.SYSTEM -> {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        app.container.runtimeStore.update {
                            it.copy(
                                status = RecognitionStatus.ERROR,
                                lastError = "System audio capture requires Android 10 (API 29) or newer. Switch to Microphone mode."
                            )
                        }
                        return@launch
                    }
                    val mpManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    val captureIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        mpManager.createScreenCaptureIntent(
                            MediaProjectionConfig.createConfigForDefaultDisplay()
                        )
                    } else {
                        mpManager.createScreenCaptureIntent()
                    }
                    pendingProjectionSource = settings.audioSource
                    mediaProjectionLauncher.launch(captureIntent)
                }
                AudioSource.MIC -> {
                    startCaptionService(AudioSource.MIC)
                }
            }
        }
    }

    private fun startCaptionService(audioSource: AudioSource) {
        val intent = Intent(this, CaptionForegroundService::class.java).apply {
            action = CaptionForegroundService.ACTION_START
            putExtra(CaptionForegroundService.EXTRA_AUDIO_SOURCE, audioSource.name)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopCaptionService() {
        val intent = Intent(this, CaptionForegroundService::class.java).apply {
            action = CaptionForegroundService.ACTION_STOP
        }
        try {
            startService(intent)
        } catch (_: IllegalStateException) {
            stopService(Intent(this, CaptionForegroundService::class.java))
        }
    }

    companion object {
        const val EXTRA_OPEN_UPDATER = "com.siam38.livesubpro.extra.OPEN_UPDATER"
        const val EXTRA_AUTO_START_CAPTIONS = "com.siam38.livesubpro.extra.AUTO_START_CAPTIONS"
    }
}
