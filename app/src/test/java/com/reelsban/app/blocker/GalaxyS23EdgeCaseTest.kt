package com.reelsban.app.blocker

import com.reelsban.app.model.BlockSettings
import com.reelsban.app.model.BlockedPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Targeted edge-case tests for Samsung Galaxy S23 (SM-S911N, 1080x2340, 120Hz, One UI).
 */
class GalaxyS23EdgeCaseTest {

    private val defaultSettings = BlockSettings()

    @Test
    fun s23PortraitWith3ButtonNavBarIsFullscreen() {
        val presentation = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 0, top = 0, right = 1080, bottom = 2100),
            displayWidth = 1080,
            displayHeight = 2340,
            appWindowCount = 1,
            isImeVisible = false,
        )
        assertEquals(WindowPresentation.FULLSCREEN, presentation)
    }

    @Test
    fun s23LandscapeFullscreenIsNotMisclassifiedAsPopup() {
        val presentation = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 0, top = 0, right = 2200, bottom = 1080),
            displayWidth = 2340,
            displayHeight = 1080,
            appWindowCount = 1,
            isImeVisible = false,
        )
        assertEquals(WindowPresentation.FULLSCREEN, presentation)
    }

    @Test
    fun s23SamsungKeyboardResizeInFullscreenIsNotPopup() {
        val presentation = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 0, top = 0, right = 1080, bottom = 1320),
            displayWidth = 1080,
            displayHeight = 2340,
            appWindowCount = 1,
            isImeVisible = true,
        )
        assertEquals(WindowPresentation.FULLSCREEN, presentation)
    }

    @Test
    fun s23FreeformPopupEvenWithKeyboardOpenIsStillPopup() {
        val presentation = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 90, top = 220, right = 990, bottom = 1450),
            displayWidth = 1080,
            displayHeight = 2340,
            appWindowCount = 1,
            isImeVisible = true,
        )
        assertEquals(WindowPresentation.MULTI_WINDOW_OR_POPUP, presentation)
    }

    @Test
    fun s23SplitScreenTopAndBottomAreMultiWindow() {
        val top = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 0, top = 0, right = 1080, bottom = 1140),
            displayWidth = 1080,
            displayHeight = 2340,
            appWindowCount = 2,
            isImeVisible = false,
        )
        assertEquals(WindowPresentation.MULTI_WINDOW_OR_POPUP, top)
    }

    @Test
    fun s23EdgePanelAndOneHandOperationDoNotCountAsAppWindows() {
        val full = WindowBounds(0, 0, 1080, 2340)
        val excluded = listOf(
            "com.samsung.android.app.cocktailbarservice",
            "com.samsung.android.sidegesturepad",
            "com.samsung.android.honeyboard",
            "com.samsung.android.app.smartcapture",
            "com.android.systemui",
        )
        for (pkg in excluded) {
            assertFalse(
                "Expected $pkg to be excluded",
                WindowTargetResolver.isSubstantialAppWindow(
                    bounds = full,
                    isApplicationType = true,
                    packageName = pkg,
                ),
            )
        }
    }

    @Test
    fun s23SamsungInternetAndCustomTabsUrlsBlocked() {
        val ytShort = UiNode(children = listOf(UiNode(text = "m.youtube.com/shorts/s23test")))
        val igReel = UiNode(children = listOf(UiNode(text = "https://www.instagram.com/reel/s23reel/")))
        val ytWatch = UiNode(children = listOf(UiNode(text = "https://m.youtube.com/watch?v=abc123")))
        val naver = UiNode(children = listOf(UiNode(text = "https://m.naver.com")))
        val igDm = UiNode(children = listOf(UiNode(text = "https://www.instagram.com/direct/inbox/")))

        assertEquals(
            BlockedPlatform.YOUTUBE_SHORTS,
            ShortsDetector.detect("com.sec.android.app.sbrowser", ytShort, defaultSettings).platform,
        )
        assertEquals(
            BlockedPlatform.INSTAGRAM_REELS,
            ShortsDetector.detect("com.android.chrome", igReel, defaultSettings).platform,
        )
        assertFalse(ShortsDetector.detect("com.sec.android.app.sbrowser", ytWatch, defaultSettings).shouldBlock)
        assertFalse(ShortsDetector.detect("com.sec.android.app.sbrowser", naver, defaultSettings).shouldBlock)
        assertFalse(ShortsDetector.detect("com.android.chrome", igDm, defaultSettings).shouldBlock)
    }

    @Test
    fun s23HighRefresh120HzScrollBurstStaysThrottled() {
        val filter = EventPowerFilter(contentThrottleMillis = 180L)
        var kakaoScans = 0
        for (i in 0 until 1_000) {
            if (filter.shouldScan(
                    kind = EventKind.CONTENT_CHANGE,
                    eventPackageName = "com.kakao.talk",
                    isScreenInteractive = true,
                    hasActiveTargetWindow = false,
                    isTargetOrBrowserPackage = false,
                    nowMillis = i * 8L,
                )
            ) {
                kakaoScans++
            }
        }
        assertEquals(0, kakaoScans)

        var ytScans = 0
        for (i in 0 until 100) {
            if (filter.shouldScan(
                    kind = EventKind.CONTENT_CHANGE,
                    eventPackageName = "com.google.android.youtube",
                    isScreenInteractive = true,
                    hasActiveTargetWindow = true,
                    isTargetOrBrowserPackage = true,
                    nowMillis = 10_000L + i * 10L,
                )
            ) {
                ytScans++
            }
        }
        assertTrue("Expected <= 6 scans in 1s, got $ytScans", ytScans <= 6)
    }
}
