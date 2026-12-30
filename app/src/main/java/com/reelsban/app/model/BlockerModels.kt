package com.reelsban.app.model

enum class BlockedPlatform(
    val packageName: String,
    val packageNames: Set<String>,
    val displayName: String,
    val featureName: String,
) {
    YOUTUBE_SHORTS(
        packageName = "com.google.android.youtube",
        packageNames = setOf(
            "com.google.android.youtube",
            "app.revanced.android.youtube",
            "app.rvx.android.youtube",
            "com.vanced.android.youtube",
        ),
        displayName = "YouTube",
        featureName = "쇼츠",
    ),
    INSTAGRAM_REELS(
        packageName = "com.instagram.android",
        packageNames = setOf(
            "com.instagram.android",
            "com.instagram.lite",
        ),
        displayName = "Instagram",
        featureName = "릴스",
    );

    companion object {
        fun fromPackageName(packageName: String?): BlockedPlatform? {
            if (packageName.isNullOrBlank()) return null
            return entries.firstOrNull { packageName in it.packageNames }
        }
    }
}

object SupportedBrowsers {
    val packageNames: Set<String> = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.sec.android.app.sbrowser",
        "com.sec.android.app.sbrowser.beta",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "com.microsoft.emmx",
        "com.naver.whale",
        "com.brave.browser",
        "com.opera.browser",
        "com.duckduckgo.mobile.android",
        "com.mi.globalbrowser",
        "com.android.browser",
        "com.heytap.browser",
        "com.coloros.browser",
        "com.vivo.browser",
        "com.kiwibrowser.browser",
        "com.vivaldi.browser",
    )

    fun isBrowser(packageName: String?): Boolean =
        !packageName.isNullOrBlank() && packageName in packageNames
}

enum class BlockActionMode(
    val label: String,
    val description: String,
) {
    INSTANT_BACK(
        label = "즉시 뒤로가기",
        description = "진입하자마자 이전 화면으로 바로 튕겨냅니다.",
    ),
    BLOCK_SCREEN(
        label = "차단 화면 표시",
        description = "뒤로가기 후 짧은 리마인더 화면을 띄웁니다.",
    );

    companion object {
        fun fromName(name: String?): BlockActionMode =
            entries.firstOrNull { it.name == name } ?: INSTANT_BACK
    }
}

data class BlockSettings(
    val isMasterEnabled: Boolean = true,
    val blockYouTubeShorts: Boolean = true,
    val blockInstagramReels: Boolean = true,
    val blockBrowserShortsAndReels: Boolean = true,
    val youtubeDailyLimitEnabled: Boolean = false,
    val youtubeDailyLimitMinutes: Int = 60,
    val actionMode: BlockActionMode = BlockActionMode.INSTANT_BACK,
    val showToastFeedback: Boolean = true,
    val minutesSavedPerBlock: Int = 10,
) {
    fun isBlockingEnabledFor(platform: BlockedPlatform): Boolean {
        if (!isMasterEnabled) return false
        return when (platform) {
            BlockedPlatform.YOUTUBE_SHORTS -> blockYouTubeShorts
            BlockedPlatform.INSTAGRAM_REELS -> blockInstagramReels
        }
    }
}

data class YouTubeUsageState(
    val dateIso: String = "",
    val usedSeconds: Int = 0,
    val resetNonce: Int = 0,
)

data class DailyBlockStat(
    val dateIso: String,
    val youtubeCount: Int,
    val instagramCount: Int,
) {
    val totalCount: Int
        get() = youtubeCount + instagramCount
}

data class BlockEventRecord(
    val timestampMillis: Long,
    val platform: BlockedPlatform,
    val reason: String,
)

data class DashboardStats(
    val todayYouTubeCount: Int = 0,
    val todayInstagramCount: Int = 0,
    val totalYouTubeCount: Int = 0,
    val totalInstagramCount: Int = 0,
    val minutesSavedPerBlock: Int = 10,
    val activeDaysStreak: Int = 0,
    val last7Days: List<DailyBlockStat> = emptyList(),
    val recentEvents: List<BlockEventRecord> = emptyList(),
) {
    val todayTotalCount: Int
        get() = todayYouTubeCount + todayInstagramCount

    val totalCount: Int
        get() = totalYouTubeCount + totalInstagramCount

    val todaySavedMinutes: Int
        get() = todayTotalCount * minutesSavedPerBlock

    val totalSavedMinutes: Int
        get() = totalCount * minutesSavedPerBlock
}
