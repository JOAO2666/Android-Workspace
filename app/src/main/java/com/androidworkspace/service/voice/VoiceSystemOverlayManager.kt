package com.androidworkspace.service.voice

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.Log
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.androidworkspace.R
import com.androidworkspace.service.AppSettings
import com.androidworkspace.ui.theme.AppThemePalette
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure Android View + [WindowManager] (`TYPE_APPLICATION_OVERLAY`) manager for the
 * system-wide floating Live Voice pill shown outside the app when a voice session is active.
 *
 * Uses native Android Views rather than Compose to avoid Service `LifecycleOwner` /
 * `ViewTreeLifecycleOwner` crashes and adapts dynamically to [AppSettings] theme palettes.
 */
class VoiceSystemOverlayManager(context: Context) {

    companion object {
        private const val TAG = "VoiceSystemOverlay"
        private const val SNAP_DURATION_MS = 220L
        private const val PULSE_SPEAKING_MS = 650L
        private const val PULSE_LISTENING_MS = 1100L
    }

    private enum class PulseMode {
        NONE,
        LISTENING,
        SPEAKING
    }

    private data class ScreenBounds(
        val minX: Int,
        val maxX: Int,
        val minY: Int,
        val maxY: Int
    )

    private inner class OverlayContainerView(context: Context) : FrameLayout(context) {
        override fun onConfigurationChanged(newConfig: Configuration?) {
            super.onConfigurationChanged(newConfig)
            snapAnimator?.cancel()
            snapAnimator = null
            refreshReducedMotionCache()
            currentState?.let { applyThemeAndState(it, newConfig) }
            val gen = overlayGeneration.get()
            mainHandler.post { repositionAfterResizeOrRotation(gen) }
        }
    }

    private val appContext: Context = context.applicationContext
    private val windowManager: WindowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(appContext).scaledTouchSlop

    private val shadowPadPx = dp(8)
    private val edgeMarginPx = dp(12)

    private var rootContainer: OverlayContainerView? = null
    private var pillContainer: LinearLayout? = null
    private var pillBackground: GradientDrawable? = null
    private var orbBadge: FrameLayout? = null
    private var orbBackground: GradientDrawable? = null
    private var orbIcon: ImageView? = null
    private var statusTitle: TextView? = null
    private var statusSubline: TextView? = null
    private var muteButton: ImageButton? = null
    private var muteBackground: GradientDrawable? = null
    private var muteRipple: RippleDrawable? = null
    private var endButton: ImageButton? = null
    private var endBackground: GradientDrawable? = null
    private var endRipple: RippleDrawable? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val overlayGeneration = AtomicLong(0L)
    @Volatile
    private var isReleased = false
    private var isAdded = false
    private var currentState: LiveVoiceUiState? = null
    private var lastMutedVisual: Boolean? = null
    private var lastTitleText: String? = null
    private var lastSublineText: String? = null
    private var lastVoiceStateForMotion: LiveVoiceState? = null
    private var cachedReducedMotion = false
    private var hasReducedMotionCache = false
    private var currentPulseMode = PulseMode.NONE
    private var orbPulseAnimator: ObjectAnimator? = null
    private var snapAnimator: ValueAnimator? = null

    private var isDragging = false
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downRawX = 0f
    private var downRawY = 0f
    private var initialWindowX = 0
    private var initialWindowY = 0

    private var hasUserPositioned = false
    private var snappedToRightEdge = true
    private var savedWindowY = 0

    private val layoutChangeListener =
        View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            val newW = right - left
            val newH = bottom - top
            val oldW = oldRight - oldLeft
            val oldH = oldBottom - oldTop
            if (newW > 0 && newH > 0 && (newW != oldW || newH != oldH)) {
                if (isAdded && !isDragging && snapAnimator?.isRunning != true) {
                    val gen = overlayGeneration.get()
                    mainHandler.post { repositionAfterResizeOrRotation(gen) }
                }
            }
        }

    fun showOrUpdate(state: LiveVoiceUiState) {
        if (isReleased) return
        val gen = overlayGeneration.get()
        if (Looper.myLooper() == Looper.getMainLooper()) {
            showOrUpdateOnMain(state, gen)
        } else {
            mainHandler.post { showOrUpdateOnMain(state, gen) }
        }
    }

    fun hide() {
        val gen = overlayGeneration.incrementAndGet()
        mainHandler.removeCallbacksAndMessages(null)
        if (Looper.myLooper() == Looper.getMainLooper()) {
            hideOnMain()
        } else {
            mainHandler.post {
                if (overlayGeneration.get() == gen) {
                    hideOnMain()
                }
            }
        }
    }

    fun release() {
        isReleased = true
        hide()
    }

    private fun canDrawOverlays(): Boolean =
        runCatching { Settings.canDrawOverlays(appContext) }.getOrDefault(false)

    @SuppressLint("RtlHardcoded")
    private fun showOrUpdateOnMain(state: LiveVoiceUiState, expectedGen: Long) {
        if (isReleased || expectedGen != overlayGeneration.get()) return
        if (!state.isActive || !canDrawOverlays()) {
            hideOnMain()
            return
        }

        if (!isAdded) {
            refreshReducedMotionCache()
        }
        currentState = state
        val root = ensureViews()
        applyThemeAndState(state)

        if (!isAdded) {
            val widthSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            root.measure(widthSpec, heightSpec)
            val measuredW = root.measuredWidth.coerceAtLeast(dp(200))
            val measuredH = root.measuredHeight.coerceAtLeast(dp(64))

            val bounds = computeScreenBounds(measuredW, measuredH)
            val initialX = if (snappedToRightEdge) bounds.maxX else bounds.minX
            val initialY = if (hasUserPositioned) {
                savedWindowY.coerceIn(bounds.minY, bounds.maxY)
            } else {
                (bounds.minY + ((bounds.maxY - bounds.minY) * 0.20f).roundToInt())
                    .coerceIn(bounds.minY, bounds.maxY)
            }
            savedWindowY = initialY

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = initialX
                y = initialY
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            if (isReleased || expectedGen != overlayGeneration.get() || !canDrawOverlays()) {
                return
            }

            try {
                windowManager.addView(root, params)
                layoutParams = params
                isAdded = true
            } catch (e: WindowManager.BadTokenException) {
                Log.w(TAG, "Unable to add voice overlay (BadTokenException): ${e.message}")
                cleanupDetachedViews()
            } catch (e: SecurityException) {
                Log.w(TAG, "Unable to add voice overlay (SecurityException): ${e.message}")
                cleanupDetachedViews()
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Unable to add voice overlay (IllegalStateException): ${e.message}")
                cleanupDetachedViews()
            }
        }
    }

    private fun hideOnMain() {
        mainHandler.removeCallbacksAndMessages(null)
        snapAnimator?.cancel()
        snapAnimator = null
        stopOrbPulse()
        isDragging = false
        activePointerId = MotionEvent.INVALID_POINTER_ID
        currentState = null

        val root = rootContainer
        if (root != null) {
            root.removeOnLayoutChangeListener(layoutChangeListener)
            if (isAdded) {
                try {
                    windowManager.removeViewImmediate(root)
                } catch (_: IllegalArgumentException) {
                    // Window was already detached by the system
                } catch (e: Exception) {
                    Log.w(TAG, "Error removing voice system overlay: ${e.message}")
                }
            }
        }
        cleanupDetachedViews()
    }

    private fun cleanupDetachedViews() {
        isAdded = false
        lastMutedVisual = null
        lastTitleText = null
        lastSublineText = null
        lastVoiceStateForMotion = null
        hasReducedMotionCache = false
        currentPulseMode = PulseMode.NONE
        layoutParams = null
        rootContainer = null
        pillContainer = null
        pillBackground = null
        orbBadge = null
        orbBackground = null
        orbIcon = null
        statusTitle = null
        statusSubline = null
        muteButton = null
        muteBackground = null
        muteRipple = null
        endButton = null
        endBackground = null
        endRipple = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureViews(): OverlayContainerView {
        rootContainer?.let { return it }

        val container = OverlayContainerView(appContext).apply {
            setPadding(shadowPadPx, shadowPadPx, shadowPadPx, shadowPadPx)
            clipChildren = false
            clipToPadding = false
            addOnLayoutChangeListener(layoutChangeListener)
        }

        val pillBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(28f)
        }

        val pill = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            minimumHeight = dp(56)
            clipChildren = false
            clipToPadding = false
            elevation = dpF(6f)
            outlineProvider = ViewOutlineProvider.BACKGROUND
            background = pillBg
            setOnClickListener {
                LiveVoiceRuntimeBridge.requestExpand(appContext)
            }
        }

        pill.setOnTouchListener { view, event ->
            handlePillTouch(view, event)
        }

        val orbBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(12.5f)
        }
        val orb = FrameLayout(appContext).apply {
            background = orbBg
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val orbLogo = ImageView(appContext).apply {
            setImageResource(R.drawable.ic_widget_aw_mark)
            scaleType = ImageView.ScaleType.FIT_CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        orb.addView(
            orbLogo,
            FrameLayout.LayoutParams(dp(22), dp(11), Gravity.CENTER)
        )
        pill.addView(orb, LinearLayout.LayoutParams(dp(36), dp(36)))

        val textColumn = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleView = TextView(appContext).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(Typeface.DEFAULT_BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(128)
            includeFontPadding = false
        }
        val sublineView = TextView(appContext).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(128)
            includeFontPadding = false
        }
        textColumn.addView(
            titleView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        textColumn.addView(
            sublineView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(1)
            }
        )
        pill.addView(
            textColumn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(10)
                marginEnd = dp(10)
            }
        )

        val muteBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
        }
        val muteRippleDrawable = RippleDrawable(
            ColorStateList.valueOf(0x33000000),
            muteBg,
            null
        )
        val muteBtn = ImageButton(appContext).apply {
            background = muteRippleDrawable
            setPadding(dp(12), dp(12), dp(12), dp(12))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setOnClickListener {
                LiveVoiceRuntimeBridge.requestToggleMute()
            }
        }
        pill.addView(muteBtn, LinearLayout.LayoutParams(dp(44), dp(44)))

        val endBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
        }
        val endRippleDrawable = RippleDrawable(
            ColorStateList.valueOf(0x33000000),
            endBg,
            null
        )
        val endBtn = ImageButton(appContext).apply {
            background = endRippleDrawable
            setPadding(dp(12), dp(12), dp(12), dp(12))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(R.drawable.ic_voice_close)
            contentDescription = "End Live Voice"
            setOnClickListener {
                LiveVoiceRuntimeBridge.requestEndSession()
            }
        }
        pill.addView(
            endBtn,
            LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                marginStart = dp(6)
            }
        )

        container.addView(
            pill,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        rootContainer = container
        pillContainer = pill
        pillBackground = pillBg
        orbBadge = orb
        orbBackground = orbBg
        orbIcon = orbLogo
        statusTitle = titleView
        statusSubline = sublineView
        muteButton = muteBtn
        muteBackground = muteBg
        muteRipple = muteRippleDrawable
        endButton = endBtn
        endBackground = endBg
        endRipple = endRippleDrawable

        return container
    }

    private fun applyThemeAndState(
        state: LiveVoiceUiState,
        configuration: Configuration? = null
    ) {
        if (lastVoiceStateForMotion != state.state) {
            lastVoiceStateForMotion = state.state
            refreshReducedMotionCache()
        }
        val settings = AppSettings.getInstance(appContext)
        val themeMode = settings.themeMode.value
        val palette = AppThemePalette.fromId(settings.themePalette.value)
        val activeConfig = configuration ?: appContext.resources.configuration
        val isSystemDark =
            (activeConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val isDark = when (themeMode) {
            "dark" -> true
            "light" -> false
            else -> isSystemDark
        }
        val scheme = if (isDark) palette.darkScheme else palette.lightScheme

        val pillBgColor = scheme.surfaceContainerHigh.toArgb()
        val strokeColor = ColorUtils.setAlphaComponent(
            scheme.outlineVariant.toArgb(),
            if (isDark) 115 else 190
        )
        pillBackground?.apply {
            setColor(pillBgColor)
            setStroke(dp(1), strokeColor)
        }

        val (orbBgColor, orbFgColor) = when {
            state.isMuted || state.state == LiveVoiceState.MUTED ->
                scheme.surfaceContainerHighest.toArgb() to scheme.onSurfaceVariant.toArgb()
            state.state == LiveVoiceState.LISTENING ->
                scheme.primaryContainer.toArgb() to scheme.onPrimaryContainer.toArgb()
            state.state == LiveVoiceState.SPEAKING ->
                scheme.tertiaryContainer.toArgb() to scheme.onTertiaryContainer.toArgb()
            state.state == LiveVoiceState.THINKING || state.state == LiveVoiceState.INTERRUPTING ->
                scheme.secondaryContainer.toArgb() to scheme.onSecondaryContainer.toArgb()
            state.state == LiveVoiceState.ERROR ->
                scheme.errorContainer.toArgb() to scheme.onErrorContainer.toArgb()
            else ->
                scheme.surfaceContainerHighest.toArgb() to scheme.onSurfaceVariant.toArgb()
        }
        orbBackground?.setColor(orbBgColor)
        orbIcon?.setColorFilter(orbFgColor, PorterDuff.Mode.SRC_IN)

        val onSurface = scheme.onSurface.toArgb()
        val onSurfaceVariant = scheme.onSurfaceVariant.toArgb()
        statusTitle?.setTextColor(onSurface)
        statusSubline?.setTextColor(onSurfaceVariant)

        val nextTitle = state.statusLabel.ifBlank { "Live Voice" }
        if (lastTitleText != nextTitle) {
            statusTitle?.text = nextTitle
            lastTitleText = nextTitle
        }

        val nextSubline = when {
            state.isMuted || state.state == LiveVoiceState.MUTED -> "Muted"
            state.state == LiveVoiceState.SPEAKING -> "Speaking"
            else -> "Tap to return"
        }
        if (lastSublineText != nextSubline) {
            statusSubline?.text = nextSubline
            lastSublineText = nextSubline
        }

        pillContainer?.contentDescription = "Live Voice $nextTitle. Tap to return to app"

        val muteBgColor: Int
        val muteFgColor: Int
        if (state.isMuted) {
            muteBgColor = scheme.errorContainer.toArgb()
            muteFgColor = scheme.onErrorContainer.toArgb()
        } else {
            muteBgColor = scheme.surfaceContainerHighest.toArgb()
            muteFgColor = onSurface
        }
        muteBackground?.setColor(muteBgColor)
        muteRipple?.setColor(ColorStateList.valueOf(ColorUtils.setAlphaComponent(muteFgColor, 44)))
        if (lastMutedVisual != state.isMuted) {
            muteButton?.setImageResource(
                if (state.isMuted) R.drawable.ic_voice_mic_off else R.drawable.ic_voice_mic
            )
            muteButton?.contentDescription =
                if (state.isMuted) "Unmute microphone" else "Mute microphone"
            lastMutedVisual = state.isMuted
        }
        muteButton?.setColorFilter(muteFgColor, PorterDuff.Mode.SRC_IN)

        val endBgColor = scheme.errorContainer.toArgb()
        val endFgColor = scheme.onErrorContainer.toArgb()
        endBackground?.setColor(endBgColor)
        endRipple?.setColor(ColorStateList.valueOf(ColorUtils.setAlphaComponent(endFgColor, 44)))
        endButton?.setColorFilter(endFgColor, PorterDuff.Mode.SRC_IN)

        val targetPulse = when {
            state.isMuted -> PulseMode.NONE
            state.state == LiveVoiceState.SPEAKING -> PulseMode.SPEAKING
            state.state == LiveVoiceState.LISTENING -> PulseMode.LISTENING
            else -> PulseMode.NONE
        }
        updateOrbPulse(targetPulse)
    }

    private fun updateOrbPulse(targetMode: PulseMode) {
        val badge = orbBadge ?: return
        if (isReducedMotionEnabled() || targetMode == PulseMode.NONE) {
            stopOrbPulse()
            return
        }
        if (currentPulseMode == targetMode && orbPulseAnimator?.isRunning == true) {
            return
        }
        stopOrbPulse()
        currentPulseMode = targetMode
        val durationMs = if (targetMode == PulseMode.SPEAKING) PULSE_SPEAKING_MS else PULSE_LISTENING_MS
        val maxScale = if (targetMode == PulseMode.SPEAKING) 1.09f else 1.06f
        orbPulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
            badge,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, maxScale),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, maxScale)
        ).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun stopOrbPulse() {
        orbPulseAnimator?.cancel()
        orbPulseAnimator = null
        currentPulseMode = PulseMode.NONE
        orbBadge?.apply {
            scaleX = 1f
            scaleY = 1f
        }
    }

    private fun getPointerRawX(event: MotionEvent, pointerIndex: Int): Float {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            event.getRawX(pointerIndex)
        } else if (pointerIndex == 0) {
            event.rawX
        } else {
            event.rawX + (event.getX(pointerIndex) - event.getX(0))
        }
    }

    private fun getPointerRawY(event: MotionEvent, pointerIndex: Int): Float {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            event.getRawY(pointerIndex)
        } else if (pointerIndex == 0) {
            event.rawY
        } else {
            event.rawY + (event.getY(pointerIndex) - event.getY(0))
        }
    }

    private fun handlePillTouch(view: View, event: MotionEvent): Boolean {
        val root = rootContainer ?: return false
        val params = layoutParams ?: return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                snapAnimator?.cancel()
                snapAnimator = null
                activePointerId = event.getPointerId(0)
                downRawX = getPointerRawX(event, 0)
                downRawY = getPointerRawY(event, 0)
                initialWindowX = params.x
                initialWindowY = params.y
                isDragging = false
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (activePointerId == MotionEvent.INVALID_POINTER_ID) return false
                val pointerIndex = event.findPointerIndex(activePointerId)
                if (pointerIndex < 0) return false
                val dx = getPointerRawX(event, pointerIndex) - downRawX
                val dy = getPointerRawY(event, pointerIndex) - downRawY
                if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    isDragging = true
                    view.isPressed = false
                }
                if (isDragging) {
                    val containerW = root.width.takeIf { it > 0 } ?: root.measuredWidth
                    val containerH = root.height.takeIf { it > 0 } ?: root.measuredHeight
                    val bounds = computeScreenBounds(containerW, containerH)
                    params.x = (initialWindowX + dx.roundToInt()).coerceIn(bounds.minX, bounds.maxX)
                    params.y = (initialWindowY + dy.roundToInt()).coerceIn(bounds.minY, bounds.maxY)
                    savedWindowY = params.y
                    tryUpdateViewLayout()
                }
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val liftedIndex = event.actionIndex
                val liftedId = event.getPointerId(liftedIndex)
                if (liftedId == activePointerId) {
                    val newIndex = if (liftedIndex == 0) 1 else 0
                    if (newIndex < event.pointerCount) {
                        activePointerId = event.getPointerId(newIndex)
                        downRawX = getPointerRawX(event, newIndex)
                        downRawY = getPointerRawY(event, newIndex)
                        initialWindowX = params.x
                        initialWindowY = params.y
                    } else {
                        activePointerId = MotionEvent.INVALID_POINTER_ID
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                if (!isDragging) {
                    view.performClick()
                } else {
                    hasUserPositioned = true
                    snapToNearestHorizontalEdge()
                }
                isDragging = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                if (isDragging) {
                    hasUserPositioned = true
                    snapToNearestHorizontalEdge()
                }
                isDragging = false
                return true
            }
        }
        return false
    }

    private fun snapToNearestHorizontalEdge() {
        val root = rootContainer ?: return
        val params = layoutParams ?: return
        if (!isAdded || !root.isAttachedToWindow) return

        val containerW = root.width.takeIf { it > 0 } ?: root.measuredWidth
        val containerH = root.height.takeIf { it > 0 } ?: root.measuredHeight
        val bounds = computeScreenBounds(containerW, containerH)

        val distLeft = abs(params.x - bounds.minX)
        val distRight = abs(bounds.maxX - params.x)
        snappedToRightEdge = distRight <= distLeft
        val targetX = if (snappedToRightEdge) bounds.maxX else bounds.minX
        params.y = params.y.coerceIn(bounds.minY, bounds.maxY)
        savedWindowY = params.y

        val startX = params.x
        if (startX == targetX || isReducedMotionEnabled()) {
            params.x = targetX
            tryUpdateViewLayout()
            return
        }

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(startX, targetX).apply {
            duration = SNAP_DURATION_MS
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { animator ->
                if (!isAdded || rootContainer?.isAttachedToWindow != true) {
                    animator.cancel()
                    return@addUpdateListener
                }
                layoutParams?.x = animator.animatedValue as Int
                tryUpdateViewLayout()
            }
            start()
        }
    }

    private fun repositionAfterResizeOrRotation(expectedGen: Long) {
        if (isReleased || expectedGen != overlayGeneration.get()) return
        val root = rootContainer ?: return
        val params = layoutParams ?: return
        if (!isAdded || !root.isAttachedToWindow || isDragging || snapAnimator?.isRunning == true) {
            return
        }
        val width = root.width.takeIf { it > 0 } ?: root.measuredWidth
        val height = root.height.takeIf { it > 0 } ?: root.measuredHeight
        if (width <= 0 || height <= 0) return

        val bounds = computeScreenBounds(width, height)
        val targetX = if (snappedToRightEdge) bounds.maxX else bounds.minX
        val targetY = params.y.coerceIn(bounds.minY, bounds.maxY)
        if (params.x != targetX || params.y != targetY) {
            params.x = targetX
            params.y = targetY
            savedWindowY = targetY
            tryUpdateViewLayout()
        }
    }

    private fun tryUpdateViewLayout() {
        val root = rootContainer ?: return
        val params = layoutParams ?: return
        if (!isAdded || !root.isAttachedToWindow) return
        try {
            windowManager.updateViewLayout(root, params)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Skipped overlay layout update on detached view: ${e.message}")
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Skipped overlay layout update: ${e.message}")
        }
    }

    private fun computeScreenBounds(containerWidth: Int, containerHeight: Int): ScreenBounds {
        val screenWidth: Int
        val screenHeight: Int
        val leftInset: Int
        val topInset: Int
        val rightInset: Int
        val bottomInset: Int

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val bounds = metrics.bounds
            screenWidth = bounds.width()
            screenHeight = bounds.height()
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            leftInset = insets.left
            topInset = insets.top
            rightInset = insets.right
            bottomInset = insets.bottom
        } else {
            val dm = DisplayMetrics()
            val display = appContext.getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)
            if (display != null) {
                @Suppress("DEPRECATION")
                display.getRealMetrics(dm)
            } else {
                dm.setTo(appContext.resources.displayMetrics)
            }
            screenWidth = dm.widthPixels
            screenHeight = dm.heightPixels
            leftInset = 0
            rightInset = 0
            topInset = readStatusBarHeightPx()
            bottomInset = dp(24)
        }

        val minX = leftInset + edgeMarginPx - shadowPadPx
        val maxX = (screenWidth - rightInset - edgeMarginPx + shadowPadPx - containerWidth)
            .coerceAtLeast(minX)
        val minY = topInset + edgeMarginPx - shadowPadPx
        val maxY = (screenHeight - bottomInset - edgeMarginPx + shadowPadPx - containerHeight)
            .coerceAtLeast(minY)
        return ScreenBounds(
            minX = minX,
            maxX = maxX,
            minY = minY,
            maxY = maxY
        )
    }

    private fun readStatusBarHeightPx(): Int {
        val resId = appContext.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) {
            appContext.resources.getDimensionPixelSize(resId)
        } else {
            dp(28)
        }
    }

    private fun refreshReducedMotionCache(): Boolean {
        val enabled = try {
            Settings.Global.getFloat(
                appContext.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
        cachedReducedMotion = enabled
        hasReducedMotionCache = true
        return enabled
    }

    private fun isReducedMotionEnabled(): Boolean =
        if (hasReducedMotionCache) cachedReducedMotion else refreshReducedMotionCache()

    private fun dp(value: Int): Int =
        (value * appContext.resources.displayMetrics.density).roundToInt()

    private fun dpF(value: Float): Float =
        value * appContext.resources.displayMetrics.density
}
