package com.reelsban.app.blocker

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.reelsban.app.data.StatsLogic
import com.reelsban.app.model.BlockedPlatform

/**
 * Renders a full-screen blocker using TYPE_ACCESSIBILITY_OVERLAY directly from
 * AccessibilityService so it always stays above Samsung One UI pop-up/freeform
 * windows ("창 열기") without requiring SYSTEM_ALERT_WINDOW permission.
 *
 * Uses pure Android Views (no ComposeView) to avoid LifecycleOwner crashes.
 */
class SystemBlockOverlayController(
    private val context: Context,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var overlayView: View? = null
    private var cardView: LinearLayout? = null
    private var badgeTextView: TextView? = null
    private var titleTextView: TextView? = null
    private var subtitleTextView: TextView? = null
    private var reasonTextView: TextView? = null
    private var countTextView: TextView? = null
    private var primaryButtonView: TextView? = null
    private var currentOnEscapeClick: (() -> Unit)? = null
    private var currentOnOpenAppClick: (() -> Unit)? = null

    @Volatile
    var isShowing: Boolean = false
        private set

    fun show(
        platform: BlockedPlatform,
        reason: String,
        isMultiWindow: Boolean,
        todayCount: Int?,
        onEscapeClick: () -> Unit,
        onOpenAppClick: () -> Unit,
    ) {
        runOnMain {
            currentOnEscapeClick = onEscapeClick
            currentOnOpenAppClick = onOpenAppClick

            val root = overlayView ?: createOverlayView().also { overlayView = it }
            applyResponsiveCardWidth()
            primaryButtonView?.text = "돌아가기 / 일반 피드로"
            updateContent(
                platform = platform,
                reason = reason,
                isMultiWindow = isMultiWindow,
                todayCount = todayCount,
            )

            attachOverlayIfNeeded(root)
        }
    }

    fun showDailyLimit(
        limitMinutes: Int,
        usedSeconds: Int,
        isMultiWindow: Boolean,
        onGoHomeClick: () -> Unit,
        onOpenAppClick: () -> Unit,
    ) {
        runOnMain {
            currentOnEscapeClick = onGoHomeClick
            currentOnOpenAppClick = onOpenAppClick

            val root = overlayView ?: createOverlayView().also { overlayView = it }
            applyResponsiveCardWidth()
            badgeTextView?.text = if (isMultiWindow) {
                "팝업/분할창 · YouTube 시간 제한"
            } else {
                "YouTube 시청시간 제한 도달"
            }
            titleTextView?.text = "오늘 유튜브 시청시간(${limitMinutes}분)을 모두 사용했어요"
            val usedText = StatsLogic.formatSavedDuration((usedSeconds / 60).coerceAtLeast(limitMinutes))
            subtitleTextView?.text = "오늘 시청: $usedText / 제한: ${limitMinutes}분\n내일 자정에 자동으로 초기화됩니다."
            countTextView?.apply {
                text = "남은 시간 0분"
                visibility = View.VISIBLE
            }
            reasonTextView?.visibility = View.GONE
            primaryButtonView?.text = "홈 화면으로 나가기"

            attachOverlayIfNeeded(root)
        }
    }

    private fun applyResponsiveCardWidth() {
        val maxCardWidth = (context.resources.displayMetrics.widthPixels - dp(48))
            .coerceAtLeast(dp(260))
            .coerceAtMost(dp(480))
        cardView?.let { card ->
            val lp = (card.layoutParams as? FrameLayout.LayoutParams)
                ?: FrameLayout.LayoutParams(
                    maxCardWidth,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER,
                )
            lp.width = maxCardWidth
            lp.gravity = Gravity.CENTER
            card.layoutParams = lp
        }
    }

    private fun attachOverlayIfNeeded(root: View) {
        if (!isShowing) {
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.CENTER
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            val added = runCatching {
                windowManager.addView(root, params)
                true
            }.getOrDefault(false)
            if (added) {
                isShowing = true
                root.requestFocus()
            }
        }
    }

    fun updateTodayCount(todayCount: Int) {
        runOnMain {
            if (!isShowing) return@runOnMain
            countTextView?.apply {
                text = "오늘 ${todayCount}번째 방어"
                visibility = View.VISIBLE
            }
        }
    }

    fun dismiss() {
        runOnMain {
            val view = overlayView ?: run {
                isShowing = false
                return@runOnMain
            }
            if (isShowing) {
                runCatching { windowManager.removeViewImmediate(view) }
                    .onFailure { runCatching { windowManager.removeView(view) } }
                isShowing = false
            }
            currentOnEscapeClick = null
            currentOnOpenAppClick = null
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun updateContent(
        platform: BlockedPlatform,
        reason: String,
        isMultiWindow: Boolean,
        todayCount: Int?,
    ) {
        badgeTextView?.text = if (isMultiWindow) {
            "팝업/분할창 차단됨"
        } else {
            "${platform.displayName} ${platform.featureName} 차단됨"
        }
        titleTextView?.text = "잠깐, ${platform.featureName} 볼 시간인가요?"
        subtitleTextView?.text = if (isMultiWindow) {
            "팝업 화면(창 열기)·분할 화면에서도 릴스·쇼츠는 차단됩니다.\n아래 버튼으로 빠져나가세요."
        } else {
            "잠시 멈추면 소중한 시간을 지킬 수 있어요.\n아래 버튼으로 이전 화면으로 돌아가세요."
        }
        reasonTextView?.apply {
            text = reason
            visibility = if (reason.isNotBlank()) View.VISIBLE else View.GONE
        }
        countTextView?.apply {
            if (todayCount != null) {
                text = "오늘 ${todayCount}번째 방어"
                visibility = View.VISIBLE
            } else {
                visibility = View.GONE
            }
        }
    }

    private fun createOverlayView(): View {
        val backdrop = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    val action = currentOnEscapeClick
                    dismiss()
                    action?.invoke()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(Color.parseColor("#F50B1220"))
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
            setPadding(dp(24), dp(48), dp(24), dp(48))
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(28), dp(24), dp(24))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#152033"))
                setStroke(dp(1), Color.parseColor("#334155"))
            }
        }.also { cardView = it }

        val badge = TextView(context).apply {
            setTextColor(Color.parseColor("#10B981"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#2610B981"))
            }
        }.also { badgeTextView = it }

        val title = TextView(context).apply {
            setTextColor(Color.parseColor("#F8FAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(10))
        }.also { titleTextView = it }

        val subtitle = TextView(context).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(0, 0, 0, dp(16))
        }.also { subtitleTextView = it }

        val countView = TextView(context).apply {
            setTextColor(Color.parseColor("#34D399"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, 0, 0, dp(10))
        }.also { countTextView = it }

        val reasonView = TextView(context).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#1E293B"))
            }
        }.also { reasonTextView = it }

        val primaryButton = TextView(context).apply {
            text = "돌아가기 / 일반 피드로"
            setTextColor(Color.parseColor("#052E16"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(15), dp(16), dp(15))
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#10B981"))
            }
            setOnClickListener {
                val action = currentOnEscapeClick
                dismiss()
                action?.invoke()
            }
        }.also { primaryButtonView = it }

        val secondaryButton = TextView(context).apply {
            text = "릴스금지 앱 열기"
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(14))
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(dp(1), Color.parseColor("#475569"))
            }
            setOnClickListener {
                val action = currentOnOpenAppClick
                dismiss()
                action?.invoke()
            }
        }

        card.addView(badge, wrapParams())
        card.addView(title, matchWidthParams())
        card.addView(subtitle, matchWidthParams())
        card.addView(countView, wrapParams())
        card.addView(reasonView, wrapParams(bottomMarginDp = 24))
        card.addView(primaryButton, matchWidthParams(bottomMarginDp = 12))
        card.addView(secondaryButton, matchWidthParams())

        val scrollView = ScrollView(context).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
        }
        val scrollContainer = FrameLayout(context)
        val cardParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER,
        )
        scrollContainer.addView(card, cardParams)
        scrollView.addView(
            scrollContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        backdrop.addView(
            scrollView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        return backdrop
    }

    private fun wrapParams(bottomMarginDp: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            bottomMargin = dp(bottomMarginDp)
        }

    private fun matchWidthParams(bottomMarginDp: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            bottomMargin = dp(bottomMarginDp)
        }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        context.resources.displayMetrics,
    ).toInt()
}
