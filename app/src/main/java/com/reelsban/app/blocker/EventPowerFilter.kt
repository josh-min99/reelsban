package com.reelsban.app.blocker

enum class EventKind {
    WINDOW_OR_STATE_CHANGE,
    CONTENT_CHANGE,
    INTERACTION,
    OTHER,
}

/**
 * Pure Kotlin battery/power gate for AccessibilityEvents.
 * Eliminates expensive `windows` IPC during normal scrolling in unrelated apps
 * and throttles high-frequency content updates on target/browser apps.
 */
class EventPowerFilter(
    private val contentThrottleMillis: Long = 180L,
) {
    private var lastContentScanMillis: Long = -1L

    @Synchronized
    fun shouldScan(
        kind: EventKind,
        eventPackageName: String?,
        isScreenInteractive: Boolean,
        hasActiveTargetWindow: Boolean,
        isTargetOrBrowserPackage: Boolean,
        nowMillis: Long,
    ): Boolean {
        if (!isScreenInteractive) return false
        return when (kind) {
            EventKind.OTHER -> false
            EventKind.WINDOW_OR_STATE_CHANGE -> true
            EventKind.INTERACTION -> isTargetOrBrowserPackage || hasActiveTargetWindow
            EventKind.CONTENT_CHANGE -> {
                if (!isTargetOrBrowserPackage && !hasActiveTargetWindow) {
                    false
                } else if (lastContentScanMillis >= 0 && nowMillis - lastContentScanMillis < contentThrottleMillis) {
                    false
                } else {
                    lastContentScanMillis = nowMillis
                    true
                }
            }
        }
    }

    @Synchronized
    fun reset() {
        lastContentScanMillis = -1L
    }
}
