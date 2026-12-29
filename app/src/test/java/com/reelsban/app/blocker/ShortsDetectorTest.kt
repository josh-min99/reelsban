package com.reelsban.app.blocker

import com.reelsban.app.model.BlockSettings
import com.reelsban.app.model.BlockedPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortsDetectorTest {

    private val defaultSettings = BlockSettings()
    private val ytPkg = "com.google.android.youtube"
    private val igPkg = "com.instagram.android"

    @Test
    fun detectsYouTubeShortsPlayerIds() {
        val ids = listOf(
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_player",
            "com.google.android.youtube:id/shorts_player_view",
        )
        for (id in ids) {
            val root = UiNode(
                viewIdResourceName = "android:id/content",
                children = listOf(UiNode(viewIdResourceName = id)),
            )
            val result = ShortsDetector.detect(ytPkg, root, defaultSettings)
            assertTrue("Expected block for $id", result.shouldBlock)
            assertEquals(BlockedPlatform.YOUTUBE_SHORTS, result.platform)
        }
    }

    @Test
    fun detectsYouTubeShortsTabSelected() {
        for (label in listOf("쇼츠", "Shorts")) {
            val root = UiNode(
                children = listOf(
                    UiNode(
                        viewIdResourceName = "com.google.android.youtube:id/pivot_bar_tab",
                        contentDescription = label,
                        isSelected = true,
                    ),
                ),
            )
            val result = ShortsDetector.detect(ytPkg, root, defaultSettings)
            assertTrue("Expected block for tab $label", result.shouldBlock)
            assertEquals(BlockedPlatform.YOUTUBE_SHORTS, result.platform)
        }
    }

    @Test
    fun detectsInstagramReelsViewerAndTab() {
        val viewerIds = listOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_video_container",
        )
        for (id in viewerIds) {
            val root = UiNode(
                children = listOf(UiNode(viewIdResourceName = id)),
            )
            val result = ShortsDetector.detect(igPkg, root, defaultSettings)
            assertTrue("Expected block for $id", result.shouldBlock)
            assertEquals(BlockedPlatform.INSTAGRAM_REELS, result.platform)
        }

        val clipsTabRoot = UiNode(
            children = listOf(
                UiNode(
                    viewIdResourceName = "com.instagram.android:id/clips_tab",
                    isSelected = true,
                ),
            ),
        )
        assertTrue(ShortsDetector.detect(igPkg, clipsTabRoot, defaultSettings).shouldBlock)

        val labelTabRoot = UiNode(
            children = listOf(
                UiNode(
                    viewIdResourceName = "com.instagram.android:id/tab_icon",
                    contentDescription = "릴스",
                    isSelected = true,
                ),
            ),
        )
        assertTrue(ShortsDetector.detect(igPkg, labelTabRoot, defaultSettings).shouldBlock)
    }

    @Test
    fun detectsInstagramReelsOpenedFromDm() {
        val root = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.instagram.android:id/message_list"),
                UiNode(viewIdResourceName = "com.instagram.android:id/clips_viewer_view_pager"),
            ),
        )
        val result = ShortsDetector.detect(igPkg, root, defaultSettings)
        assertTrue(result.shouldBlock)
        assertEquals(BlockedPlatform.INSTAGRAM_REELS, result.platform)
    }

    @Test
    fun ignoresYouTubeShelfStandardVideoUnselectedTabAndFilterChip() {
        val shelfRoot = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.google.android.youtube:id/reel_shelf"),
                UiNode(viewIdResourceName = "com.google.android.youtube:id/shorts_shelf_item"),
            ),
        )
        assertFalse(ShortsDetector.detect(ytPkg, shelfRoot, defaultSettings).shouldBlock)

        val watchPlayerRoot = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.google.android.youtube:id/watch_player"),
            ),
        )
        assertFalse(ShortsDetector.detect(ytPkg, watchPlayerRoot, defaultSettings).shouldBlock)

        val unselectedTabRoot = UiNode(
            children = listOf(
                UiNode(
                    viewIdResourceName = "com.google.android.youtube:id/pivot_bar_tab",
                    contentDescription = "Shorts",
                    isSelected = false,
                ),
            ),
        )
        assertFalse(ShortsDetector.detect(ytPkg, unselectedTabRoot, defaultSettings).shouldBlock)

        val filterChipRoot = UiNode(
            children = listOf(
                UiNode(
                    viewIdResourceName = "com.google.android.youtube:id/shorts_chip",
                    text = "Shorts",
                    isSelected = true,
                ),
            ),
        )
        assertFalse(ShortsDetector.detect(ytPkg, filterChipRoot, defaultSettings).shouldBlock)
    }

    @Test
    fun ignoresInstagramUnselectedTabDmPreviewAndProfileSubTab() {
        val unselectedTab = UiNode(
            children = listOf(
                UiNode(
                    viewIdResourceName = "com.instagram.android:id/clips_tab",
                    isSelected = false,
                ),
            ),
        )
        assertFalse(ShortsDetector.detect(igPkg, unselectedTab, defaultSettings).shouldBlock)

        val dmPreview = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.instagram.android:id/message_list"),
                UiNode(
                    viewIdResourceName = "com.instagram.android:id/clips_tab",
                    isSelected = true,
                ),
            ),
        )
        assertFalse(ShortsDetector.detect(igPkg, dmPreview, defaultSettings).shouldBlock)

        val profileSubTab = UiNode(
            children = listOf(
                UiNode(
                    viewIdResourceName = "com.instagram.android:id/profile_clips_tab",
                    contentDescription = "릴스",
                    isSelected = true,
                ),
            ),
        )
        assertFalse(ShortsDetector.detect(igPkg, profileSubTab, defaultSettings).shouldBlock)
    }

    @Test
    fun ignoresInvisibleNodesDisabledSettingsAndOtherPackages() {
        val invisibleNode = UiNode(
            children = listOf(
                UiNode(
                    viewIdResourceName = "com.google.android.youtube:id/reel_player_page_container",
                    isVisibleToUser = false,
                ),
            ),
        )
        assertFalse(ShortsDetector.detect(ytPkg, invisibleNode, defaultSettings).shouldBlock)

        val visibleShorts = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.google.android.youtube:id/reel_player_page_container"),
            ),
        )
        assertFalse(
            ShortsDetector.detect(ytPkg, visibleShorts, BlockSettings(isMasterEnabled = false)).shouldBlock,
        )
        assertFalse(
            ShortsDetector.detect(ytPkg, visibleShorts, BlockSettings(blockYouTubeShorts = false)).shouldBlock,
        )
        assertFalse(
            ShortsDetector.detect("com.android.chrome", visibleShorts, defaultSettings).shouldBlock,
        )
    }

    @Test
    fun detectsCompactYouTubeShortsPopupWithoutBlockingStandardVideo() {
        val compactShorts = UiNode(
            children = listOf(
                UiNode(contentDescription = "리믹스"),
                UiNode(text = "이 사운드 사용"),
            ),
        )
        val shortsResult = ShortsDetector.detect(ytPkg, compactShorts, defaultSettings)
        assertTrue(shortsResult.shouldBlock)
        assertEquals(BlockedPlatform.YOUTUBE_SHORTS, shortsResult.platform)

        val standardVideoWithSameLabels = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.google.android.youtube:id/watch_player"),
                UiNode(contentDescription = "리믹스"),
                UiNode(text = "이 사운드 사용"),
            ),
        )
        assertFalse(ShortsDetector.detect(ytPkg, standardVideoWithSameLabels, defaultSettings).shouldBlock)
    }

    @Test
    fun detectsCompactInstagramReelsPopupWithoutBlockingStories() {
        val compactReels = UiNode(
            children = listOf(
                UiNode(text = "릴스"),
                UiNode(text = "원본 오디오"),
            ),
        )
        val reelsResult = ShortsDetector.detect(igPkg, compactReels, defaultSettings)
        assertTrue(reelsResult.shouldBlock)
        assertEquals(BlockedPlatform.INSTAGRAM_REELS, reelsResult.platform)

        val storyViewer = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.instagram.android:id/reel_viewer_root"),
                UiNode(text = "릴스"),
                UiNode(text = "원본 오디오"),
            ),
        )
        assertFalse(ShortsDetector.detect(igPkg, storyViewer, defaultSettings).shouldBlock)
    }

    @Test
    fun detectsInstagramHomeForYouReelsWithoutBlockingRegularFeed() {
        val forYouSelected = UiNode(
            children = listOf(
                UiNode(text = "Feed", isSelected = false),
                UiNode(text = "For you", isSelected = true),
            ),
        )
        val selectedResult = ShortsDetector.detect(igPkg, forYouSelected, defaultSettings)
        assertTrue(selectedResult.shouldBlock)
        assertEquals(BlockedPlatform.INSTAGRAM_REELS, selectedResult.platform)

        val forYouUnselectedWithOverlay = UiNode(
            children = listOf(
                UiNode(text = "Feed", isSelected = false),
                UiNode(text = "For you", isSelected = false),
                UiNode(text = "Translate with AI"),
                UiNode(text = "Follow"),
            ),
        )
        val overlayResult = ShortsDetector.detect(igPkg, forYouUnselectedWithOverlay, defaultSettings)
        assertTrue(overlayResult.shouldBlock)
        assertEquals(BlockedPlatform.INSTAGRAM_REELS, overlayResult.platform)

        val regularFeedSelected = UiNode(
            children = listOf(
                UiNode(text = "Feed", isSelected = true),
                UiNode(text = "For you", isSelected = false),
                UiNode(text = "Follow"),
            ),
        )
        assertFalse(ShortsDetector.detect(igPkg, regularFeedSelected, defaultSettings).shouldBlock)
    }

    @Test
    fun detectsInstagramForYouWithMultipleFeedNodesCorrectly() {
        val feedTabSelectedAfterCaption = UiNode(
            children = listOf(
                UiNode(text = "Feed", isSelected = false),
                UiNode(text = "For you", isSelected = false),
                UiNode(text = "Feed", isSelected = true),
                UiNode(text = "Translate with AI"),
            ),
        )
        assertFalse(ShortsDetector.detect(igPkg, feedTabSelectedAfterCaption, defaultSettings).shouldBlock)
    }

    @Test
    fun detectsVariantPackagesAndBrowserBypassUrls() {
        val ytShortsRoot = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.google.android.youtube:id/reel_player_page_container"),
            ),
        )
        assertTrue(ShortsDetector.detect("app.revanced.android.youtube", ytShortsRoot, defaultSettings).shouldBlock)
        assertTrue(ShortsDetector.detect("com.vanced.android.youtube", ytShortsRoot, defaultSettings).shouldBlock)

        val igReelsRoot = UiNode(
            children = listOf(
                UiNode(viewIdResourceName = "com.instagram.android:id/clips_viewer_view_pager"),
            ),
        )
        assertTrue(ShortsDetector.detect("com.instagram.lite", igReelsRoot, defaultSettings).shouldBlock)

        val blockedUrls = listOf(
            "youtube.com/shorts/abc123",
            "https://m.youtube.com/shorts/12345?feature=share",
            "instagram.com/reels/",
            "https://www.instagram.com/reel/xyz987/",
        )
        for (url in blockedUrls) {
            assertTrue("Expected block for $url", ShortsDetector.detectBrowserUrl(url, defaultSettings).shouldBlock)
            assertFalse(
                "Expected no block when browser toggle off for $url",
                ShortsDetector.detectBrowserUrl(url, BlockSettings(blockBrowserShortsAndReels = false)).shouldBlock,
            )
        }

        val allowedUrls = listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://www.instagram.com/direct/inbox/",
            "https://www.instagram.com/",
            "https://example.com/youtube.com/shorts/fake",
        )
        for (url in allowedUrls) {
            assertFalse("Expected allow for $url", ShortsDetector.detectBrowserUrl(url, defaultSettings).shouldBlock)
        }

        val focusedUrlBar = UiNode(
            children = listOf(
                UiNode(text = "youtube.com/shorts/abc", isFocused = true),
            ),
        )
        assertFalse(ShortsDetector.detect("com.android.chrome", focusedUrlBar, defaultSettings).shouldBlock)

        val unfocusedUrlBar = UiNode(
            children = listOf(
                UiNode(text = "m.instagram.com/reels/abc", isFocused = false),
            ),
        )
        assertTrue(ShortsDetector.detect("com.android.chrome", unfocusedUrlBar, defaultSettings).shouldBlock)
    }
}
