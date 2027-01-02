package com.siam38.livesubpro.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.text.LineBreaker
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.siam38.livesubpro.R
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
 * - Pure cinema subtitle surface by default (zero toolbar chrome until tapped) with
 *   balanced whole-word line breaking and [fitSubtitleTailToLineLimit] rolling tail window
 *   so narrow resizes NEVER trigger Android's broken multi-line `TruncateAt.START` `...` glitch.
 * - Separated frosted-dark Pro Control Dock above the subtitle box with crisp custom vector
 *   transport icons, live font stepper (`A-` / `22sp` / `A+`), 1-tap `TR` (Translate / Captions
 *   Only) switch, `CC` bilingual toggle, 1-tap `Fit` width cycler, `Bg` backdrop opacity cycler,
 *   and expandable `Recent` 4-cue copy drawer.
 * - Dual left and right side-edge resize grips + live Fit HUD pill (`Width 86% · 22sp · Center`)
 *   + magnetic horizontal center snapping + rotation-aware layout preservation.
 * - Deterministic [IdleSubtitleTracker] auto-fade silence clearing (default 3s).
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

    private var root: LinearLayout? = null
    private var controlsDock: LinearLayout? = null
    private var liveDot: View? = null
    private var langChip: TextView? = null
    private var statusText: TextView? = null
    private var historyPanel: LinearLayout? = null
    private var fitHudPill: TextView? = null

    private var subtitleStage: FrameLayout? = null
    private var container: LinearLayout? = null
    private var subtitleStack: LinearLayout? = null
    private var originalText: TextView? = null
    private var translatedText: TextView? = null
    private var idleHintPill: TextView? = null

    private var pauseButton: ImageButton? = null
    private var lockButton: ImageButton? = null
    private var minButton: ImageButton? = null
    private var closeButton: ImageButton? = null

    private var sizeReadout: TextView? = null
    private var trChip: TextView? = null
    private var ccChip: TextView? = null
    private var fitChip: TextView? = null
    private var bgChip: TextView? = null
    private var historyChip: TextView? = null

    private var leftResizeGrip: FrameLayout? = null
    private var rightResizeGrip: FrameLayout? = null
    private var params: WindowManager.LayoutParams? = null

    private var controlsVisible = false
    private var historyExpanded = false
    private var isInteractingSizeOrDrag = false
    private val idleTracker = IdleSubtitleTracker()
    private var isFadingOutIdle = false
    private var currentTimeoutSec = 3
    private var currentAutoHideControls = true
    private var currentLocked = false
    private var currentMinimized = false
    private var lastAppliedPositionPreset: String? = null
    private var lastAppliedWidthPercent: Int = -1
    private var lastOriginalAbove: Boolean? = null

    private var lastRenderKey: String? = null
    private var lastFontKey: String? = null
    private var cachedTypeface: Typeface? = null
    private var lastScreenWidth: Int = 0
    private var lastScreenHeight: Int = 0
    private var latestUi: OverlayUiState? = null
    private var lastRawOriginalLine: String = ""
    private var lastRawHeroLine: String = ""
    private var lastHeroMaxLines: Int = 3

    private val hideControlsRunnable = Runnable {
        if (currentAutoHideControls && !historyExpanded && !isInteractingSizeOrDrag) {
            setControlsVisible(false)
        }
    }

    private val hideFitHudRunnable = Runnable {
        fitHudPill?.animate()?.cancel()
        fitHudPill?.animate()
            ?.alpha(0f)
            ?.setDuration(200)
            ?.withEndAction { fitHudPill?.visibility = View.GONE }
            ?.start()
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
        val maxW = (screenW - dp(8)).coerceAtLeast(minW)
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

        val rootCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            clipToPadding = false
        }

        // 1. Separated Floating Studio Control Dock (hidden by default; fades in on tap)
        val dock = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.argb(238, 15, 20, 30))
                setStroke(dp(1), Color.argb(54, 255, 255, 255))
            }
            elevation = dp(8).toFloat()
            setPadding(dp(10), dp(7), dp(8), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(6)) }
        }

        // Row 1: Live Dot + Route Badge + Status/Latency + Crisp Custom Vector Transport Actions
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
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
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(Color.argb(42, 83, 144, 255))
                setStroke(dp(1), Color.argb(75, 83, 144, 255))
            }
            setPadding(dp(7), dp(2), dp(7), dp(2))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, dp(8), 0) }
        }
        statusText = TextView(context).apply {
            setTextColor(Color.argb(195, 203, 213, 225))
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        pauseButton = makeVectorActionButton(R.drawable.ic_overlay_pause, uiStrings()["Pause captioning"]) {
            scheduleControlsAutoHide()
            onPauseResume()
        }
        lockButton = makeVectorActionButton(R.drawable.ic_overlay_lock, uiStrings()["Lock overlay"]) {
            setControlsVisible(false)
            onToggleLock(true)
        }
        minButton = makeVectorActionButton(R.drawable.ic_overlay_minimize, uiStrings()["Minimize overlay"]) {
            scheduleControlsAutoHide()
            onToggleMinimize()
        }
        closeButton = makeVectorActionButton(R.drawable.ic_overlay_close, uiStrings()["Close overlay"], accentRed = true) {
            onClose()
        }
        topRow.addView(liveDot)
        topRow.addView(langChip)
        topRow.addView(statusText)
        topRow.addView(pauseButton)
        topRow.addView(lockButton)
        topRow.addView(minButton)
        topRow.addView(closeButton)
        dock.addView(topRow)

        // Subtle hairline divider between transport and quick studio strip
        val dockDivider = View(context).apply {
            setBackgroundColor(Color.argb(26, 255, 255, 255))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply { setMargins(0, dp(6), 0, dp(6)) }
        }
        dock.addView(dockDivider)

        // Row 2: Horizontally scrollable Quick Studio Strip (A- | 22sp | A+ | TR | CC | Fit | Bg | Recent)
        val quickScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val quickRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Grouped Font Size Stepper Pill: [A− | 22sp | A+]
        val sizeGroup = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(Color.argb(190, 24, 32, 46))
                setStroke(dp(1), Color.argb(46, 255, 255, 255))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, dp(6), 0) }
        }
        sizeGroup.addView(makeStepperButton("A−") {
            scheduleControlsAutoHide()
            val cur = latestUi?.textSizeSp ?: 22f
            val next = (cur - 2f).coerceIn(12f, 40f)
            showFitHud("Text ${next.roundToInt()} sp")
            scope.launch {
                settingsRepository.update { it.copy(textSizeSp = (it.textSizeSp - 2f).coerceIn(12f, 40f)) }
            }
        })
        sizeReadout = TextView(context).apply {
            text = "22sp"
            setTextColor(Color.argb(225, 226, 232, 240))
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        sizeGroup.addView(sizeReadout)
        sizeGroup.addView(makeStepperButton("A+") {
            scheduleControlsAutoHide()
            val cur = latestUi?.textSizeSp ?: 22f
            val next = (cur + 2f).coerceIn(12f, 40f)
            showFitHud("Text ${next.roundToInt()} sp")
            scope.launch {
                settingsRepository.update { it.copy(textSizeSp = (it.textSizeSp + 2f).coerceIn(12f, 40f)) }
            }
        })
        quickRow.addView(sizeGroup)

        // 1-Tap Translate / Direct Captions Toggle
        trChip = makePillChip("TR") {
            scheduleControlsAutoHide()
            val nextTr = !(latestUi?.translationEnabled ?: true)
            showFitHud(if (nextTr) "Translate ON" else "Captions Only")
            scope.launch {
                settingsRepository.update { it.copy(translationEnabled = nextTr) }
            }
        }
        quickRow.addView(trChip)

        // Bilingual CC Toggle (visible in Translate mode)
        ccChip = makePillChip("CC") {
            scheduleControlsAutoHide()
            val nextCc = !(latestUi?.showOriginal ?: false)
            showFitHud(if (nextCc) "Bilingual ON" else "Bilingual OFF")
            scope.launch {
                settingsRepository.update { it.copy(showOriginal = nextCc) }
            }
        }
        quickRow.addView(ccChip)

        // 1-Tap Smart Width Fit Cycler (72% -> 86% -> 96%, auto-centered)
        fitChip = makePillChip("Fit") {
            scheduleControlsAutoHide()
            val curPct = latestUi?.widthPercent ?: 92
            val nextPct = when {
                curPct < 79 -> 86
                curPct < 92 -> 96
                else -> 72
            }
            applyQuickWidthFit(nextPct)
        }
        quickRow.addView(fitChip)

        // 1-Tap Backdrop Opacity Cycler (0% Clear -> 55% Glass -> 78% Cinema -> 100% Mask)
        bgChip = makePillChip("Bg") {
            scheduleControlsAutoHide()
            val curOp = latestUi?.opacity ?: 0.72f
            val (nextOp, label) = when {
                curOp < 0.15f -> 0.55f to "Glass 55%"
                curOp < 0.68f -> 0.78f to "Cinema 78%"
                curOp < 0.96f -> 1.0f to "Mask 100%"
                else -> 0.0f to "Outline 0%"
            }
            showFitHud("Backdrop: $label")
            scope.launch {
                settingsRepository.update {
                    it.copy(
                        overlayOpacity = nextOp,
                        overlayTextOutline = if (nextOp < 0.2f) true else it.overlayTextOutline
                    )
                }
            }
        }
        quickRow.addView(bgChip)

        // Recent Cues Copy Drawer Toggle
        historyChip = makePillChip("Recent") {
            historyExpanded = !historyExpanded
            updateHistoryPanel(latestUi?.recentCues.orEmpty())
            updateChipHighlight(historyChip, historyExpanded)
            if (!historyExpanded) scheduleControlsAutoHide()
        }
        quickRow.addView(historyChip)

        quickScroll.addView(quickRow)
        dock.addView(quickScroll)

        // Expandable scroll-back panel (last 4 cues; tap any line to copy)
        historyPanel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.argb(215, 9, 13, 21))
                setStroke(dp(1), Color.argb(38, 255, 255, 255))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(6), 0, 0) }
        }
        dock.addView(historyPanel)

        controlsDock = dock
        rootCol.addView(dock)

        // 2. Floating Live Fit HUD Pill (frosted neutral status capsule, never interactive blue)
        fitHudPill = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.02f
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.argb(235, 20, 24, 34))
                setStroke(dp(1), Color.argb(65, 255, 255, 255))
            }
            setPadding(dp(12), dp(5), dp(12), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(5)) }
        }
        rootCol.addView(fitHudPill)

        // 3. Subtitle Stage (styled subtitle box + dual left/right edge resize grips)
        val stage = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            clipChildren = false
            clipToPadding = false
        }

        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.argb(190, 13, 15, 20))
                setStroke(dp(1), Color.argb(45, 255, 255, 255))
            }
            setPadding(dp(18), dp(10), dp(18), dp(12))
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

        // Subtle minimal live indicator shown only when idle/silent & cleared
        idleHintPill = TextView(context).apply {
            setTextColor(Color.argb(195, 226, 232, 240))
            textSize = 11f
            gravity = Gravity.CENTER
            letterSpacing = 0.04f
            visibility = View.GONE
            setPadding(dp(10), dp(2), dp(10), dp(2))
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
            setTextColor(Color.argb(215, 255, 255, 255))
            gravity = Gravity.CENTER_HORIZONTAL
            setLineSpacing(dp(2).toFloat(), 1.08f)
            maxLines = 2
            // Never use TruncateAt.START on multi-line TextView (Android StaticLayout bug);
            // fitSubtitleTailToLineLimit handles clean whole-word rolling instead.
            ellipsize = null
            applyCleanWordBreaking(this)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(1), 0, dp(4)) }
        }

        translatedText = TextView(context).apply {
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_HORIZONTAL
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setLineSpacing(dp(3).toFloat(), 1.14f)
            maxLines = 3
            ellipsize = null
            applyCleanWordBreaking(this)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        stack.addView(originalText)
        stack.addView(translatedText)
        subtitleStack = stack
        box.addView(stack)

        stage.addView(box)

        // Dual side-edge resize grips (left & right — easy thumb grab to fit over any video!)
        leftResizeGrip = makeEdgeResizeGrip(isLeftEdge = true)
        rightResizeGrip = makeEdgeResizeGrip(isLeftEdge = false)
        stage.addView(leftResizeGrip)
        stage.addView(rightResizeGrip)

        subtitleStage = stage
        rootCol.addView(stage)

        root = rootCol
        try {
            wm.addView(rootCol, p)
        } catch (t: Throwable) {
            root = null
            params = null
            throw t
        }
    }

    private fun applyCleanWordBreaking(tv: TextView) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tv.breakStrategy = LineBreaker.BREAK_STRATEGY_BALANCED
            tv.hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
        } else {
            @Suppress("DEPRECATION")
            tv.breakStrategy = Layout.BREAK_STRATEGY_BALANCED
            tv.hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
        }
    }

    private fun makeEdgeResizeGrip(isLeftEdge: Boolean): FrameLayout {
        val grip = FrameLayout(context).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                dp(38),
                FrameLayout.LayoutParams.MATCH_PARENT,
                if (isLeftEdge) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.END or Gravity.CENTER_VERTICAL
            )
            setOnTouchListener(EdgeResizeTouchListener(isLeftEdge))
        }
        val pill = View(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.argb(235, 96, 165, 250))
                setStroke(dp(1), Color.argb(180, 255, 255, 255))
            }
            layoutParams = FrameLayout.LayoutParams(
                dp(4),
                dp(30),
                (if (isLeftEdge) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
            ).apply {
                if (isLeftEdge) setMargins(dp(4), 0, 0, 0) else setMargins(0, 0, dp(4), 0)
            }
        }
        grip.addView(pill)
        return grip
    }

    fun update(ui: OverlayUiState) {
        val view = root ?: return
        val lp = params ?: return
        latestUi = ui
        currentTimeoutSec = ui.captionClearTimeoutSec
        currentAutoHideControls = ui.autoHideControls
        currentMinimized = ui.minimized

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
        val widthChanged = !isInteractingSizeOrDrag && ui.widthPercent != lastAppliedWidthPercent
        val presetChanged = !isInteractingSizeOrDrag && ui.positionPreset != "custom" && ui.positionPreset != lastAppliedPositionPreset

        if (screenChanged || widthChanged || presetChanged) {
            val prevH = lastScreenHeight.coerceAtLeast(1)
            val prevW = lastScreenWidth.coerceAtLeast(1)
            val wasCentered = abs(lp.x - (prevW - lp.width) / 2) <= dp(20)
            val yRatio = (lp.y.toFloat() / prevH).coerceIn(0.06f, 0.88f)

            lastScreenWidth = metrics.widthPixels
            lastScreenHeight = metrics.heightPixels
            lastAppliedWidthPercent = ui.widthPercent
            val minW = (CaptionSettings.MIN_OVERLAY_WIDTH_DP * density).roundToInt()
            val maxW = (metrics.widthPixels - dp(8)).coerceAtLeast(minW)
            val targetW = if (ui.minimized) {
                (metrics.widthPixels * 0.56f).roundToInt().coerceIn(minW, maxW)
            } else {
                (metrics.widthPixels * (ui.widthPercent.coerceIn(55, 100) / 100f)).roundToInt().coerceIn(minW, maxW)
            }
            lp.width = targetW
            if (presetChanged) {
                lastAppliedPositionPreset = ui.positionPreset
                lp.x = clampX((metrics.widthPixels - targetW) / 2, targetW, metrics.widthPixels)
                lp.y = clampY(presetY(ui.positionPreset, metrics.heightPixels), metrics.heightPixels)
            } else if (screenChanged) {
                lp.x = if (wasCentered || ui.positionPreset != "custom") {
                    clampX((metrics.widthPixels - targetW) / 2, targetW, metrics.widthPixels)
                } else {
                    clampX(lp.x, targetW, metrics.widthPixels)
                }
                lp.y = if (ui.positionPreset != "custom") {
                    clampY(presetY(ui.positionPreset, metrics.heightPixels), metrics.heightPixels)
                } else {
                    clampY((yRatio * metrics.heightPixels).roundToInt(), metrics.heightPixels)
                }
            } else {
                // Width changed via Overlay Studio slider — keep centered if it was centered
                lp.x = if (wasCentered) {
                    clampX((metrics.widthPixels - targetW) / 2, targetW, metrics.widthPixels)
                } else {
                    clampX(lp.x, lp.width, metrics.widthPixels)
                }
                lp.y = clampY(lp.y, metrics.heightPixels)
            }
            try { wm.updateViewLayout(view, lp) } catch (_: Throwable) {}
            lastRenderKey = null
        }

        val theme = OverlayThemeCatalog.find(ui.themeId)
        val font = OverlayFontCatalog.find(ui.fontId)
        val s = uiStrings()
        val display = computeOverlayTextDisplay(ui)

        val renderKey = listOf(
            display.translatedText, display.showOriginal, display.originalText,
            display.livePartialText, ui.lastActivityAtMs, ui.status.name, ui.statusDetail.orEmpty(),
            ui.minimized, ui.textSizeSp, ui.opacity, ui.themeId, ui.fontId,
            ui.sourceCode, ui.targetCode, ui.translationEnabled, ui.statsText, ui.widthPercent,
            ui.maxLines, ui.textAlignment, ui.boldText, ui.textOutline, ui.cornerRadiusDp,
            ui.originalAbove, ui.captionClearTimeoutSec, ui.autoHideControls,
            ui.locked, ui.positionPreset, ui.uiLanguageCode, ui.recentCues.size, lp.width,
            controlsVisible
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

        // Update floating control dock metadata
        val isTranslatingRoute = ui.translationEnabled &&
            !ui.sourceCode.equals(ui.targetCode, ignoreCase = true)
        val routeLabel = if (isTranslatingRoute) {
            "${ui.sourceCode.uppercase()} → ${ui.targetCode.uppercase()}"
        } else {
            ui.sourceCode.uppercase()
        }

        val listening = ui.status == RecognitionStatus.LISTENING || ui.status == RecognitionStatus.PROCESSING
        val dotColor = when {
            ui.status == RecognitionStatus.PAUSED -> Color.parseColor("#F59E0B")
            ui.status == RecognitionStatus.ERROR -> Color.parseColor("#EF4444")
            listening -> Color.parseColor("#22C55E")
            else -> Color.argb(160, 255, 255, 255)
        }
        (liveDot?.background as? GradientDrawable)?.setColor(dotColor)

        langChip?.text = routeLabel
        val detail = ui.statusDetail?.trim().orEmpty()
        statusText?.text = buildString {
            append(s[ui.status.displayName])
            if (detail.isNotEmpty()) {
                append(" · ")
                append(detail)
            } else if (ui.statsText.isNotEmpty()) {
                append(" · ")
                append(ui.statsText.substringBefore(" · RAM"))
            }
        }
        pauseButton?.contentDescription = if (ui.status == RecognitionStatus.PAUSED) s["Resume captioning"] else s["Pause captioning"]
        pauseButton?.setImageResource(
            if (ui.status == RecognitionStatus.PAUSED) R.drawable.ic_overlay_play
            else R.drawable.ic_overlay_pause
        )
        minButton?.contentDescription = if (ui.minimized) s["Maximize overlay"] else s["Minimize overlay"]
        minButton?.setImageResource(
            if (ui.minimized) R.drawable.ic_overlay_expand
            else R.drawable.ic_overlay_minimize
        )
        sizeReadout?.text = "${ui.textSizeSp.roundToInt()}sp"
        fitChip?.text = "Fit ${ui.widthPercent}%"
        bgChip?.text = if (ui.opacity < 0.05f) "Bg 0%" else "Bg ${(ui.opacity * 100).roundToInt()}%"
        updateChipHighlight(trChip, ui.translationEnabled)
        ccChip?.visibility = if (ui.translationEnabled) View.VISIBLE else View.GONE
        updateChipHighlight(ccChip, ui.showOriginal)
        updateChipHighlight(historyChip, historyExpanded)
        if (historyExpanded) updateHistoryPanel(ui.recentCues)

        val gripsVisible = controlsVisible && !currentLocked && !ui.minimized
        leftResizeGrip?.visibility = if (gripsVisible) View.VISIBLE else View.GONE
        rightResizeGrip?.visibility = if (gripsVisible) View.VISIBLE else View.GONE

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

        // Surface backdrop + crisp edit-mode guide border when controls are open
        val effectiveOpacity = if (ui.themeId == "borderless") {
            ui.opacity.coerceIn(0f, 0.35f)
        } else {
            ui.opacity.coerceIn(0f, 1f)
        }
        val boxBgAlpha = if (isSubtitleCleared && !controlsVisible && detail.isEmpty()) {
            (effectiveOpacity * 85f).roundToInt().coerceIn(0, 90)
        } else {
            (effectiveOpacity * 255f).roundToInt()
        }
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
            if (controlsVisible && !currentLocked) {
                // Crisp subtle studio framing while editing position/size
                setStroke(dp(1), Color.argb(150, 96, 165, 250))
            } else {
                val strokeAlpha = if (boxBgAlpha < 20) 0 else if (theme.isLightSurface) 38 else 46
                setStroke(
                    if (strokeAlpha > 0) dp(1) else 0,
                    Color.argb(strokeAlpha, Color.red(theme.textRgb), Color.green(theme.textRgb), Color.blue(theme.textRgb))
                )
            }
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
                idleHintPill?.text = "${s["Paused"]} · $routeLabel"
                idleHintPill?.alpha = 0.85f
                idleHintPill?.visibility = View.VISIBLE
            } else if (controlsVisible) {
                idleHintPill?.text = "${s["Listening"]} · ${s["Drag edges to resize"]}"
                idleHintPill?.alpha = 0.82f
                idleHintPill?.visibility = View.VISIBLE
            } else {
                idleHintPill?.text = "• $routeLabel"
                idleHintPill?.alpha = 0.45f
                idleHintPill?.visibility = View.VISIBLE
            }
            return
        }

        idleHintPill?.visibility = View.GONE
        subtitleStack?.visibility = View.VISIBLE
        if (subtitleStack?.alpha == 0f && !isFadingOutIdle) subtitleStack?.alpha = 1f

        val heroMaxLines = if (ui.minimized) 1 else ui.maxLines.coerceIn(1, 4)
        lastHeroMaxLines = heroMaxLines
        lastRawOriginalLine = effectiveOriginalLine

        if (effectiveOriginalLine.isNotEmpty() && !ui.minimized) {
            originalText?.apply {
                setTextColor(theme.secondaryTextRgb)
                typeface = font.typeface
                textSize = display.originalTextSizeSp
                gravity = textGravity
                maxLines = 2
                ellipsize = null
                setShadowLayer(shadowRadius * 0.8f, 0f, 1.2f, shadowColor)
                val fittedOrig = fitTextForOverlayWidth(this, effectiveOriginalLine, 2, lp.width)
                if (text.toString() != fittedOrig) text = fittedOrig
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
        lastRawHeroLine = heroLine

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
                maxLines = heroMaxLines
                ellipsize = null
                setShadowLayer(shadowRadius, 0f, 1.8f, shadowColor)
                val fittedHero = fitTextForOverlayWidth(this, heroLine, heroMaxLines, lp.width)
                if (text.toString() != fittedHero) text = fittedHero
                visibility = View.VISIBLE
            }
        } else {
            translatedText?.visibility = View.GONE
        }
    }

    /**
     * Measures the real pixel wrap using [StaticLayout] at the current overlay inner width
     * and applies whole-word tail trimming via [fitSubtitleTailToLineLimit] so resizing
     * never causes broken `...` prefixes or mid-word character slicing.
     */
    private fun fitTextForOverlayWidth(
        tv: TextView,
        rawText: String,
        maxLines: Int,
        windowWidthPx: Int
    ): String {
        val innerWidthPx = (windowWidthPx - dp(38)).coerceAtLeast(dp(80))
        val paint = tv.paint ?: return rawText
        return fitSubtitleTailToLineLimit(rawText, maxLines) { candidate ->
            measureLineCount(candidate, paint, innerWidthPx)
        }
    }

    private fun measureLineCount(text: String, paint: android.text.TextPaint, widthPx: Int): Int {
        if (text.isEmpty() || widthPx <= 0) return 1
        return try {
            val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED)
            } else {
                @Suppress("DEPRECATION")
                builder.setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED)
            }
            builder.build().lineCount
        } catch (_: Throwable) {
            1
        }
    }

    private fun reflowVisibleSubtitles(windowWidthPx: Int) {
        originalText?.let { tv ->
            if (tv.visibility == View.VISIBLE && lastRawOriginalLine.isNotEmpty()) {
                val fitted = fitTextForOverlayWidth(tv, lastRawOriginalLine, 2, windowWidthPx)
                if (tv.text.toString() != fitted) tv.text = fitted
            }
        }
        translatedText?.let { tv ->
            if (tv.visibility == View.VISIBLE && lastRawHeroLine.isNotEmpty()) {
                val fitted = fitTextForOverlayWidth(tv, lastRawHeroLine, lastHeroMaxLines, windowWidthPx)
                if (tv.text.toString() != fitted) tv.text = fitted
            }
        }
    }

    private fun applyQuickWidthFit(targetPct: Int) {
        val lp = params ?: return
        val view = root ?: return
        val screenW = context.resources.displayMetrics.widthPixels
        val minW = (CaptionSettings.MIN_OVERLAY_WIDTH_DP * density).roundToInt()
        val maxW = (screenW - dp(8)).coerceAtLeast(minW)
        val targetW = (screenW * (targetPct / 100f)).roundToInt().coerceIn(minW, maxW)
        val centeredX = clampX((screenW - targetW) / 2, targetW, screenW)
        lp.width = targetW
        lp.x = centeredX
        lastAppliedWidthPercent = targetPct
        try { wm.updateViewLayout(view, lp) } catch (_: Throwable) {}
        reflowVisibleSubtitles(targetW)
        showFitHud("Width $targetPct% · Centered")
        val finalW = (targetW / density).roundToInt()
        scope.launch {
            settingsRepository.update {
                it.copy(
                    overlayWidthPercent = targetPct,
                    overlayWidthDp = finalW,
                    overlayX = centeredX
                )
            }
        }
    }

    private fun showFitHud(message: String) {
        val pill = fitHudPill ?: return
        mainHandler.removeCallbacks(hideFitHudRunnable)
        pill.text = message
        pill.animate().cancel()
        pill.alpha = 1f
        pill.visibility = View.VISIBLE
        if (!isInteractingSizeOrDrag) {
            mainHandler.postDelayed(hideFitHudRunnable, 1100L)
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
                setTextColor(Color.argb(175, 203, 213, 225))
                textSize = 11f
                setPadding(dp(4), dp(4), dp(4), dp(4))
            })
        } else {
            cues.takeLast(4).forEachIndexed { idx, cue ->
                if (idx > 0) {
                    panel.addView(View(context).apply {
                        setBackgroundColor(Color.argb(26, 255, 255, 255))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dp(1)
                        ).apply { setMargins(0, dp(2), 0, dp(2)) }
                    })
                }
                panel.addView(TextView(context).apply {
                    text = cue
                    setTextColor(Color.argb(238, 241, 245, 249))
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
        controlsDock?.let { dock ->
            dock.animate().cancel()
            if (visible) {
                dock.alpha = 0f
                dock.visibility = View.VISIBLE
                dock.animate().alpha(1f).setDuration(150).start()
            } else {
                dock.visibility = View.GONE
            }
        }
        historyPanel?.visibility = if (visible && historyExpanded) View.VISIBLE else View.GONE
        val gripsVisible = visible && !currentLocked && !currentMinimized
        leftResizeGrip?.visibility = if (gripsVisible) View.VISIBLE else View.GONE
        rightResizeGrip?.visibility = if (gripsVisible) View.VISIBLE else View.GONE
        mainHandler.removeCallbacks(hideControlsRunnable)
        if (visible && currentAutoHideControls) scheduleControlsAutoHide()
        lastRenderKey = null
        latestUi?.let { update(it) }
    }

    private fun scheduleControlsAutoHide() {
        mainHandler.removeCallbacks(hideControlsRunnable)
        if (currentAutoHideControls && !historyExpanded && !isInteractingSizeOrDrag) {
            mainHandler.postDelayed(hideControlsRunnable, 4500L)
        }
    }

    fun hide() {
        mainHandler.removeCallbacks(hideControlsRunnable)
        mainHandler.removeCallbacks(hideFitHudRunnable)
        mainHandler.removeCallbacks(clearIdleSubtitleRunnable)
        subtitleStack?.animate()?.cancel()
        controlsDock?.animate()?.cancel()
        fitHudPill?.animate()?.cancel()
        root?.let { view ->
            try { wm.removeViewImmediate(view) } catch (_: Throwable) { }
        }
        root = null
        params = null
        controlsDock = null
        liveDot = null
        langChip = null
        statusText = null
        historyPanel = null
        fitHudPill = null
        subtitleStage = null
        container = null
        subtitleStack = null
        originalText = null
        translatedText = null
        idleHintPill = null
        pauseButton = null
        lockButton = null
        minButton = null
        closeButton = null
        sizeReadout = null
        trChip = null
        ccChip = null
        fitChip = null
        bgChip = null
        historyChip = null
        leftResizeGrip = null
        rightResizeGrip = null
        lastRenderKey = null
        lastFontKey = null
        cachedTypeface = null
        lastAppliedPositionPreset = null
        lastAppliedWidthPercent = -1
        lastOriginalAbove = null
        isInteractingSizeOrDrag = false
        idleTracker.reset()
        isFadingOutIdle = false
        lastRawOriginalLine = ""
        lastRawHeroLine = ""
        latestUi = null
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private fun presetY(preset: String, screenH: Int): Int = when (preset.lowercase()) {
        "top" -> (screenH * 0.08f).roundToInt()
        "middle" -> (screenH * 0.44f).roundToInt()
        else -> (screenH * 0.74f).roundToInt()
    }

    private fun clampX(x: Int, width: Int, screenW: Int): Int {
        val margin = dp(4)
        val maxX = (screenW - width - margin).coerceAtLeast(margin)
        return x.coerceIn(margin, maxX)
    }

    private fun clampY(y: Int, screenH: Int): Int {
        val minY = dp(20)
        val maxY = (screenH - dp(64)).coerceAtLeast(minY)
        return y.coerceIn(minY, maxY)
    }

    private fun makeVectorActionButton(
        iconRes: Int,
        description: String,
        accentRed: Boolean = false,
        onClick: () -> Unit
    ): ImageButton = ImageButton(context).apply {
        setImageResource(iconRes)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = description
        setColorFilter(if (accentRed) Color.parseColor("#FCA5A5") else Color.WHITE)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (accentRed) Color.argb(46, 239, 68, 68) else Color.argb(34, 255, 255, 255))
        }
        setPadding(dp(6), dp(6), dp(6), dp(6))
        layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply {
            setMargins(dp(4), 0, 0, 0)
        }
        setOnClickListener { onClick() }
    }

    private fun makeStepperButton(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dp(9), dp(5), dp(9), dp(5))
            setOnClickListener { onClick() }
        }

    private fun makePillChip(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(Color.argb(190, 24, 32, 46))
                setStroke(dp(1), Color.argb(48, 255, 255, 255))
            }
            setPadding(dp(10), dp(5), dp(10), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, dp(6), 0) }
            setOnClickListener { onClick() }
        }

    private fun updateChipHighlight(chip: TextView?, active: Boolean) {
        val bg = chip?.background as? GradientDrawable ?: return
        if (active) {
            bg.setColor(Color.argb(235, 37, 99, 235))
            bg.setStroke(dp(1), Color.argb(120, 147, 197, 253))
        } else {
            bg.setColor(Color.argb(190, 24, 32, 46))
            bg.setStroke(dp(1), Color.argb(48, 255, 255, 255))
        }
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
                        if (!moved) {
                            moved = true
                            isInteractingSizeOrDrag = true
                            mainHandler.removeCallbacks(hideControlsRunnable)
                        }
                        var newX = clampX(startX + dx, lp.width, screenW)
                        val centerX = (screenW - lp.width) / 2
                        val snappedCenter = abs(newX - centerX) < dp(18)
                        if (snappedCenter) newX = centerX
                        lp.x = newX
                        lp.y = clampY(startY + dy, screenH)
                        try { wm.updateViewLayout(view, lp) } catch (_: Throwable) {}

                        val zone = when {
                            lp.y < screenH * 0.28f -> "Top"
                            lp.y > screenH * 0.62f -> "Bottom"
                            else -> "Middle"
                        }
                        showFitHud(if (snappedCenter) "$zone · Centered" else zone)
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        isInteractingSizeOrDrag = false
                        val finalX = lp.x
                        val finalY = lp.y
                        lastAppliedPositionPreset = "custom"
                        mainHandler.postDelayed(hideFitHudRunnable, 750L)
                        scope.launch {
                            settingsRepository.update {
                                it.copy(overlayX = finalX, overlayY = finalY, overlayPositionPreset = "custom")
                            }
                        }
                        scheduleControlsAutoHide()
                    } else if (event.action == MotionEvent.ACTION_UP) {
                        v.performClick()
                    }
                    return true
                }
            }
            return false
        }
    }

    private inner class EdgeResizeTouchListener(
        private val isLeftEdge: Boolean
    ) : View.OnTouchListener {
        private var startW = 0
        private var startX = 0
        private var startRight = 0
        private var touchX = 0f

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            if (currentLocked) return false
            val lp = params ?: return false
            val view = root ?: return false
            val screenW = context.resources.displayMetrics.widthPixels

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    isInteractingSizeOrDrag = true
                    startW = lp.width
                    startX = lp.x
                    startRight = lp.x + lp.width
                    touchX = event.rawX
                    mainHandler.removeCallbacks(hideControlsRunnable)
                    mainHandler.removeCallbacks(hideFitHudRunnable)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).roundToInt()
                    val minW = (CaptionSettings.MIN_OVERLAY_WIDTH_DP * density).roundToInt()
                    val maxW = (screenW - dp(8)).coerceAtLeast(minW)
                    if (isLeftEdge) {
                        val newW = (startW - dx).coerceIn(minW, maxW)
                        val newX = clampX(startRight - newW, newW, screenW)
                        lp.width = newW
                        lp.x = newX
                    } else {
                        val newW = (startW + dx).coerceIn(minW, maxW)
                        lp.width = newW
                        lp.x = clampX(startX, newW, screenW)
                    }
                    // Gentle center snap if the box is near horizontal center
                    val centerX = (screenW - lp.width) / 2
                    val snappedCenter = abs(lp.x - centerX) <= dp(12)
                    if (snappedCenter) lp.x = centerX

                    try { wm.updateViewLayout(view, lp) } catch (_: Throwable) {}
                    reflowVisibleSubtitles(lp.width)

                    val livePct = ((lp.width.toFloat() / screenW.coerceAtLeast(1)) * 100f)
                        .roundToInt()
                        .coerceIn(55, 100)
                    val spVal = (latestUi?.textSizeSp ?: 22f).roundToInt()
                    showFitHud(
                        if (snappedCenter) "Width $livePct% · ${spVal}sp · Centered"
                        else "Width $livePct% · ${spVal}sp"
                    )
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isInteractingSizeOrDrag = false
                    val rawPct = ((lp.width.toFloat() / screenW.coerceAtLeast(1)) * 100f)
                        .roundToInt()
                        .coerceIn(60, 100)
                    val finalW = (lp.width / density).roundToInt()
                    val finalX = lp.x
                    lastAppliedWidthPercent = rawPct
                    fitChip?.text = "Fit $rawPct%"
                    mainHandler.postDelayed(hideFitHudRunnable, 900L)
                    scope.launch {
                        settingsRepository.update {
                            it.copy(
                                overlayWidthPercent = rawPct,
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
