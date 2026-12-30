package com.reelsban.app.blocker

import com.reelsban.app.model.BlockSettings
import com.reelsban.app.model.BlockedPlatform
import com.reelsban.app.model.SupportedBrowsers

/**
 * Pure Kotlin detector for YouTube Shorts and Instagram Reels.
 * Designed to avoid false positives on regular feeds, DMs, stories, and standard videos.
 */
object ShortsDetector {

    val YOUTUBE_FAST_VIEW_IDS: List<String> = listOf(
        "com.google.android.youtube:id/reel_player_page_container",
        "com.google.android.youtube:id/reel_watch_player",
        "com.google.android.youtube:id/reel_recycler",
        "com.google.android.youtube:id/shorts_player_view",
        "com.google.android.youtube:id/shorts_video_player",
        "com.google.android.youtube:id/reel_progress_bar",
    )

    val INSTAGRAM_FAST_VIEW_IDS: List<String> = listOf(
        "com.instagram.android:id/clips_viewer_view_pager",
        "com.instagram.android:id/clips_video_container",
        "com.instagram.android:id/clips_media_component",
        "com.instagram.android:id/clips_ufi_component",
        "com.instagram.android:id/clips_viewer_root",
    )

    private val youtubePlayerExactIds = setOf(
        "reel_player_page_container",
        "reel_watch_player",
        "reel_recycler",
        "reel_progress_bar",
        "reel_main_title",
        "reel_dyn_remix_button",
        "reel_dyn_share_button",
        "reel_dyn_comment_button",
        "reel_pivot_button",
        "shorts_player_view",
        "shorts_video_player",
        "shorts_player_container",
        "shorts_camera_button",
    )

    private val youtubeIgnoredShelfTokens = listOf(
        "shelf",
        "carousel",
        "thumbnail",
        "item",
        "card",
        "chip",
        "search",
    )

    private val youtubeShortsTabLabels = setOf(
        "shorts",
        "쇼츠",
        "ショート",
        "短视频",
    )

    private val instagramReelsViewerExactIds = setOf(
        "clips_viewer_view_pager",
        "clips_video_container",
        "clips_media_component",
        "clips_ufi_component",
        "clips_author_info_component",
        "clips_viewer_root",
        "clips_swipe_refresh_container",
        "clips_viewer_video_layout",
        "clips_viewer_overlay_container",
        "clips_action_bar",
    )

    private val instagramDirectContextIds = setOf(
        "message_list",
        "direct_thread_content",
        "row_thread_composer_edittext",
        "direct_inbox_recycler_view",
        "inbox_refreshable_thread_list_recyclerview",
    )

    private val youtubeStandardPlayerIds = setOf(
        "watch_player",
        "player_fragment_container",
        "watch_while_time_bar_view",
    )

    private val youtubeCompactRemixTokens = listOf(
        "리믹스",
        "remix",
        "リミックス",
    )

    private val youtubeCompactSoundTokens = listOf(
        "이 사운드 사용",
        "원본 사운드",
        "use this sound",
        "original sound",
        "このサウンドを使用",
        "オリジナル音源",
    )

    private val instagramReelsTabLabels = setOf(
        "reels",
        "릴스",
        "reels tab",
        "릴스 탭",
        "リール",
        "リールタブ",
    )

    private val instagramCompactHeaderLabels = setOf(
        "reels",
        "릴스",
        "リール",
    )

    private val instagramCompactAudioTokens = listOf(
        "원본 오디오",
        "original audio",
        "オリジナル音源",
        "audio original",
        "originalton",
    )

    private val instagramFeedLabels = setOf(
        "feed",
        "피드",
        "フィード",
        "fil",
    )

    private val instagramForYouLabels = setOf(
        "for you",
        "추천",
        "회원님을 위한 추천",
        "おすすめ",
        "para ti",
        "pour vous",
        "für dich",
        "推荐",
    )

    private val instagramStrongReelsCueTokens = listOf(
        "translate with ai",
        "ai로 번역",
        "원본 오디오",
        "original audio",
    )

    private val instagramFollowLabels = setOf(
        "follow",
        "팔로우",
        "フォロー",
        "seguir",
        "suivre",
        "folgen",
    )

    private val instagramVerticalActionTokens = listOf(
        "comment",
        "댓글",
        "share",
        "공유",
        "repost",
        "리포스트",
        "コメント",
        "comentar",
        "シェア",
        "compartir",
        "リポスト",
    )

    private val youtubeAnyUrlRegex = Regex(
        """(?:^|https?://)(?:www\.|m\.)?youtube\.com(?:/|\?|#|$)""",
    )

    private val youtubeShortsUrlRegex = Regex(
        """(?:^|https?://)(?:www\.|m\.)?youtube\.com/shorts(?:/|\?|#|$)""",
    )

    private val instagramReelsUrlRegex = Regex(
        """(?:^|https?://)(?:www\.|m\.)?instagram\.com/(?:reels|reel)(?:/|\?|#|$)""",
    )

    fun isYouTubeBrowserUrl(rawUrl: String?): Boolean {
        val normalized = rawUrl
            ?.trim()
            ?.lowercase()
            ?.replace("\\s+".toRegex(), "")
            ?.takeIf { it.isNotEmpty() }
            ?: return false
        return youtubeAnyUrlRegex.containsMatchIn(normalized)
    }

    fun detectBrowserUrl(
        rawUrl: String?,
        settings: BlockSettings,
    ): DetectionResult {
        if (!settings.isMasterEnabled || !settings.blockBrowserShortsAndReels) {
            return DetectionResult.NONE
        }
        val normalized = rawUrl
            ?.trim()
            ?.lowercase()
            ?.replace("\\s+".toRegex(), "")
            ?.takeIf { it.isNotEmpty() }
            ?: return DetectionResult.NONE

        if (settings.blockYouTubeShorts && youtubeShortsUrlRegex.containsMatchIn(normalized)) {
            return DetectionResult(
                shouldBlock = true,
                platform = BlockedPlatform.YOUTUBE_SHORTS,
                reason = "[브라우저] YouTube 쇼츠 URL 감지",
            )
        }
        if (settings.blockInstagramReels && instagramReelsUrlRegex.containsMatchIn(normalized)) {
            return DetectionResult(
                shouldBlock = true,
                platform = BlockedPlatform.INSTAGRAM_REELS,
                reason = "[브라우저] Instagram 릴스 URL 감지",
            )
        }
        return DetectionResult.NONE
    }

    fun detect(
        packageName: String?,
        rootNode: UiNode?,
        settings: BlockSettings,
    ): DetectionResult {
        if (rootNode == null) return DetectionResult.NONE
        if (SupportedBrowsers.isBrowser(packageName)) {
            if (!settings.isMasterEnabled || !settings.blockBrowserShortsAndReels) {
                return DetectionResult.NONE
            }
            val visibleNodes = flattenVisible(rootNode)
            for (node in visibleNodes) {
                if (node.isFocused) continue
                val urlResult = detectBrowserUrl(node.text, settings)
                if (urlResult.shouldBlock) return urlResult
            }
            return DetectionResult.NONE
        }
        val platform = BlockedPlatform.fromPackageName(packageName) ?: return DetectionResult.NONE
        if (!settings.isBlockingEnabledFor(platform)) return DetectionResult.NONE

        return when (platform) {
            BlockedPlatform.YOUTUBE_SHORTS -> detectYouTubeShorts(rootNode)
            BlockedPlatform.INSTAGRAM_REELS -> detectInstagramReels(rootNode)
        }
    }

    fun detectYouTubeShorts(rootNode: UiNode): DetectionResult {
        val visibleNodes = flattenVisible(rootNode)
        if (visibleNodes.isEmpty()) return DetectionResult.NONE

        // 1. Strong signal: dedicated Shorts player container or player controls
        for (node in visibleNodes) {
            val id = node.shortId?.lowercase() ?: continue
            if (id in youtubePlayerExactIds) {
                return DetectionResult(
                    shouldBlock = true,
                    platform = BlockedPlatform.YOUTUBE_SHORTS,
                    reason = "YouTube 쇼츠 플레이어 감지 ($id)",
                )
            }
            if ((id.startsWith("reel_player") || id.startsWith("shorts_player")) &&
                youtubeIgnoredShelfTokens.none { token -> id.contains(token) }
            ) {
                return DetectionResult(
                    shouldBlock = true,
                    platform = BlockedPlatform.YOUTUBE_SHORTS,
                    reason = "YouTube 쇼츠 플레이어 감지 ($id)",
                )
            }
        }

        // 2. Bottom navigation Shorts tab selected
        for (node in visibleNodes) {
            if (!node.isSelected) continue
            val label = normalizeLabel(node.contentDescription) ?: normalizeLabel(node.text)
            if (label != null && label in youtubeShortsTabLabels) {
                val id = node.shortId?.lowercase().orEmpty()
                // Ignore search filter chips (e.g. "Shorts" filter chip in search results)
                if (!id.contains("chip") && !id.contains("filter")) {
                    return DetectionResult(
                        shouldBlock = true,
                        platform = BlockedPlatform.YOUTUBE_SHORTS,
                        reason = "YouTube 쇼츠 탭 선택 감지",
                    )
                }
            }
        }

        // 3. Compact / pop-up fallback detection when bottom bar or full player container is hidden
        val hasStandardVideoPlayer = visibleNodes.any { node ->
            val id = node.shortId?.lowercase() ?: return@any false
            id in youtubeStandardPlayerIds
        }
        if (!hasStandardVideoPlayer) {
            var hasRemixCue = false
            var hasSoundCue = false
            var hasShortsOverlayId = false

            for (node in visibleNodes) {
                val desc = normalizeLabel(node.contentDescription).orEmpty()
                val text = normalizeLabel(node.text).orEmpty()
                val combined = "$desc $text"

                if (!hasRemixCue && youtubeCompactRemixTokens.any { token -> combined.contains(token) }) {
                    hasRemixCue = true
                }
                if (!hasSoundCue && youtubeCompactSoundTokens.any { token -> combined.contains(token) }) {
                    hasSoundCue = true
                }

                val id = node.shortId?.lowercase() ?: continue
                if (!hasShortsOverlayId &&
                    (id.startsWith("reel_") || id.startsWith("shorts_")) &&
                    youtubeIgnoredShelfTokens.none { token -> id.contains(token) }
                ) {
                    hasShortsOverlayId = true
                }
            }

            val compactSignalCount =
                (if (hasRemixCue) 1 else 0) +
                    (if (hasSoundCue) 1 else 0) +
                    (if (hasShortsOverlayId) 1 else 0)

            if (compactSignalCount >= 2) {
                return DetectionResult(
                    shouldBlock = true,
                    platform = BlockedPlatform.YOUTUBE_SHORTS,
                    reason = "YouTube 쇼츠 컴팩트/팝업 UI 감지",
                )
            }
        }

        return DetectionResult.NONE
    }

    fun detectInstagramReels(rootNode: UiNode): DetectionResult {
        val visibleNodes = flattenVisible(rootNode)
        if (visibleNodes.isEmpty()) return DetectionResult.NONE

        var hasDirectMessageContext = false
        var hasStoryViewer = false
        var hasStrongViewer = false
        var strongViewerId = ""

        for (node in visibleNodes) {
            val id = node.shortId?.lowercase() ?: continue
            if (id in instagramDirectContextIds) {
                hasDirectMessageContext = true
            }
            if (id == "reel_viewer_root" || id == "reel_viewer_container" || id.startsWith("reel_viewer_")) {
                hasStoryViewer = true
            }
            if (id in instagramReelsViewerExactIds || id.startsWith("clips_viewer_")) {
                hasStrongViewer = true
                strongViewerId = id
            }
        }

        // 1. Fullscreen Reels viewer takes precedence (even if launched from DM or Feed)
        if (hasStrongViewer) {
            return DetectionResult(
                shouldBlock = true,
                platform = BlockedPlatform.INSTAGRAM_REELS,
                reason = "Instagram 릴스 플레이어 감지 ($strongViewerId)",
            )
        }

        // Do not accidentally block DM threads showing a shared reel preview card
        if (hasDirectMessageContext) {
            return DetectionResult.NONE
        }

        // 2. Bottom navigation Reels tab selected
        for (node in visibleNodes) {
            if (!node.isSelected) continue
            val id = node.shortId?.lowercase()
            if (id == "clips_tab" || id == "reels_tab") {
                return DetectionResult(
                    shouldBlock = true,
                    platform = BlockedPlatform.INSTAGRAM_REELS,
                    reason = "Instagram 릴스 탭 선택 감지 ($id)",
                )
            }
            val label = normalizeLabel(node.contentDescription) ?: normalizeLabel(node.text)
            if (label != null && label in instagramReelsTabLabels) {
                // Exclude profile grid tab ("릴스" tab inside a user's profile page)
                val className = node.className?.lowercase().orEmpty()
                val isProfileSubTab = id?.contains("profile") == true
                if (!isProfileSubTab && !className.contains("edittext")) {
                    return DetectionResult(
                        shouldBlock = true,
                        platform = BlockedPlatform.INSTAGRAM_REELS,
                        reason = "Instagram 릴스 탭 선택 감지",
                    )
                }
            }
        }

        // 3. 2026 Instagram Home "Feed | For you" fullscreen Reels tab & compact fallback
        // (never triggers inside Instagram Stories)
        if (!hasStoryViewer) {
            var hasFeedLabel = false
            var anyFeedSelected = false
            var hasForYouLabel = false
            var anyForYouSelected = false
            var hasStrongReelsCue = false
            var hasFollowButton = false
            var hasVerticalAction = false
            var hasReelsHeader = false
            var hasReelsAudioCue = false

            for (node in visibleNodes) {
                val id = node.shortId?.lowercase().orEmpty()
                val className = node.className?.lowercase().orEmpty()
                if (id.contains("profile") || className.contains("edittext")) continue

                val desc = normalizeLabel(node.contentDescription)
                val text = normalizeLabel(node.text)
                val combined = "${desc.orEmpty()} ${text.orEmpty()}"

                if ((desc != null && desc in instagramFeedLabels) ||
                    (text != null && text in instagramFeedLabels)
                ) {
                    hasFeedLabel = true
                    if (node.isSelected) anyFeedSelected = true
                }
                if ((desc != null && desc in instagramForYouLabels) ||
                    (text != null && text in instagramForYouLabels)
                ) {
                    hasForYouLabel = true
                    if (node.isSelected) anyForYouSelected = true
                }
                if (!hasStrongReelsCue && instagramStrongReelsCueTokens.any { combined.contains(it) }) {
                    hasStrongReelsCue = true
                }
                if (!hasFollowButton &&
                    ((desc != null && desc in instagramFollowLabels) ||
                        (text != null && text in instagramFollowLabels))
                ) {
                    hasFollowButton = true
                }
                if (!hasVerticalAction && instagramVerticalActionTokens.any { combined.contains(it) }) {
                    hasVerticalAction = true
                }

                if (!hasReelsHeader &&
                    ((desc != null && desc in instagramCompactHeaderLabels) ||
                        (text != null && text in instagramCompactHeaderLabels))
                ) {
                    hasReelsHeader = true
                }

                if (!hasReelsAudioCue && instagramCompactAudioTokens.any { combined.contains(it) }) {
                    hasReelsAudioCue = true
                }
            }

            if (hasFeedLabel && hasForYouLabel) {
                if (anyFeedSelected) {
                    return DetectionResult.NONE
                }
                val hasReelsOverlayCue = hasStrongReelsCue || (hasFollowButton && hasVerticalAction)
                if (anyForYouSelected || hasReelsOverlayCue) {
                    return DetectionResult(
                        shouldBlock = true,
                        platform = BlockedPlatform.INSTAGRAM_REELS,
                        reason = "Instagram For you 릴스 피드 감지",
                    )
                }
            }

            if (hasReelsHeader && hasReelsAudioCue) {
                return DetectionResult(
                    shouldBlock = true,
                    platform = BlockedPlatform.INSTAGRAM_REELS,
                    reason = "Instagram 릴스 컴팩트/팝업 UI 감지",
                )
            }
        }

        return DetectionResult.NONE
    }

    private fun flattenVisible(root: UiNode, maxNodes: Int = 600): List<UiNode> {
        val result = ArrayList<UiNode>(64)
        val queue = ArrayDeque<UiNode>()
        queue.add(root)
        while (queue.isNotEmpty() && result.size < maxNodes) {
            val current = queue.removeFirst()
            if (!current.isVisibleToUser) continue
            result.add(current)
            for (child in current.children) {
                if (result.size + queue.size >= maxNodes) break
                queue.add(child)
            }
        }
        return result
    }

    private fun normalizeLabel(raw: String?): String? =
        raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
}
