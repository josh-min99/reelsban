package com.reelsban.app.blocker

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import com.reelsban.app.MainActivity
import com.reelsban.app.ReelsBanApp
import com.reelsban.app.model.BlockActionMode
import com.reelsban.app.model.BlockSettings
import com.reelsban.app.model.BlockedPlatform
import com.reelsban.app.model.SupportedBrowsers
import com.reelsban.app.ui.BlockedOverlayActivity
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ShortsBlockerAccessibilityService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cooldownGuard = BlockCooldownGuard()
    private val powerFilter = EventPowerFilter()
    private val youtubeUsageTracker = YouTubeUsageTracker()
    private val scanLock = Any()

    @Volatile
    private var currentSettings: BlockSettings = BlockSettings()

    @Volatile
    private var settingsLoaded: Boolean = false

    @Volatile
    private var isScreenInteractive: Boolean = true

    @Volatile
    private var hasActiveTargetWindow: Boolean = false

    @Volatile
    private var lastUsageResetNonce: Int = -1

    @Volatile
    private var lastPersistedUsageSeconds: Int = -1

    @Volatile
    private var lastPersistedUsageDate: String = ""

    private var multiWindowWatchdogJob: Job? = null
    private var youtubeUsageTimerJob: Job? = null
    private var overlayController: SystemBlockOverlayController? = null
    private var screenStateReceiver: BroadcastReceiver? = null
    private var activeToast: Toast? = null

    private data class WindowScanResult(
        val hasTargetWindow: Boolean,
        val hasMultiWindowTarget: Boolean,
        val foundBlockedContent: Boolean,
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isConnected.value = true
        serviceScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        serviceScope = scope

        powerFilter.reset()
        cooldownGuard.reset()
        isScreenInteractive = (getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isInteractive ?: true
        overlayController = SystemBlockOverlayController(this)
        registerScreenStateReceiver()

        val repository = (application as ReelsBanApp).repository
        scope.launch {
            repository.settingsFlow.collect { settings ->
                currentSettings = settings
                settingsLoaded = true
                if (!settings.isMasterEnabled) {
                    flushYouTubeUsage(isYouTubeActive = false, isScreenInteractive = isScreenInteractive)
                    syncYouTubeUsageTimer(shouldRun = false, remainingMillis = 0L)
                    overlayController?.dismiss()
                    hasActiveTargetWindow = false
                    syncMultiWindowWatchdog(hasMultiWindowTarget = false)
                } else if (!settings.youtubeDailyLimitEnabled) {
                    syncYouTubeUsageTimer(shouldRun = false, remainingMillis = 0L)
                }
            }
        }
        scope.launch {
            repository.observeYouTubeUsage(flowOf(LocalDate.now())).collect { usage ->
                val todayIso = LocalDate.now().toString()
                if (lastUsageResetNonce < 0) {
                    youtubeUsageTracker.hydrate(usage.dateIso, usage.usedSeconds, todayIso)
                    lastUsageResetNonce = usage.resetNonce
                    lastPersistedUsageDate = usage.dateIso
                    lastPersistedUsageSeconds = usage.usedSeconds
                } else if (usage.resetNonce != lastUsageResetNonce) {
                    youtubeUsageTracker.resetForToday(todayIso)
                    lastUsageResetNonce = usage.resetNonce
                    lastPersistedUsageDate = todayIso
                    lastPersistedUsageSeconds = 0
                    overlayController?.dismiss()
                }
            }
        }
    }

    private fun registerScreenStateReceiver() {
        if (screenStateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                runCatching {
                    when (intent?.action) {
                        Intent.ACTION_SCREEN_OFF -> {
                            isScreenInteractive = false
                            hasActiveTargetWindow = false
                            flushYouTubeUsage(isYouTubeActive = false, isScreenInteractive = false)
                            syncYouTubeUsageTimer(shouldRun = false, remainingMillis = 0L)
                            syncMultiWindowWatchdog(hasMultiWindowTarget = false)
                            overlayController?.dismiss()
                        }
                        Intent.ACTION_SCREEN_ON -> {
                            isScreenInteractive = true
                            val settings = currentSettings
                            if (settings.isMasterEnabled) {
                                val result = scanInteractiveWindows(settings)
                                hasActiveTargetWindow = result.hasTargetWindow
                                syncMultiWindowWatchdog(result.hasMultiWindowTarget && settings.isMasterEnabled)
                            }
                        }
                    }
                }.onFailure { error ->
                    Log.w(TAG, "screenStateReceiver onReceive failed", error)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(receiver, filter)
            }
            screenStateReceiver = receiver
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        runCatching {
            if (!settingsLoaded) return
            val settings = currentSettings
            if (!settings.isMasterEnabled) {
                overlayController?.dismiss()
                hasActiveTargetWindow = false
                syncMultiWindowWatchdog(hasMultiWindowTarget = false)
                return
            }

            val eventType = event?.eventType ?: return
            val kind = when (eventType) {
                AccessibilityEvent.TYPE_WINDOWS_CHANGED,
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                -> EventKind.WINDOW_OR_STATE_CHANGE
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> EventKind.CONTENT_CHANGE
                AccessibilityEvent.TYPE_VIEW_SELECTED,
                AccessibilityEvent.TYPE_VIEW_CLICKED,
                -> EventKind.INTERACTION
                else -> EventKind.OTHER
            }

            val eventPkg = event.packageName?.toString()
            val isTargetOrBrowserPackage =
                BlockedPlatform.fromPackageName(eventPkg) != null ||
                    (settings.blockBrowserShortsAndReels && SupportedBrowsers.isBrowser(eventPkg))

            if (!powerFilter.shouldScan(
                    kind = kind,
                    eventPackageName = eventPkg,
                    isScreenInteractive = isScreenInteractive,
                    hasActiveTargetWindow = hasActiveTargetWindow,
                    isTargetOrBrowserPackage = isTargetOrBrowserPackage,
                    nowMillis = System.currentTimeMillis(),
                )
            ) {
                return
            }

            val scanResult = scanInteractiveWindows(settings)
            hasActiveTargetWindow = scanResult.hasTargetWindow
            syncMultiWindowWatchdog(
                scanResult.hasMultiWindowTarget && isScreenInteractive && settings.isMasterEnabled,
            )
        }.onFailure { error ->
            Log.w(TAG, "onAccessibilityEvent failed", error)
        }
    }

    private fun scanInteractiveWindows(settings: BlockSettings): WindowScanResult = synchronized(scanLock) {
        runCatching {
            val allWindows = runCatching { windows }.getOrNull().orEmpty()
            // Do not filter out non-standard OEM freeform window types; skip only IME and our overlay.
            val candidateWindows = allWindows.filter { window ->
                window.type != AccessibilityWindowInfo.TYPE_INPUT_METHOD &&
                    window.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
            }

            if (candidateWindows.isEmpty()) {
                val fallbackRoot = rootInActiveWindow ?: run {
                    handleYouTubeUsageUpdate(
                        hasActiveYouTubeWindow = false,
                        youtubePresentation = WindowPresentation.FULLSCREEN,
                        settings = settings,
                    )
                    if (overlayController?.isShowing == true) {
                        overlayController?.dismiss()
                    }
                    return@runCatching WindowScanResult(
                        hasTargetWindow = false,
                        hasMultiWindowTarget = false,
                        foundBlockedContent = false,
                    )
                }
                var foundBlocked = false
                var hasTarget = false
                var hasYouTubeActive = false
                try {
                    val pkg = fallbackRoot.packageName?.toString()
                    val isTarget = BlockedPlatform.fromPackageName(pkg) != null
                    val isBrowser = settings.blockBrowserShortsAndReels && SupportedBrowsers.isBrowser(pkg)
                    if (pkg in BlockedPlatform.YOUTUBE_SHORTS.packageNames) {
                        hasYouTubeActive = true
                    } else if (SupportedBrowsers.isBrowser(pkg)) {
                        val browserUrl = AccessibilityNodeSnapshotter.findVisibleBrowserUrl(fallbackRoot)
                        if (ShortsDetector.isYouTubeBrowserUrl(browserUrl)) {
                            hasYouTubeActive = true
                        }
                    }
                    if (isTarget || isBrowser) {
                        hasTarget = true
                        val detection = detectForWindow(fallbackRoot, pkg, isBrowser, settings)
                        if (detection.shouldBlock && detection.platform != null) {
                            foundBlocked = true
                            if (overlayController?.isShowing != true) {
                                handleBlockedDetection(
                                    root = fallbackRoot,
                                    detection = detection,
                                    isBrowserWindow = isBrowser,
                                    presentation = WindowPresentation.FULLSCREEN,
                                    isFocused = true,
                                    bounds = null,
                                    settings = settings,
                                )
                            }
                        }
                    }
                } finally {
                    @Suppress("DEPRECATION")
                    fallbackRoot.recycle()
                }
                val limitBlocked = handleYouTubeUsageUpdate(
                    hasActiveYouTubeWindow = hasYouTubeActive,
                    youtubePresentation = WindowPresentation.FULLSCREEN,
                    settings = settings,
                )
                if (limitBlocked) {
                    foundBlocked = true
                }
                if (!foundBlocked && overlayController?.isShowing == true) {
                    overlayController?.dismiss()
                }
                return@runCatching WindowScanResult(
                    hasTargetWindow = hasTarget,
                    hasMultiWindowTarget = false,
                    foundBlockedContent = foundBlocked,
                )
            }

            val (displayWidth, displayHeight) = getCurrentDisplaySize()
            val isImeVisible = allWindows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
            val overlayVisible = overlayController?.isShowing == true

            data class MatchedTarget(
                val index: Int,
                val packageName: String,
                val isBrowser: Boolean,
                val bounds: WindowBounds,
                val isApplicationType: Boolean,
                val isFocused: Boolean,
            )

            val matchedTargets = ArrayList<MatchedTarget>(4)
            var substantialAppWindowCount = 0

            for (i in candidateWindows.indices) {
                val window = candidateWindows[i]
                val root = window.root ?: continue
                try {
                    val pkg = root.packageName?.toString() ?: continue
                    val rect = Rect()
                    window.getBoundsInScreen(rect)
                    val bounds = WindowBounds(rect.left, rect.top, rect.right, rect.bottom)

                    if (WindowTargetResolver.isSubstantialAppWindow(
                            bounds = bounds,
                            isApplicationType = window.type == AccessibilityWindowInfo.TYPE_APPLICATION,
                            packageName = pkg,
                        )
                    ) {
                        substantialAppWindowCount++
                    }

                    // Privacy: inspect ONLY YouTube, Instagram, and supported browser windows.
                    val isTarget = BlockedPlatform.fromPackageName(pkg) != null
                    val isBrowser = settings.blockBrowserShortsAndReels && SupportedBrowsers.isBrowser(pkg)
                    if (isTarget || isBrowser) {
                        matchedTargets.add(
                            MatchedTarget(
                                index = i,
                                packageName = pkg,
                                isBrowser = isBrowser,
                                bounds = bounds,
                                isApplicationType = window.type == AccessibilityWindowInfo.TYPE_APPLICATION,
                                isFocused = window.isFocused,
                            ),
                        )
                    }
                } finally {
                    @Suppress("DEPRECATION")
                    root.recycle()
                }
            }

            var hasMultiWindowTarget = false
            var foundBlockedContent = false
            var handledBlock = false
            var hasActiveYouTubeWindow = false
            var youtubePresentation = WindowPresentation.FULLSCREEN

            try {
                for (target in matchedTargets) {
                    val window = candidateWindows[target.index]
                    val root = window.root ?: continue
                    try {
                        val presentation = WindowTargetResolver.classifyWindow(
                            bounds = target.bounds,
                            displayWidth = displayWidth,
                            displayHeight = displayHeight,
                            appWindowCount = substantialAppWindowCount,
                            isImeVisible = isImeVisible,
                        )

                        if (presentation == WindowPresentation.MULTI_WINDOW_OR_POPUP) {
                            hasMultiWindowTarget = true
                        }

                        if (target.packageName in BlockedPlatform.YOUTUBE_SHORTS.packageNames) {
                            hasActiveYouTubeWindow = true
                            youtubePresentation = presentation
                        } else if (target.isBrowser) {
                            val url = AccessibilityNodeSnapshotter.findVisibleBrowserUrl(root)
                            if (ShortsDetector.isYouTubeBrowserUrl(url)) {
                                hasActiveYouTubeWindow = true
                                youtubePresentation = presentation
                            }
                        }

                        val detection = detectForWindow(root, target.packageName, target.isBrowser, settings)
                        if (detection.shouldBlock && detection.platform != null) {
                            foundBlockedContent = true
                            if (!overlayVisible && !handledBlock) {
                                handleBlockedDetection(
                                    root = root,
                                    detection = detection,
                                    isBrowserWindow = target.isBrowser,
                                    presentation = presentation,
                                    isFocused = target.isFocused,
                                    bounds = target.bounds,
                                    settings = settings,
                                )
                                handledBlock = true
                            }
                        }
                    } finally {
                        @Suppress("DEPRECATION")
                        root.recycle()
                    }
                }
            } finally {
                for (window in allWindows) {
                    @Suppress("DEPRECATION")
                    window.recycle()
                }
            }

            val limitBlocked = handleYouTubeUsageUpdate(
                hasActiveYouTubeWindow = hasActiveYouTubeWindow,
                youtubePresentation = youtubePresentation,
                settings = settings,
            )
            if (limitBlocked) {
                foundBlockedContent = true
            }

            // Auto-dismiss overlay if the user closed or navigated away from the blocked Shorts/Reels.
            if (overlayVisible && !foundBlockedContent) {
                overlayController?.dismiss()
            }

            WindowScanResult(
                hasTargetWindow = matchedTargets.isNotEmpty(),
                hasMultiWindowTarget = hasMultiWindowTarget,
                foundBlockedContent = foundBlockedContent,
            )
        }.getOrElse { error ->
            Log.w(TAG, "scanInteractiveWindows failed", error)
            WindowScanResult(
                hasTargetWindow = false,
                hasMultiWindowTarget = false,
                foundBlockedContent = false,
            )
        }
    }

    private fun detectForWindow(
        root: AccessibilityNodeInfo,
        packageName: String?,
        isBrowserWindow: Boolean,
        settings: BlockSettings,
    ): DetectionResult {
        if (isBrowserWindow) {
            val url = AccessibilityNodeSnapshotter.findVisibleBrowserUrl(root)
            return ShortsDetector.detectBrowserUrl(url, settings)
        }
        val targetPlatform = BlockedPlatform.fromPackageName(packageName) ?: return DetectionResult.NONE
        if (!settings.isBlockingEnabledFor(targetPlatform)) return DetectionResult.NONE

        val fastIds = when (targetPlatform) {
            BlockedPlatform.YOUTUBE_SHORTS -> ShortsDetector.YOUTUBE_FAST_VIEW_IDS
            BlockedPlatform.INSTAGRAM_REELS -> ShortsDetector.INSTAGRAM_FAST_VIEW_IDS
        }
        val matchedFastId = AccessibilityNodeSnapshotter.findFirstVisibleViewId(root, fastIds)
        if (matchedFastId != null) {
            return DetectionResult(
                shouldBlock = true,
                platform = targetPlatform,
                reason = "${targetPlatform.displayName} ${targetPlatform.featureName} 플레이어 감지 ($matchedFastId)",
            )
        }

        val snapshot = AccessibilityNodeSnapshotter.snapshot(root)
        return ShortsDetector.detect(packageName, snapshot, settings)
    }

    private fun handleBlockedDetection(
        root: AccessibilityNodeInfo,
        detection: DetectionResult,
        isBrowserWindow: Boolean,
        presentation: WindowPresentation,
        isFocused: Boolean,
        bounds: WindowBounds?,
        settings: BlockSettings,
    ) {
        val platform = detection.platform ?: return
        val decision = cooldownGuard.evaluate(platform, System.currentTimeMillis())
        val escapePlan = WindowTargetResolver.chooseEscapePlan(
            presentation = presentation,
            isFocused = isFocused,
            directive = decision.directive,
        )
        Log.d(
            TAG,
            "platform=$platform browser=$isBrowserWindow presentation=$presentation focused=$isFocused bounds=$bounds reason=${detection.reason} directive=${decision.directive} escapePlan=$escapePlan",
        )
        if (escapePlan == EscapePlan.NONE) return

        val isMultiWindow = presentation == WindowPresentation.MULTI_WINDOW_OR_POPUP
        val displayReason = if (isMultiWindow && !detection.reason.startsWith("[")) {
            "[팝업/분할창] ${detection.reason}"
        } else {
            detection.reason
        }

        var showedSystemOverlay = false
        when (escapePlan) {
            EscapePlan.NONE -> return
            EscapePlan.GLOBAL_BACK -> {
                performGlobalAction(GLOBAL_ACTION_BACK)
                if (settings.actionMode == BlockActionMode.BLOCK_SCREEN) {
                    BlockedOverlayActivity.launch(this, platform, displayReason)
                }
            }
            EscapePlan.IN_WINDOW_ESCAPE_THEN_BACK -> {
                val escapedInWindow = tryEscapeInWindow(root, platform, isBrowserWindow)
                if (!escapedInWindow) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    showSystemBlockerOverlay(
                        platform = platform,
                        reason = displayReason,
                        isMultiWindow = isMultiWindow,
                        isBrowserWindow = isBrowserWindow,
                    )
                    showedSystemOverlay = true
                }
            }
            EscapePlan.IN_WINDOW_ESCAPE_THEN_OVERLAY_AND_HOME -> {
                val escapedInWindow =
                    if (!isFocused && decision.directive == BlockDirective.PERFORM_BACK) {
                        tryEscapeInWindow(root, platform, isBrowserWindow)
                    } else {
                        false
                    }
                if (!escapedInWindow) {
                    if (!isMultiWindow) {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                    }
                    showSystemBlockerOverlay(
                        platform = platform,
                        reason = displayReason,
                        isMultiWindow = isMultiWindow,
                        isBrowserWindow = isBrowserWindow,
                    )
                    showedSystemOverlay = true
                }
            }
        }

        if (!showedSystemOverlay && isMultiWindow && settings.actionMode == BlockActionMode.BLOCK_SCREEN) {
            showSystemBlockerOverlay(
                platform = platform,
                reason = displayReason,
                isMultiWindow = true,
                isBrowserWindow = isBrowserWindow,
            )
        }

        if (decision.shouldRecordStat) {
            val repository = (application as ReelsBanApp).repository
            serviceScope?.launch {
                val todayCount = repository.recordBlock(platform, displayReason)
                overlayController?.updateTodayCount(todayCount)
                if (settings.showToastFeedback) {
                    mainHandler.post {
                        activeToast?.cancel()
                        val toast = Toast.makeText(
                            applicationContext,
                            "${platform.featureName} 차단됨 · 오늘 ${todayCount}번째 방어",
                            Toast.LENGTH_SHORT,
                        )
                        activeToast = toast
                        toast.show()
                    }
                }
            }
        }
    }

    private fun tryEscapeInWindow(
        root: AccessibilityNodeInfo,
        platform: BlockedPlatform,
        isBrowserWindow: Boolean,
    ): Boolean {
        if (isBrowserWindow) {
            return AccessibilityNodeSnapshotter.tryClickInWindowBackButton(root)
        }
        return when (platform) {
            BlockedPlatform.INSTAGRAM_REELS -> {
                AccessibilityNodeSnapshotter.tryClickInstagramFeedTab(root) ||
                    AccessibilityNodeSnapshotter.tryClickHomeTab(root) ||
                    AccessibilityNodeSnapshotter.tryClickInWindowBackButton(root)
            }
            BlockedPlatform.YOUTUBE_SHORTS -> {
                AccessibilityNodeSnapshotter.tryClickHomeTab(root) ||
                    AccessibilityNodeSnapshotter.tryClickInWindowBackButton(root)
            }
        }
    }

    private fun showSystemBlockerOverlay(
        platform: BlockedPlatform,
        reason: String,
        isMultiWindow: Boolean,
        isBrowserWindow: Boolean,
    ) {
        overlayController?.show(
            platform = platform,
            reason = reason,
            isMultiWindow = isMultiWindow,
            todayCount = null,
            onEscapeClick = {
                mainHandler.post {
                    attemptOverlayEscape(platform, isMultiWindow, isBrowserWindow)
                }
            },
            onOpenAppClick = {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                startActivity(intent)
            },
        )
    }

    private fun attemptOverlayEscape(
        platform: BlockedPlatform,
        isMultiWindow: Boolean,
        isBrowserWindow: Boolean,
    ) {
        runCatching {
            val allWindows = runCatching { windows }.getOrNull().orEmpty()
            try {
                for (window in allWindows) {
                    val root = window.root ?: continue
                    try {
                        val pkg = root.packageName?.toString()
                        val matchesTarget = if (isBrowserWindow) {
                            SupportedBrowsers.isBrowser(pkg)
                        } else {
                            pkg in platform.packageNames
                        }
                        if (matchesTarget) {
                            val escaped = tryEscapeInWindow(root, platform, isBrowserWindow)
                            if (!escaped && (!isMultiWindow || window.isFocused)) {
                                performGlobalAction(GLOBAL_ACTION_BACK)
                            }
                            break
                        }
                    } finally {
                        @Suppress("DEPRECATION")
                        root.recycle()
                    }
                }
            } finally {
                for (window in allWindows) {
                    @Suppress("DEPRECATION")
                    window.recycle()
                }
            }
            if (isMultiWindow && isScreenInteractive && currentSettings.isMasterEnabled) {
                syncMultiWindowWatchdog(hasMultiWindowTarget = true)
            }
        }.onFailure { error ->
            Log.w(TAG, "attemptOverlayEscape failed", error)
        }
    }

    private fun handleYouTubeUsageUpdate(
        hasActiveYouTubeWindow: Boolean,
        youtubePresentation: WindowPresentation,
        settings: BlockSettings,
    ): Boolean {
        val nowMillis = System.currentTimeMillis()
        val todayIso = LocalDate.now().toString()
        val limitEnabled = settings.isMasterEnabled && settings.youtubeDailyLimitEnabled
        val snapshot = youtubeUsageTracker.sync(
            isYouTubeActive = hasActiveYouTubeWindow,
            isScreenInteractive = isScreenInteractive,
            limitEnabled = limitEnabled,
            limitMinutes = settings.youtubeDailyLimitMinutes,
            nowMillis = nowMillis,
            todayIso = todayIso,
        )
        val usedSeconds = (snapshot.usedMillis / 1_000L).toInt().coerceAtLeast(0)
        val dateChanged = snapshot.dateIso != lastPersistedUsageDate
        val shouldPersist =
            dateChanged ||
                (!hasActiveYouTubeWindow && usedSeconds != lastPersistedUsageSeconds) ||
                kotlin.math.abs(usedSeconds - lastPersistedUsageSeconds) >= 15 ||
                snapshot.isLimitReached
        if (shouldPersist) {
            persistYouTubeUsage(snapshot.dateIso, usedSeconds)
        }

        if (snapshot.shouldWarnFiveMinutesLeft && settings.showToastFeedback) {
            mainHandler.post {
                activeToast?.cancel()
                val toast = Toast.makeText(
                    applicationContext,
                    "유튜브 오늘 남은 시간 5분",
                    Toast.LENGTH_SHORT,
                )
                activeToast = toast
                toast.show()
            }
        }

        val shouldRunTimer =
            hasActiveYouTubeWindow && isScreenInteractive && limitEnabled && !snapshot.isLimitReached
        syncYouTubeUsageTimer(shouldRun = shouldRunTimer, remainingMillis = snapshot.remainingMillis)

        if (hasActiveYouTubeWindow && limitEnabled && snapshot.isLimitReached) {
            if (overlayController?.isShowing != true) {
                overlayController?.showDailyLimit(
                    limitMinutes = settings.youtubeDailyLimitMinutes.coerceIn(5, 480),
                    usedSeconds = usedSeconds,
                    isMultiWindow = youtubePresentation == WindowPresentation.MULTI_WINDOW_OR_POPUP,
                    onGoHomeClick = {
                        mainHandler.post { performGlobalAction(GLOBAL_ACTION_HOME) }
                    },
                    onOpenAppClick = {
                        val intent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        startActivity(intent)
                    },
                )
            }
            if (youtubePresentation == WindowPresentation.FULLSCREEN) {
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
            return true
        }
        return false
    }

    private fun flushYouTubeUsage(isYouTubeActive: Boolean, isScreenInteractive: Boolean) {
        val nowMillis = System.currentTimeMillis()
        val todayIso = LocalDate.now().toString()
        val settings = currentSettings
        val snapshot = youtubeUsageTracker.sync(
            isYouTubeActive = isYouTubeActive,
            isScreenInteractive = isScreenInteractive,
            limitEnabled = settings.isMasterEnabled && settings.youtubeDailyLimitEnabled,
            limitMinutes = settings.youtubeDailyLimitMinutes,
            nowMillis = nowMillis,
            todayIso = todayIso,
        )
        val usedSeconds = (snapshot.usedMillis / 1_000L).toInt().coerceAtLeast(0)
        if (snapshot.dateIso != lastPersistedUsageDate || usedSeconds != lastPersistedUsageSeconds) {
            persistYouTubeUsage(snapshot.dateIso, usedSeconds)
        }
    }

    private fun persistYouTubeUsage(dateIso: String, usedSeconds: Int) {
        lastPersistedUsageDate = dateIso
        lastPersistedUsageSeconds = usedSeconds
        val repository = (application as ReelsBanApp).repository
        serviceScope?.launch {
            repository.saveTodayYouTubeUsageSeconds(dateIso, usedSeconds)
        }
    }

    private fun syncYouTubeUsageTimer(shouldRun: Boolean, remainingMillis: Long) {
        if (!shouldRun) {
            youtubeUsageTimerJob?.cancel()
            youtubeUsageTimerJob = null
            return
        }
        val scope = serviceScope ?: return
        val delayMillis = minOf(YOUTUBE_USAGE_TIMER_MAX_MS, remainingMillis.coerceAtLeast(1_000L))
        if (youtubeUsageTimerJob?.isActive == true && delayMillis >= YOUTUBE_USAGE_TIMER_MAX_MS) {
            return
        }
        youtubeUsageTimerJob?.cancel()
        youtubeUsageTimerJob = scope.launch(Dispatchers.Main.immediate) {
            delay(delayMillis)
            if (!isActive || !isScreenInteractive || !currentSettings.isMasterEnabled) return@launch
            val result = scanInteractiveWindows(currentSettings)
            hasActiveTargetWindow = result.hasTargetWindow
        }
    }

    private fun syncMultiWindowWatchdog(hasMultiWindowTarget: Boolean) {
        if (!hasMultiWindowTarget || !isScreenInteractive) {
            multiWindowWatchdogJob?.cancel()
            multiWindowWatchdogJob = null
            return
        }

        if (multiWindowWatchdogJob?.isActive == true) return
        val scope = serviceScope ?: return

        multiWindowWatchdogJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                delay(MULTI_WINDOW_WATCHDOG_INTERVAL_MS)
                val settings = currentSettings
                if (!settings.isMasterEnabled || !isScreenInteractive) break
                val scanResult = scanInteractiveWindows(settings)
                hasActiveTargetWindow = scanResult.hasTargetWindow
                if (!scanResult.hasMultiWindowTarget) break
            }
            multiWindowWatchdogJob = null
        }
    }

    override fun onInterrupt() {
        // No continuous feedback to interrupt.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun getCurrentDisplaySize(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val bounds = runCatching { wm?.maximumWindowMetrics?.bounds }.getOrNull()
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val metrics = resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }

    private fun cleanup() {
        flushYouTubeUsage(isYouTubeActive = false, isScreenInteractive = false)
        _isConnected.value = false
        settingsLoaded = false
        hasActiveTargetWindow = false
        activeToast?.cancel()
        activeToast = null
        screenStateReceiver?.let { receiver ->
            runCatching { unregisterReceiver(receiver) }
        }
        screenStateReceiver = null
        overlayController?.dismiss()
        overlayController = null
        multiWindowWatchdogJob?.cancel()
        multiWindowWatchdogJob = null
        youtubeUsageTimerJob?.cancel()
        youtubeUsageTimerJob = null
        powerFilter.reset()
        cooldownGuard.reset()
        serviceScope?.cancel()
        serviceScope = null
    }

    companion object {
        private const val TAG = "ReelsBanBlocker"
        private const val MULTI_WINDOW_WATCHDOG_INTERVAL_MS = 1_100L
        private const val YOUTUBE_USAGE_TIMER_MAX_MS = 30_000L

        private val _isConnected = MutableStateFlow(false)
        val isConnectedFlow: StateFlow<Boolean> = _isConnected.asStateFlow()

        val isConnected: Boolean
            get() = _isConnected.value
    }
}
