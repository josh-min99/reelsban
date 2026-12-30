package com.reelsban.app.blocker

import kotlin.math.abs

enum class WindowPresentation {
    FULLSCREEN,
    MULTI_WINDOW_OR_POPUP,
}

data class WindowBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int
        get() = (right - left).coerceAtLeast(0)

    val height: Int
        get() = (bottom - top).coerceAtLeast(0)
}

enum class EscapePlan {
    NONE,
    GLOBAL_BACK,
    IN_WINDOW_ESCAPE_THEN_BACK,
    IN_WINDOW_ESCAPE_THEN_OVERLAY_AND_HOME,
}

/**
 * Classifies whether a target app window is fullscreen or in multi-window / pop-up
 * ("창 열기", freeform, split-screen) mode and selects the appropriate escape plan.
 */
object WindowTargetResolver {

    private const val WIDTH_POPUP_THRESHOLD = 0.92f
    private const val HEIGHT_POPUP_THRESHOLD = 0.82f
    private const val LETTERBOX_MIN_HEIGHT_RATIO = 0.85f
    private const val LETTERBOX_CENTER_TOLERANCE_RATIO = 0.08f
    private const val TOP_ANCHOR_THRESHOLD = 0.12f

    private val excludedSystemOverlayPackages: Set<String> = setOf(
        "com.android.systemui",
        "com.samsung.android.app.cocktailbarservice", // Edge Panel
        "com.samsung.android.sidegesturepad",           // One Hand Operation+
        "com.samsung.android.app.smartcapture",
        "com.samsung.android.honeyboard",               // Samsung Keyboard
        "com.google.android.inputmethod.latin",         // Gboard
        "com.miui.securitycenter",
        "com.miui.systemAdSolution",
        "com.xiaomi.misettings",
        "com.sohu.inputmethod.sogou.xiaomi",
        "com.oplus.smartsidebar",
        "com.coloros.smartsidebar",
        "com.oplus.gesture",
        "com.vivo.smartmultiwindow",
        "com.samsung.android.desktopmode.uiservice",
        "com.sec.android.app.desktoplauncher",
    )

    fun isSubstantialAppWindow(
        bounds: WindowBounds,
        isApplicationType: Boolean,
        packageName: String?,
    ): Boolean =
        isApplicationType &&
            !packageName.isNullOrBlank() &&
            packageName !in excludedSystemOverlayPackages &&
            bounds.width >= 150 &&
            bounds.height >= 150

    fun classifyWindow(
        bounds: WindowBounds,
        displayWidth: Int,
        displayHeight: Int,
        appWindowCount: Int,
        isImeVisible: Boolean = false,
    ): WindowPresentation {
        if (appWindowCount >= 2) {
            return WindowPresentation.MULTI_WINDOW_OR_POPUP
        }
        val isNarrowerThanScreen =
            displayWidth > 0 && bounds.width > 0 && bounds.width < displayWidth * WIDTH_POPUP_THRESHOLD
        if (isNarrowerThanScreen) {
            val isCenteredLetterbox =
                appWindowCount == 1 &&
                    displayHeight > 0 &&
                    bounds.height >= displayHeight * LETTERBOX_MIN_HEIGHT_RATIO &&
                    abs(bounds.left - (displayWidth - bounds.right)) <=
                    displayWidth * LETTERBOX_CENTER_TOLERANCE_RATIO
            return if (isCenteredLetterbox) {
                WindowPresentation.FULLSCREEN
            } else {
                WindowPresentation.MULTI_WINDOW_OR_POPUP
            }
        }
        val isShorterThanScreen =
            displayHeight > 0 && bounds.height > 0 && bounds.height < displayHeight * HEIGHT_POPUP_THRESHOLD
        if (isShorterThanScreen) {
            val isTopAnchoredWithKeyboard =
                isImeVisible && bounds.top <= displayHeight * TOP_ANCHOR_THRESHOLD
            return if (isTopAnchoredWithKeyboard) {
                WindowPresentation.FULLSCREEN
            } else {
                WindowPresentation.MULTI_WINDOW_OR_POPUP
            }
        }
        return WindowPresentation.FULLSCREEN
    }

    fun chooseEscapePlan(
        presentation: WindowPresentation,
        isFocused: Boolean,
        directive: BlockDirective,
    ): EscapePlan {
        if (directive == BlockDirective.IGNORE) {
            return EscapePlan.NONE
        }

        return when (presentation) {
            WindowPresentation.MULTI_WINDOW_OR_POPUP -> {
                if (!isFocused || directive == BlockDirective.PERFORM_FALLBACK_ESCAPE) {
                    EscapePlan.IN_WINDOW_ESCAPE_THEN_OVERLAY_AND_HOME
                } else {
                    EscapePlan.IN_WINDOW_ESCAPE_THEN_BACK
                }
            }
            WindowPresentation.FULLSCREEN -> {
                if (directive == BlockDirective.PERFORM_FALLBACK_ESCAPE) {
                    EscapePlan.IN_WINDOW_ESCAPE_THEN_OVERLAY_AND_HOME
                } else {
                    EscapePlan.GLOBAL_BACK
                }
            }
        }
    }
}
