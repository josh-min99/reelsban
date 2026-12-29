package com.reelsban.app.blocker

import com.reelsban.app.model.BlockSettings
import com.reelsban.app.model.BlockedPlatform
import com.reelsban.app.model.SupportedBrowsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiDeviceCompatibilityTest {

    private val defaultSettings = BlockSettings()

    @Test
    fun galaxyS23AndZFlipAndCompactHdWindowsClassifiedCorrectly() {
        // Galaxy S23 (1080x2340)
        assertEquals(
            WindowPresentation.FULLSCREEN,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(0, 0, 1080, 2340),
                displayWidth = 1080,
                displayHeight = 2340,
                appWindowCount = 1,
            ),
        )
        assertEquals(
            WindowPresentation.MULTI_WINDOW_OR_POPUP,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(100, 200, 960, 1500),
                displayWidth = 1080,
                displayHeight = 2340,
                appWindowCount = 1,
            ),
        )

        // Galaxy Z Flip (1080x2640)
        assertEquals(
            WindowPresentation.FULLSCREEN,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(0, 0, 1080, 2500),
                displayWidth = 1080,
                displayHeight = 2640,
                appWindowCount = 1,
            ),
        )
        // Side-pinned tall narrow window is NOT centered letterbox -> popup
        assertEquals(
            WindowPresentation.MULTI_WINDOW_OR_POPUP,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(420, 0, 1080, 2500),
                displayWidth = 1080,
                displayHeight = 2640,
                appWindowCount = 1,
            ),
        )

        // Compact HD phones (720x1280 and 480x854)
        assertEquals(
            WindowPresentation.FULLSCREEN,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(0, 0, 720, 1180),
                displayWidth = 720,
                displayHeight = 1280,
                appWindowCount = 1,
            ),
        )
        assertEquals(
            WindowPresentation.MULTI_WINDOW_OR_POPUP,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(60, 120, 660, 920),
                displayWidth = 720,
                displayHeight = 1280,
                appWindowCount = 1,
            ),
        )
        assertEquals(
            WindowPresentation.FULLSCREEN,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(0, 0, 480, 800),
                displayWidth = 480,
                displayHeight = 854,
                appWindowCount = 1,
            ),
        )
    }

    @Test
    fun foldableAndTabletCenteredLetterboxIsFullscreenWhileSplitAndFreeformAreMultiWindow() {
        // Galaxy Z Fold unfolded (1812x2176) centered letterbox
        assertEquals(
            WindowPresentation.FULLSCREEN,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(366, 0, 1446, 2176),
                displayWidth = 1812,
                displayHeight = 2176,
                appWindowCount = 1,
            ),
        )
        // Z Fold side-by-side split screen
        assertEquals(
            WindowPresentation.MULTI_WINDOW_OR_POPUP,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(0, 0, 900, 2176),
                displayWidth = 1812,
                displayHeight = 2176,
                appWindowCount = 2,
            ),
        )
        // Z Fold freeform popup
        assertEquals(
            WindowPresentation.MULTI_WINDOW_OR_POPUP,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(200, 260, 1200, 1600),
                displayWidth = 1812,
                displayHeight = 2176,
                appWindowCount = 1,
            ),
        )

        // Galaxy Tab S9 landscape (2560x1600) centered letterbox
        assertEquals(
            WindowPresentation.FULLSCREEN,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(780, 0, 1780, 1520),
                displayWidth = 2560,
                displayHeight = 1600,
                appWindowCount = 1,
            ),
        )
        // Galaxy Tab S9 DeX / freeform window
        assertEquals(
            WindowPresentation.MULTI_WINDOW_OR_POPUP,
            WindowTargetResolver.classifyWindow(
                bounds = WindowBounds(100, 100, 900, 1400),
                displayWidth = 2560,
                displayHeight = 1600,
                appWindowCount = 1,
            ),
        )
    }

    @Test
    fun oemSystemOverlaysAreExcludedAcrossPixelXiaomiOppoVivo() {
        val fullBounds = WindowBounds(0, 0, 1200, 2670)
        val excludedPackages = listOf(
            "com.google.android.inputmethod.latin",
            "com.miui.securitycenter",
            "com.miui.systemAdSolution",
            "com.xiaomi.misettings",
            "com.sohu.inputmethod.sogou.xiaomi",
            "com.oplus.smartsidebar",
            "com.coloros.smartsidebar",
            "com.oplus.gesture",
            "com.vivo.smartmultiwindow",
        )
        for (pkg in excludedPackages) {
            assertFalse(
                "Expected $pkg to be excluded",
                WindowTargetResolver.isSubstantialAppWindow(
                    bounds = fullBounds,
                    isApplicationType = true,
                    packageName = pkg,
                ),
            )
        }
        assertTrue(
            WindowTargetResolver.isSubstantialAppWindow(
                bounds = WindowBounds(0, 0, 1080, 2400),
                isApplicationType = true,
                packageName = "app.rvx.android.youtube",
            ),
        )
    }

    @Test
    fun oemBrowsersAndRvxVariantSupported() {
        val oemBrowsers = listOf(
            "com.mi.globalbrowser",
            "com.android.browser",
            "com.heytap.browser",
            "com.coloros.browser",
            "com.vivo.browser",
            "com.kiwibrowser.browser",
            "com.vivaldi.browser",
            "org.mozilla.firefox_beta",
            "org.mozilla.fenix",
        )
        val shortsUrlNode = UiNode(children = listOf(UiNode(text = "https://m.youtube.com/shorts/oem123")))
        val reelsUrlNode = UiNode(children = listOf(UiNode(text = "https://www.instagram.com/reels/oem456/")))

        for (browser in oemBrowsers) {
            assertTrue("Expected browser supported: $browser", SupportedBrowsers.isBrowser(browser))
            assertEquals(
                BlockedPlatform.YOUTUBE_SHORTS,
                ShortsDetector.detect(browser, shortsUrlNode, defaultSettings).platform,
            )
            assertEquals(
                BlockedPlatform.INSTAGRAM_REELS,
                ShortsDetector.detect(browser, reelsUrlNode, defaultSettings).platform,
            )
        }

        // RVX YouTube variant
        assertEquals(
            BlockedPlatform.YOUTUBE_SHORTS,
            BlockedPlatform.fromPackageName("app.rvx.android.youtube"),
        )
        val rvxShortsTree = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "app.rvx.android.youtube:id/reel_player_page_container"),
            ),
        )
        assertTrue(ShortsDetector.detect("app.rvx.android.youtube", rvxShortsTree, defaultSettings).shouldBlock)
        val rvxWatchTree = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "app.rvx.android.youtube:id/watch_player"),
            ),
        )
        assertFalse(ShortsDetector.detect("app.rvx.android.youtube", rvxWatchTree, defaultSettings).shouldBlock)
    }

    @Test
    fun multiLocaleDetectionCoversJapaneseChineseSpanishFrenchGermanWithoutFalsePositives() {
        // Japanese YouTube Shorts tab & compact popup UI
        val jaYtTab = UiNode(
            children = listOf(UiNode(contentDescription = "ショート", isSelected = true)),
        )
        assertTrue(ShortsDetector.detect("com.google.android.youtube", jaYtTab, defaultSettings).shouldBlock)

        val jaSearchChip = UiNode(
            children = listOf(
                UiNode(
                    viewIdResourceName = "com.google.android.youtube:id/search_filter_chip",
                    text = "ショート",
                    isSelected = true,
                ),
            ),
        )
        assertFalse(ShortsDetector.detect("com.google.android.youtube", jaSearchChip, defaultSettings).shouldBlock)

        val jaYtCompact = UiNode(
            children = listOf(
                UiNode(contentDescription = "リミックス"),
                UiNode(text = "このサウンドを使用"),
            ),
        )
        assertTrue(ShortsDetector.detect("com.google.android.youtube", jaYtCompact, defaultSettings).shouldBlock)

        // Chinese YouTube Shorts tab
        val zhYtTab = UiNode(
            children = listOf(UiNode(text = "短视频", isSelected = true)),
        )
        assertTrue(ShortsDetector.detect("com.google.android.youtube", zhYtTab, defaultSettings).shouldBlock)

        // Japanese Instagram Reels tab, compact UI, and For you feed
        val jaIgTab = UiNode(
            children = listOf(UiNode(contentDescription = "リールタブ", isSelected = true)),
        )
        assertTrue(ShortsDetector.detect("com.instagram.android", jaIgTab, defaultSettings).shouldBlock)

        val jaIgCompact = UiNode(
            children = listOf(
                UiNode(text = "リール"),
                UiNode(text = "オリジナル音源"),
            ),
        )
        assertTrue(ShortsDetector.detect("com.instagram.android", jaIgCompact, defaultSettings).shouldBlock)

        val jaIgForYou = UiNode(
            children = listOf(
                UiNode(text = "フィード", isSelected = false),
                UiNode(text = "おすすめ", isSelected = false),
                UiNode(text = "フォロー"),
                UiNode(contentDescription = "コメント"),
            ),
        )
        assertTrue(ShortsDetector.detect("com.instagram.android", jaIgForYou, defaultSettings).shouldBlock)

        val jaIgFeedSelected = UiNode(
            children = listOf(
                UiNode(text = "フィード", isSelected = true),
                UiNode(text = "おすすめ", isSelected = false),
                UiNode(text = "フォロー"),
                UiNode(contentDescription = "コメント"),
            ),
        )
        assertFalse(ShortsDetector.detect("com.instagram.android", jaIgFeedSelected, defaultSettings).shouldBlock)

        val jaIgStory = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.instagram.android:id/reel_viewer_root"),
                UiNode(text = "リール"),
                UiNode(text = "オリジナル音源"),
            ),
        )
        assertFalse(ShortsDetector.detect("com.instagram.android", jaIgStory, defaultSettings).shouldBlock)

        // Spanish Instagram For you
        val esIgForYou = UiNode(
            children = listOf(
                UiNode(text = "Feed", isSelected = false),
                UiNode(text = "Para ti", isSelected = false),
                UiNode(text = "Seguir"),
                UiNode(contentDescription = "Comentar"),
            ),
        )
        assertTrue(ShortsDetector.detect("com.instagram.android", esIgForYou, defaultSettings).shouldBlock)

        // French Instagram compact & For you
        val frIgCompact = UiNode(
            children = listOf(
                UiNode(text = "Reels"),
                UiNode(text = "Audio original"),
            ),
        )
        assertTrue(ShortsDetector.detect("com.instagram.android", frIgCompact, defaultSettings).shouldBlock)

        val frIgForYou = UiNode(
            children = listOf(
                UiNode(text = "Fil", isSelected = false),
                UiNode(text = "Pour vous", isSelected = false),
                UiNode(text = "Suivre"),
                UiNode(contentDescription = "Share"),
            ),
        )
        assertTrue(ShortsDetector.detect("com.instagram.android", frIgForYou, defaultSettings).shouldBlock)

        // German Instagram compact & For you
        val deIgCompact = UiNode(
            children = listOf(
                UiNode(text = "Reels"),
                UiNode(text = "Originalton"),
            ),
        )
        assertTrue(ShortsDetector.detect("com.instagram.android", deIgCompact, defaultSettings).shouldBlock)

        val deIgForYou = UiNode(
            children = listOf(
                UiNode(text = "Feed", isSelected = false),
                UiNode(text = "Für dich", isSelected = false),
                UiNode(text = "Folgen"),
                UiNode(contentDescription = "Comment"),
            ),
        )
        assertTrue(ShortsDetector.detect("com.instagram.android", deIgForYou, defaultSettings).shouldBlock)
    }

    @Test
    fun oemPowerGuideMatrixCoversMajorAndroidManufacturers() {
        val cases = listOf(
            Triple("samsung", "samsung", OemFamily.SAMSUNG),
            Triple("Xiaomi", "Xiaomi", OemFamily.XIAOMI),
            Triple("Xiaomi", "Redmi", OemFamily.XIAOMI),
            Triple("Xiaomi", "POCO", OemFamily.XIAOMI),
            Triple("OPPO", "OPPO", OemFamily.OPPO_ONEPLUS_REALME),
            Triple("OnePlus", "OnePlus", OemFamily.OPPO_ONEPLUS_REALME),
            Triple("realme", "realme", OemFamily.OPPO_ONEPLUS_REALME),
            Triple("vivo", "vivo", OemFamily.VIVO),
            Triple("vivo", "iQOO", OemFamily.VIVO),
            Triple("HUAWEI", "HUAWEI", OemFamily.HUAWEI_HONOR),
            Triple("HONOR", "HONOR", OemFamily.HUAWEI_HONOR),
            Triple("Google", "google", OemFamily.GOOGLE_STOCK),
            Triple("Nothing", "Nothing", OemFamily.GOOGLE_STOCK),
            Triple("motorola", "motorola", OemFamily.GOOGLE_STOCK),
            Triple("Sony", "Sony", OemFamily.GOOGLE_STOCK),
            Triple("UnknownVendor", "UnknownBrand", OemFamily.OTHER),
        )

        for ((manufacturer, brand, expectedFamily) in cases) {
            val guide = DeviceCompatibility.getOemPowerGuide(manufacturer, brand)
            assertEquals("Unexpected family for $manufacturer/$brand", expectedFamily, guide.family)
            assertTrue("Title must not be blank for $manufacturer/$brand", guide.title.isNotBlank())
            assertTrue("Steps must not be empty for $manufacturer/$brand", guide.steps.isNotEmpty())
            val expectedPreferDetails = expectedFamily in setOf(
                OemFamily.SAMSUNG,
                OemFamily.XIAOMI,
                OemFamily.OPPO_ONEPLUS_REALME,
                OemFamily.VIVO,
                OemFamily.HUAWEI_HONOR,
            )
            assertEquals(expectedPreferDetails, guide.preferAppDetailsIntent)
        }
    }
}
