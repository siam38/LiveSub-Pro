package com.siam38.livesubpro.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.siam38.livesubpro.data.SettingsRepository
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.speech.RecognitionStatus
import com.siam38.livesubpro.ui.l10n.UiStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Broadcast-grade floating subtitle dock:
 * - Auto-fades and clears idle subtitles after configurable silence timeout so quiet video
 *   scenes never stay stuck displaying the last spoken sentence.
 * - Supports 0%..100% opacity (including true borderless outline-only cinema captions),
 *   width percentage, alignment, max lines, corner radius, bold/outline toggles, and
 *   original-above/below bilingual stacking.
 * - Tap-to-reveal auto-hiding compact toolbar with A-/A+ quick sizing, bilingual CC toggle,
 *   scroll-back history peek (tap a recent line to copy), pass-through touch lock, minimize,
 *   pause/resume, and close.
 */
class OverlayController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val settingsRepository: SettingsRepository,
    private val onPauseResume: () -> Unit,
    private val onClose: () -> Unit,
    private val onToggleMinimize: () -> Unit,
    private val onToggleLock: (Boolean) -> Unit = {},
    private val uiStrings: () -> UiStrings = { UiStrings.EMPTY }
) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = context.resources.displayMetrics.density
    private val mainHandler = Handler(Looper.getMainLooper())

    private var root: FrameLayout? = null
    private var container: LinearLayout? = null
    private var controlsContainer: LinearLayout? = null
    private var liveDot: View? = null
    private var langChip: TextView? = null
    private var statusText: TextView? = null
    private var statsText: TextView? = null
    private var historyPanel: LinearLayout? = null
    private var subtitleStack: LinearLayout? = null
    private var originalText: TextView? = null
    private var translatedText: TextView? = null
    private var idleHintPill: TextView? = null
    private var pauseButton: ImageButton? = null
    private var lockButton: ImageButton? = null
    private var minButton: ImageButton? = null
    private var closeButton: ImageButton? = null
    private var ccChip: TextView? = null
    private var historyChip: TextView? = null
    private var resizeHandle: View? = null
    private var params: WindowManager.LayoutParams? = null

    private var controlsVisible = false
    private var historyExpanded = false
    private val idleTracker = IdleSubtitleTracker()
    private var isFadingOutIdle = false
    private var currentTimeoutSec = 3
    private var currentAutoHideControls = true
    private var currentLocked = false
    private var lastAppliedPositionPreset: String? = null
    private var lastAppliedWidthPercent: Int = -1
    private var lastOriginalAbove: Boolean? = null

    private var lastRenderKey: String? = null
    private var lastFontKey: String? = null
    private var cachedTypeface: Typeface? = null
    private var lastScreenWidth: Int = 0
    private var lastScreenHeight: Int = 0
    private var latestUi: OverlayUiState? = null

    private val hideControlsRunnable = Runnable {
        if (currentAutoHideControls && !historyExpanded) {
            setControlsVisible(false)
        }
    }

    private val clearIdleSubtitleRunnable = Runnable {
        val ui = latestUi ?: return@Runnable
        if (currentTimeoutSec <= 0) return@Runnable
        val elapsed = SystemClock.elapsedRealtime() - idleTracker.lastActivityElapsedMs
        if (elapsed >= currentTimeoutSec * 1000L - 100L &&
            ui.status != RecognitionStatus.ERROR
        ) {
            fadeOutIdleSubtitle()
        }
    }

    fun show(initialX: Int, initialY: Int, widthDp: Int, heightDp: Int) {
        if (root != null) return
        showInternal(initialX, initialY, widthDp, heightDp)
    }

    private fun showInternal(
        initialX: Int,
        initialY: Int,
        widthDp: Int,
        @Suppress("UNUSED_PARAMETER") heightDp: Int
    ) {
        val metrics = context.resources.displayMetrics
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels
        lastScreenWidth = screenW
        lastScreenHeight = screenH

        val minW = (CaptionSettings.MIN_OVERLAY_WIDTH_DP * density).roundToInt()
        val maxW = (screenW - dp(12)).coerceAtLeast(minW)
        val clampedW = (widthDp * density).roundToInt().coerceIn(minW, maxW)

        val isUnset = initialX == CaptionSettings.UNSET_POSITION || initialY == CaptionSettings.UNSET_POSITION
        val rawX = if (isUnset) (screenW - clampedW) / 2 else initialX
        val rawY = if (isUnset) presetY("bottom", screenH) else initialY
        val clampedX = clampX(rawX, clampedW, screenW)
        val clampedY = clampY(rawY, screenH)

        val p = WindowManager.LayoutParams(
            clampedW,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = clampedX
            y = clampedY
        }
        params = p

        val frame = FrameLayout(context)

        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.argb(190, 13, 15, 20))
                setStroke(dp(1), Color.argb(45, 255, 255, 255))
            }
            setPadding(dp(16), dp(10), dp(16), dp(12))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            setOnTouchListener(DragTouchListener())
            setOnClickListener {
                if (!currentLocked) {
                    setControlsVisible(!controlsVisible)
                }
            }
        }
        container = box

        // Controls dock (2 compact rows: primary actions + quick typography/history pills)
        val controlsWrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(8)) }
        }

        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.argb(180, 18, 22, 30))
                setStroke(dp(1), Color.argb(40, 255, 255, 255))
            }
            setPadding(dp(10), dp(4), dp(6), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        liveDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#22C55E"))
                setSize(dp(8), dp(8))
            }
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { setMargins(0, 0, dp(7), 0) }
        }
        langChip = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        statusText = TextView(context).apply {
            setTextColor(Color.argb(210, 226, 232, 240))
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        pauseButton = makeIconButton(android.R.drawable.ic_media_pause, uiStrings()["Pause captioning"]) {
            scheduleControlsAutoHide()
            onPauseResume()
        }
        lockButton = makeIconButton(android.R.drawable.ic_lock_idle_lock, uiStrings()["Lock overlay"]) {
            setControlsVisible(false)
            onToggleLock(true)
        }
        minButton = makeIconButton(android.R.drawable.arrow_down_float, uiStrings()["Minimize overlay"]) {
            scheduleControlsAutoHide()
            onToggleMinimize()
        }
        closeButton = makeIconButton(android.R.drawable.ic_menu_close_clear_cancel, uiStrings()["Close overlay"]) {
            onClose()
        }
        topBar.addView(liveDot)
        topBar.addView(langChip)
        topBar.addView(statusText)
        topBar.addView(pauseButton)
        topBar.addView(lockButton)
        topBar.addView(minButton)
        topBar.addView(closeButton)
        controlsWrapper.addView(topBar)

        // Quick subtitle strip: A- | A+ | CC (Bilingual) | Recent cues | Stats
        val quickRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(6), 0, 0) }
        }
        quickRow.addView(makeChip("A-") {
            scheduleControlsAutoHide()
            scope.launch {
                settingsRepository.update { it.copy(textSizeSp = (it.textSizeSp - 2f).coerceIn(12f, 40f)) }
            }
        })
        quickRow.addView(makeChip("A+") {
            scheduleControlsAutoHide()
            scope.launch {
                settingsRepository.update { it.copy(textSizeSp = (it.textSizeSp + 2f).coerceIn(12f, 40f)) }
            }
        })
        ccChip = makeChip("CC") {
            scheduleControlsAutoHide()
            scope.launch {
                settingsRepository.update { it.copy(showOriginal = !it.showOriginal) }
            }
        }
        quickRow.addView(ccChip)
        historyChip = makeChip("Recent") {
            historyExpanded = !historyExpanded
            updateHistoryPanel(latestUi?.recentCues.orEmpty())
            if (!historyExpanded) scheduleControlsAutoHide()
        }
        quickRow.addView(historyChip)

        statsText = TextView(context).apply {
            setTextColor(Color.argb(185, 203, 213, 225))
            textSize = 10f
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        quickRow.addView(statsText)
        controlsWrapper.addView(quickRow)

        // Expandable scroll-back panel (last 4 cues; tap to copy)
        historyPanel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.argb(190, 10, 12, 18))
                setStroke(dp(1), Color.argb(35, 255, 255, 255))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(6), 0, 0) }
        }
        controlsWrapper.addView(historyPanel)

        controlsContainer = controlsWrapper
        box.addView(controlsWrapper)

        // Subtle minimal live indicator shown only when idle/silent & cleared
        idleHintPill = TextView(context).apply {
            setTextColor(Color.argb(185, 226, 232, 240))
            textSize = 11f
            gravity = Gravity.CENTER
            letterSpacing = 0.04f
            visibility = View.GONE
            setPadding(dp(10), dp(3), dp(10), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        box.addView(idleHintPill)

        // Subtitle lines stack (supports dynamic Original-above vs Translation-above order)
        val stack = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        originalText = TextView(context).apply {
            setTextColor(Color.argb(210, 255, 255, 255))
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1.06f)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.START
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(2), 0, dp(3)) }
        }

        translatedText = TextView(context).apply {
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setLineSpacing(dp(3).toFloat(), 1.12f)
            maxLines = 3
            // START ellipsize keeps the newest trailing words visible on long lines.
            ellipsize = TextUtils.TruncateAt.START
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        stack.addView(originalText)
        stack.addView(translatedText)
        subtitleStack = stack
        box.addView(stack)

        frame.addView(box)

        resizeHandle = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(200, 255, 255, 255))
                setStroke(dp(1), Color.argb(140, 0, 0, 0))
            }
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16)).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                setMargins(0, 0, dp(6), dp(6))
            }
            setOnTouchListener(ResizeTouchListener())
        }
        frame.addView(resizeHandle)

        root = frame
        try {
            wm.addView(frame, p)
        } catch (t: Throwable) {
            root = null
            params = null
            throw t
        }
    }

    fun update(ui: OverlayUiState) {
        val view = root ?: return
        val lp = params ?: return
        latestUi = ui
        currentTimeoutSec = ui.captionClearTimeoutSec
        currentAutoHideControls = ui.autoHideControls

        // Apply pass-through touch lock state cleanly
        if (currentLocked != ui.locked) {
            currentLocked = ui.locked
            if (ui.locked) {
                lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                setControlsVisible(false)
            } else {
                lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            }
            try { wm.updateViewLayout(view, lp) } catch (_: Throwable) {}
        }

        val metrics = context.resources.displayMetrics
        val screenChanged = metrics.widthPixels != lastScreenWidth || metrics.heightPixels != lastScreenHeight
        val widthChanged = ui.widthPercent != lastAppliedWidthPercent
        val presetChanged = ui.positionPreset != "custom" && ui.positionPreset != lastAppliedPositionPreset

        if (screenChanged || widthChanged || presetChanged) {
            lastScreenWidth = metrics.widthPixels
            lastScreenHeight = metrics.heightPixels
            lastAppliedWidthPercent = ui.widthPercent
            val minW = (CaptionSettings.MIN_OVERLAY_WIDTH_DP * density).roundToInt()
            val maxW = (metrics.widthPixels - dp(12)).coerceAtLeast(minW)
            val targetW = if (ui.minimized) {
                (metrics.widthPixels * 0.56f).roundToInt().coerceIn(minW, maxW)
            } else {
                (metrics.widthPixels * (ui.widthPercent.coerceIn(60, 100) / 100f)).roundToInt().coerceIn(minW, maxW)
            }
            lp.width = targetW
            if (presetChanged) {
                lastAppliedPositionPreset = ui.positionPreset
                lp.x = clampX((metrics.widthPixels - targetW) / 2, targetW, metrics.widthPixels)
                lp.y = clampY(presetY(ui.positionPreset, metrics.heightPixels), metrics.heightPixels)
            } else {
                lp.x = clampX(lp.x, lp.width, metrics.widthPixels)
                lp.y = clampY(lp.y, metrics.heightPixels)
            }
            try { wm.updateViewLayout(view, lp) } catch (_: Throwable) {}
        }

        val theme = OverlayThemeCatalog.find(ui.themeId)
        val font = OverlayFontCatalog.find(ui.fontId)
        val s = uiStrings()
        val display = computeOverlayTextDisplay(ui)

        val renderKey = listOf(
            display.translatedText, display.showOriginal, display.originalText,
            display.livePartialText, ui.lastActivityAtMs, ui.status.name, ui.statusDetail.orEmpty(),
            ui.minimized, ui.textSizeSp, ui.opacity, ui.themeId, ui.fontId,
            ui.sourceCode, ui.targetCode, ui.statsText, ui.widthPercent, ui.maxLines,
            ui.textAlignment, ui.boldText, ui.textOutline, ui.cornerRadiusDp,
            ui.originalAbove, ui.captionClearTimeoutSec, ui.autoHideControls,
            ui.locked, ui.positionPreset, ui.uiLanguageCode, ui.recentCues.size
        ).joinToString("|")
        if (renderKey == lastRenderKey) return
        lastRenderKey = renderKey

        // Apply bilingual stacking order
        if (lastOriginalAbove != ui.originalAbove) {
            lastOriginalAbove = ui.originalAbove
            subtitleStack?.let { stack ->
                stack.removeAllViews()
                if (ui.originalAbove) {
                    stack.addView(originalText)
                    stack.addView(translatedText)
                } else {
                    stack.addView(translatedText)
                    stack.addView(originalText)
                }
            }
        }

        // Update controls bar state
        val listening = ui.status == RecognitionStatus.LISTENING || ui.status == RecognitionStatus.PROCESSING
        val dotColor = when {
            ui.status == RecognitionStatus.PAUSED -> Color.parseColor("#F59E0B")
            ui.status == RecognitionStatus.ERROR -> Color.parseColor("#EF4444")
            listening -> Color.parseColor("#22C55E")
            else -> Color.argb(160, 255, 255, 255)
        }
        (liveDot?.background as? GradientDrawable)?.setColor(dotColor)

        langChip?.text = "${ui.sourceCode.uppercase()} → ${ui.targetCode.uppercase()}  "
        val detail = ui.statusDetail?.trim().orEmpty()
        statusText?.text = buildString {
            append(s[ui.status.displayName])
            if (detail.isNotEmpty()) {
                append(" · ")
                append(detail)
            }
        }
        statsText?.text = ui.statsText
        pauseButton?.contentDescription = if (ui.status == RecognitionStatus.PAUSED) s["Resume captioning"] else s["Pause captioning"]
        pauseButton?.setImageResource(
            if (ui.status == RecognitionStatus.PAUSED) android.R.drawable.ic_media_play
            else android.R.drawable.ic_media_pause
        )
        minButton?.contentDescription = if (ui.minimized) s["Maximize overlay"] else s["Minimize overlay"]
        minButton?.setImageResource(
            if (ui.minimized) android.R.drawable.arrow_up_float
            else android.R.drawable.arrow_down_float
        )
        updateChipHighlight(ccChip, ui.showOriginal)
        updateChipHighlight(historyChip, historyExpanded)
        if (historyExpanded) updateHistoryPanel(ui.recentCues)

        // Typography & outline shadow
        val fontKey = "${ui.fontId}|${ui.boldText}"
        if (lastFontKey != fontKey || cachedTypeface == null) {
            lastFontKey = fontKey
            cachedTypeface = Typeface.create(
                font.typeface,
                if (ui.boldText) Typeface.BOLD else Typeface.NORMAL
            )
        }
        val textGravity = when (ui.textAlignment.lowercase()) {
            "left" -> Gravity.START
            "right" -> Gravity.END
            else -> Gravity.CENTER_HORIZONTAL
        }

        val isWaitingForFirstTranslation = display.translatedText == "…" && display.livePartialText.isNotEmpty()
        val effectiveOriginalLine = when {
            display.showOriginal -> display.originalText
            isWaitingForFirstTranslation -> display.livePartialText
            else -> ""
        }
        val hasRealSubtitle = display.translatedText != "…" || effectiveOriginalLine.isNotEmpty()
        val contentKey = "${ui.lastActivityAtMs}|${display.translatedText}|$effectiveOriginalLine"

        val idleDecision = idleTracker.onUpdate(
            hasRealSubtitle = hasRealSubtitle,
            contentKey = contentKey,
            timeoutSec = ui.captionClearTimeoutSec,
            status = ui.status,
            nowElapsedMs = SystemClock.elapsedRealtime()
        )
        if (idleDecision.shouldFadeIn || (!idleDecision.clearedForSilence && isFadingOutIdle && idleDecision.timerAction == IdleTimerAction.SCHEDULE)) {
            isFadingOutIdle = false
            subtitleStack?.animate()?.cancel()
            subtitleStack?.alpha = 0f
            subtitleStack?.visibility = View.VISIBLE
            subtitleStack?.animate()?.alpha(1f)?.setDuration(160)?.start()
        }
        when (idleDecision.timerAction) {
            IdleTimerAction.SCHEDULE -> {
                isFadingOutIdle = false
                scheduleIdleClearDelay(idleDecision.scheduleDelayMs)
            }
            IdleTimerAction.CANCEL -> {
                isFadingOutIdle = false
                mainHandler.removeCallbacks(clearIdleSubtitleRunnable)
            }
            IdleTimerAction.FADE_NOW -> {
                mainHandler.removeCallbacks(clearIdleSubtitleRunnable)
                fadeOutIdleSubtitle()
            }
            IdleTimerAction.KEEP -> Unit
        }
        val isSubtitleCleared = idleDecision.clearedForSilence

        // Apply surface opacity & border (0% opacity hides box chrome for true outline-only broadcast captions)
        val effectiveOpacity = if (ui.themeId == "borderless") {
            ui.opacity.coerceIn(0f, 0.35f)
        } else {
            ui.opacity.coerceIn(0f, 1f)
        }
        val boxBgAlpha = if (isSubtitleCleared && !controlsVisible && detail.isEmpty()) {
            // Subtle unobtrusive presence when silent
            (effectiveOpacity * 90f).roundToInt().coerceIn(0, 95)
        } else {
            (effectiveOpacity * 255f).roundToInt()
        }
        val strokeAlpha = if (boxBgAlpha < 20 && !controlsVisible) 0 else if (theme.isLightSurface) 40 else 50
        (container?.background as? GradientDrawable)?.apply {
            cornerRadius = dp(ui.cornerRadiusDp.coerceIn(0, 28)).toFloat()
            setColor(
                Color.argb(
                    boxBgAlpha,
                    Color.red(theme.backgroundRgb),
                    Color.green(theme.backgroundRgb),
                    Color.blue(theme.backgroundRgb)
                )
            )
            setStroke(
                if (strokeAlpha > 0) dp(1) else 0,
                Color.argb(strokeAlpha, Color.red(theme.textRgb), Color.green(theme.textRgb), Color.blue(theme.textRgb))
            )
        }

        val shadowRadius = if (ui.textOutline && !theme.isLightSurface) {
            if (effectiveOpacity < 0.25f) 7.5f else 4.5f
        } else 0f
        val shadowColor = if (ui.textOutline && !theme.isLightSurface) Color.BLACK else Color.TRANSPARENT

        // Render either cleared-idle state, paused/error state, or live subtitle text
        val showErrorDetail = ui.status == RecognitionStatus.ERROR && detail.isNotEmpty()
        if (isSubtitleCleared && !showErrorDetail) {
            subtitleStack?.visibility = View.GONE
            if (ui.status == RecognitionStatus.PAUSED) {
                idleHintPill?.text = "${s["Paused"]} · ${ui.sourceCode.uppercase()} → ${ui.targetCode.uppercase()}"
                idleHintPill?.alpha = 0.85f
                idleHintPill?.visibility = View.VISIBLE
            } else if (controlsVisible) {
                idleHintPill?.text = s["Listening"]
                idleHintPill?.alpha = 0.85f
                idleHintPill?.visibility = View.VISIBLE
            } else {
                // Keep a whisper-quiet minimal live indicator when silent instead of stale captions
                idleHintPill?.text = "• ${ui.sourceCode.uppercase()} → ${ui.targetCode.uppercase()}"
                idleHintPill?.alpha = 0.45f
                idleHintPill?.visibility = View.VISIBLE
            }
            return
        }

        idleHintPill?.visibility = View.GONE
        subtitleStack?.visibility = View.VISIBLE
        if (subtitleStack?.alpha == 0f && !isFadingOutIdle) subtitleStack?.alpha = 1f

        if (effectiveOriginalLine.isNotEmpty() && !ui.minimized) {
            originalText?.apply {
                setTextColor(theme.secondaryTextRgb)
                typeface = font.typeface
                textSize = display.originalTextSizeSp
                gravity = textGravity
                setShadowLayer(shadowRadius * 0.8f, 0f, 1.2f, shadowColor)
                if (text.toString() != effectiveOriginalLine) text = effectiveOriginalLine
                visibility = View.VISIBLE
            }
        } else {
            originalText?.visibility = View.GONE
        }

        val heroLine = when {
            showErrorDetail -> detail
            display.translatedText != "…" -> display.translatedText
            detail.isNotEmpty() && effectiveOriginalLine.isEmpty() -> detail
            else -> ""
        }

        if (heroLine.isNotEmpty()) {
            translatedText?.apply {
                setTextColor(theme.textRgb)
                typeface = cachedTypeface
                gravity = textGravity
                textSize = if (showErrorDetail || (heroLine == detail && detail.isNotEmpty())) {
                    (display.translatedTextSizeSp * 0.74f).coerceAtLeast(13f)
                } else {
                    display.translatedTextSizeSp
                }
                maxLines = if (ui.minimized) 1 else ui.maxLines.coerceIn(1, 4)
                setShadowLayer(shadowRadius, 0f, 1.8f, shadowColor)
                if (text.toString() != heroLine) text = heroLine
                visibility = View.VISIBLE
            }
        } else {
            translatedText?.visibility = View.GONE
        }
    }

    private fun scheduleIdleClearDelay(delayMs: Long) {
        mainHandler.removeCallbacks(clearIdleSubtitleRunnable)
        if (delayMs > 0L) {
            mainHandler.postDelayed(clearIdleSubtitleRunnable, delayMs)
        }
    }

    private fun fadeOutIdleSubtitle() {
        val stack = subtitleStack ?: return
        if (idleTracker.clearedForSilence || isFadingOutIdle) return
        isFadingOutIdle = true
        stack.animate().cancel()
        stack.animate()
            .alpha(0f)
            .setDuration(280)
            .withEndAction {
                if (isFadingOutIdle) {
                    isFadingOutIdle = false
                    idleTracker.onFadeOutCompleted()
                    lastRenderKey = null
                    latestUi?.let { update(it) }
                }
            }
            .start()
    }

    private fun updateHistoryPanel(cues: List<String>) {
        val panel = historyPanel ?: return
        if (!historyExpanded) {
            panel.visibility = View.GONE
            return
        }
        panel.removeAllViews()
        if (cues.isEmpty()) {
            panel.addView(TextView(context).apply {
                text = uiStrings()["No transcripts yet"]
                setTextColor(Color.argb(170, 203, 213, 225))
                textSize = 11f
                setPadding(dp(4), dp(4), dp(4), dp(4))
            })
        } else {
            cues.takeLast(4).forEach { cue ->
                panel.addView(TextView(context).apply {
                    text = cue
                    setTextColor(Color.argb(235, 241, 245, 249))
                    textSize = 12f
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    setOnClickListener {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("LiveSub Pro", cue))
                        Toast.makeText(context, uiStrings()["Copied"], Toast.LENGTH_SHORT).show()
                    }
                })
            }
        }
        panel.visibility = View.VISIBLE
    }

    private fun setControlsVisible(visible: Boolean) {
        controlsVisible = visible
        if (!visible) historyExpanded = false
        controlsContainer?.visibility = if (visible) View.VISIBLE else View.GONE
        historyPanel?.visibility = if (visible && historyExpanded) View.VISIBLE else View.GONE
        resizeHandle?.visibility = if (visible && !currentLocked) View.VISIBLE else View.GONE
        mainHandler.removeCallbacks(hideControlsRunnable)
        if (visible && currentAutoHideControls) scheduleControlsAutoHide()
        lastRenderKey = null
        latestUi?.let { update(it) }
    }

    private fun scheduleControlsAutoHide() {
        mainHandler.removeCallbacks(hideControlsRunnable)
        if (currentAutoHideControls && !historyExpanded) {
            mainHandler.postDelayed(hideControlsRunnable, 4000)
        }
    }

    fun hide() {
        mainHandler.removeCallbacks(hideControlsRunnable)
        mainHandler.removeCallbacks(clearIdleSubtitleRunnable)
        subtitleStack?.animate()?.cancel()
        root?.let { view ->
            try { wm.removeViewImmediate(view) } catch (_: Throwable) { }
        }
        root = null
        params = null
        container = null
        controlsContainer = null
        liveDot = null
        langChip = null
        statusText = null
        statsText = null
        historyPanel = null
        subtitleStack = null
        originalText = null
        translatedText = null
        idleHintPill = null
        pauseButton = null
        lockButton = null
        minButton = null
        closeButton = null
        ccChip = null
        historyChip = null
        resizeHandle = null
        lastRenderKey = null
        lastFontKey = null
        cachedTypeface = null
        lastAppliedPositionPreset = null
        lastAppliedWidthPercent = -1
        lastOriginalAbove = null
        idleTracker.reset()
        isFadingOutIdle = false
        latestUi = null
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private fun presetY(preset: String, screenH: Int): Int = when (preset.lowercase()) {
        "top" -> (screenH * 0.09f).roundToInt()
        "middle" -> (screenH * 0.44f).roundToInt()
        else -> (screenH * 0.74f).roundToInt()
    }

    private fun clampX(x: Int, width: Int, screenW: Int): Int {
        val margin = dp(6)
        val maxX = (screenW - width - margin).coerceAtLeast(margin)
        return x.coerceIn(margin, maxX)
    }

    private fun clampY(y: Int, screenH: Int): Int {
        val minY = dp(24)
        val maxY = (screenH - dp(68)).coerceAtLeast(minY)
        return y.coerceIn(minY, maxY)
    }

    private fun makeIconButton(iconRes: Int, description: String, onClick: () -> Unit): ImageButton =
        ImageButton(context).apply {
            setImageResource(iconRes)
            contentDescription = description
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(40, 255, 255, 255))
            }
            setPadding(dp(5), dp(5), dp(5), dp(5))
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                setMargins(dp(4), 0, 0, 0)
            }
            setOnClickListener { onClick() }
        }

    private fun makeChip(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.argb(170, 30, 41, 59))
                setStroke(dp(1), Color.argb(60, 255, 255, 255))
            }
            setPadding(dp(9), dp(4), dp(9), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, dp(6), 0) }
            setOnClickListener { onClick() }
        }

    private fun updateChipHighlight(chip: TextView?, active: Boolean) {
        val bg = chip?.background as? GradientDrawable ?: return
        bg.setColor(
            if (active) Color.argb(230, 37, 99, 235)
            else Color.argb(170, 30, 41, 59)
        )
    }

    private inner class DragTouchListener : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f
        private var moved = false

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            if (currentLocked) return false
            val lp = params ?: return false
            val view = root ?: return false
            val screenW = context.resources.displayMetrics.widthPixels
            val screenH = context.resources.displayMetrics.heightPixels

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).roundToInt()
                    val dy = (event.rawY - touchY).roundToInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        moved = true
                        var newX = clampX(startX + dx, lp.width, screenW)
                        val centerX = (screenW - lp.width) / 2
                        if (abs(newX - centerX) < dp(18)) newX = centerX
                        lp.x = newX
                        lp.y = clampY(startY + dy, screenH)
                        try { wm.updateViewLayout(view, lp) } catch (_: Throwable) {}
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        val finalX = lp.x
                        val finalY = lp.y
                        lastAppliedPositionPreset = "custom"
                        scope.launch {
                            settingsRepository.update {
                                it.copy(overlayX = finalX, overlayY = finalY, overlayPositionPreset = "custom")
                            }
                        }
                    } else {
                        v.performClick()
                    }
                    return true
                }
            }
            return false
        }
    }

    private inner class ResizeTouchListener : View.OnTouchListener {
        private var startW = 0
        private var touchX = 0f

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            if (currentLocked) return false
            val lp = params ?: return false
            val view = root ?: return false
            val screenW = context.resources.displayMetrics.widthPixels

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startW = lp.width
                    touchX = event.rawX
                    mainHandler.removeCallbacks(hideControlsRunnable)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).roundToInt()
                    val minW = (CaptionSettings.MIN_OVERLAY_WIDTH_DP * density).roundToInt()
                    val maxW = (screenW - dp(12)).coerceAtLeast(minW)
                    lp.width = (startW + dx).coerceIn(minW, maxW)
                    lp.x = clampX(lp.x, lp.width, screenW)
                    try { wm.updateViewLayout(view, lp) } catch (_: Throwable) {}
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val finalPct = ((lp.width.toFloat() / screenW.coerceAtLeast(1)) * 100f)
                        .roundToInt()
                        .coerceIn(60, 100)
                    val finalW = (lp.width / density).roundToInt()
                    val finalX = lp.x
                    lastAppliedWidthPercent = finalPct
                    scope.launch {
                        settingsRepository.update {
                            it.copy(
                                overlayWidthPercent = finalPct,
                                overlayWidthDp = finalW,
                                overlayX = finalX
                            )
                        }
                    }
                    scheduleControlsAutoHide()
                    return true
                }
            }
            return false
        }
    }
}
