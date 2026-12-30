package com.reelsban.app.blocker

import com.reelsban.app.model.BlockSettings
import com.reelsban.app.model.BlockedPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Compatibility tests tailored for Samsung Galaxy Tab S7 (SM-T870/T875,
 * 2560x1600 landscape / 1600x2560 portrait, One UI Tablet Taskbar & DeX, Android 13 / API 33).
 */
class GalaxyTabS7CompatibilityTest {

    private val defaultSettings = BlockSettings()

    @Test
    fun tabS7LandscapeAndPortraitWithPersistentTaskbarAreFullscreen() {
        val landscape = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 0, top = 48, right = 2560, bottom = 1480),
            displayWidth = 2560,
            displayHeight = 1600,
            appWindowCount = 1,
            isImeVisible = false,
        )
        assertEquals(WindowPresentation.FULLSCREEN, landscape)

        val portrait = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 0, top = 48, right = 1600, bottom = 2440),
            displayWidth = 1600,
            displayHeight = 2560,
            appWindowCount = 1,
            isImeVisible = false,
        )
        assertEquals(WindowPresentation.FULLSCREEN, portrait)
    }

    @Test
    fun tabS7CenteredInstagramLetterboxAndKeyboardResizeStayFullscreen() {
        val centeredLetterbox = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 780, top = 48, right = 1780, bottom = 1480),
            displayWidth = 2560,
            displayHeight = 1600,
            appWindowCount = 1,
            isImeVisible = false,
        )
        assertEquals(WindowPresentation.FULLSCREEN, centeredLetterbox)

        val withSamsungKeyboard = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 0, top = 48, right = 2560, bottom = 760),
            displayWidth = 2560,
            displayHeight = 1600,
            appWindowCount = 1,
            isImeVisible = true,
        )
        assertEquals(WindowPresentation.FULLSCREEN, withSamsungKeyboard)
    }

    @Test
    fun tabS7SplitScreenAndDexFloatingWindowsAreMultiWindowOrPopup() {
        val twoWaySplit = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 0, top = 48, right = 1272, bottom = 1480),
            displayWidth = 2560,
            displayHeight = 1600,
            appWindowCount = 2,
        )
        assertEquals(WindowPresentation.MULTI_WINDOW_OR_POPUP, twoWaySplit)

        val threeWaySplit = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 1288, top = 48, right = 2560, bottom = 760),
            displayWidth = 2560,
            displayHeight = 1600,
            appWindowCount = 3,
        )
        assertEquals(WindowPresentation.MULTI_WINDOW_OR_POPUP, threeWaySplit)

        val dexFreeform = WindowTargetResolver.classifyWindow(
            bounds = WindowBounds(left = 200, top = 150, right = 1480, bottom = 950),
            displayWidth = 2560,
            displayHeight = 1600,
            appWindowCount = 1,
        )
        assertEquals(WindowPresentation.MULTI_WINDOW_OR_POPUP, dexFreeform)
    }

    @Test
    fun tabS7DexSystemWindowsAreExcludedFromAppWindowCount() {
        val fullBounds = WindowBounds(0, 0, 2560, 1600)
        assertFalse(
            WindowTargetResolver.isSubstantialAppWindow(
                bounds = fullBounds,
                isApplicationType = true,
                packageName = "com.samsung.android.desktopmode.uiservice",
            ),
        )
        assertFalse(
            WindowTargetResolver.isSubstantialAppWindow(
                bounds = fullBounds,
                isApplicationType = true,
                packageName = "com.sec.android.app.desktoplauncher",
            ),
        )
        assertTrue(
            WindowTargetResolver.isSubstantialAppWindow(
                bounds = WindowBounds(200, 150, 1480, 950),
                isApplicationType = true,
                packageName = "com.instagram.android",
            ),
        )
    }

    @Test
    fun tabS7NavigationRailShortsAndReelsDetectionPreservesStoriesAndDms() {
        val ytShortsKo = UiNode(
            children = listOf(UiNode(contentDescription = "쇼츠", isSelected = true)),
        )
        assertEquals(
            BlockedPlatform.YOUTUBE_SHORTS,
            ShortsDetector.detect("com.google.android.youtube", ytShortsKo, defaultSettings).platform,
        )

        val ytShortsEn = UiNode(
            children = listOf(UiNode(text = "Shorts", isSelected = true)),
        )
        assertTrue(ShortsDetector.detect("com.google.android.youtube", ytShortsEn, defaultSettings).shouldBlock)

        val ytShortsJa = UiNode(
            children = listOf(UiNode(contentDescription = "ショート", isSelected = true)),
        )
        assertTrue(ShortsDetector.detect("com.google.android.youtube", ytShortsJa, defaultSettings).shouldBlock)

        val igReelsRail = UiNode(
            children = listOf(UiNode(contentDescription = "릴스", isSelected = true)),
        )
        assertEquals(
            BlockedPlatform.INSTAGRAM_REELS,
            ShortsDetector.detect("com.instagram.android", igReelsRail, defaultSettings).platform,
        )

        val igStoryViewer = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.instagram.android:id/reel_viewer_root"),
                UiNode(contentDescription = "릴스"),
                UiNode(text = "원본 오디오"),
            ),
        )
        assertFalse(ShortsDetector.detect("com.instagram.android", igStoryViewer, defaultSettings).shouldBlock)

        val igDirectThread = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.instagram.android:id/message_list"),
                UiNode(contentDescription = "릴스"),
                UiNode(text = "원본 오디오"),
            ),
        )
        assertFalse(ShortsDetector.detect("com.instagram.android", igDirectThread, defaultSettings).shouldBlock)
    }
}
