package com.reelsban.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.reelsban.app.model.BlockActionMode
import com.reelsban.app.model.BlockEventRecord
import com.reelsban.app.model.BlockSettings
import com.reelsban.app.model.BlockedPlatform
import com.reelsban.app.model.DashboardStats
import com.reelsban.app.model.YouTubeUsageState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

private val Context.reelsBanDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reels_ban_prefs",
)

class BlockStatsRepository(
    private val context: Context,
) {
    private object Keys {
        val IS_MASTER_ENABLED = booleanPreferencesKey("is_master_enabled")
        val BLOCK_YOUTUBE_SHORTS = booleanPreferencesKey("block_youtube_shorts")
        val BLOCK_INSTAGRAM_REELS = booleanPreferencesKey("block_instagram_reels")
        val BLOCK_BROWSER_SHORTS_REELS = booleanPreferencesKey("block_browser_shorts_reels")
        val YOUTUBE_DAILY_LIMIT_ENABLED = booleanPreferencesKey("youtube_daily_limit_enabled")
        val YOUTUBE_DAILY_LIMIT_MINUTES = intPreferencesKey("youtube_daily_limit_minutes")
        val YOUTUBE_USAGE_DATE = stringPreferencesKey("youtube_usage_date")
        val YOUTUBE_USED_SECONDS = intPreferencesKey("youtube_used_seconds")
        val YOUTUBE_USAGE_RESET_NONCE = intPreferencesKey("youtube_usage_reset_nonce")
        val ACTION_MODE = stringPreferencesKey("action_mode")
        val SHOW_TOAST_FEEDBACK = booleanPreferencesKey("show_toast_feedback")
        val MINUTES_SAVED_PER_BLOCK = intPreferencesKey("minutes_saved_per_block")
        val TOTAL_YOUTUBE_COUNT = intPreferencesKey("total_youtube_count")
        val TOTAL_INSTAGRAM_COUNT = intPreferencesKey("total_instagram_count")
        val DAILY_STATS_ENCODED = stringPreferencesKey("daily_stats_encoded")
        val RECENT_EVENTS_ENCODED = stringPreferencesKey("recent_events_encoded")
    }

    val settingsFlow: Flow<BlockSettings> = context.reelsBanDataStore.data.map { prefs ->
        BlockSettings(
            isMasterEnabled = prefs[Keys.IS_MASTER_ENABLED] ?: true,
            blockYouTubeShorts = prefs[Keys.BLOCK_YOUTUBE_SHORTS] ?: true,
            blockInstagramReels = prefs[Keys.BLOCK_INSTAGRAM_REELS] ?: true,
            blockBrowserShortsAndReels = prefs[Keys.BLOCK_BROWSER_SHORTS_REELS] ?: true,
            youtubeDailyLimitEnabled = prefs[Keys.YOUTUBE_DAILY_LIMIT_ENABLED] ?: false,
            youtubeDailyLimitMinutes = (prefs[Keys.YOUTUBE_DAILY_LIMIT_MINUTES] ?: 60).coerceIn(5, 480),
            actionMode = BlockActionMode.fromName(prefs[Keys.ACTION_MODE]),
            showToastFeedback = prefs[Keys.SHOW_TOAST_FEEDBACK] ?: true,
            minutesSavedPerBlock = (prefs[Keys.MINUTES_SAVED_PER_BLOCK] ?: 10).coerceIn(1, 60),
        )
    }

    fun observeStats(todayFlow: Flow<LocalDate>): Flow<DashboardStats> = combine(
        context.reelsBanDataStore.data,
        todayFlow,
    ) { prefs, today ->
        val dailyMap = StatsLogic.parseDailyMap(prefs[Keys.DAILY_STATS_ENCODED].orEmpty())
        val recentEvents = StatsLogic.parseRecentEvents(prefs[Keys.RECENT_EVENTS_ENCODED].orEmpty())
        val minutesSaved = (prefs[Keys.MINUTES_SAVED_PER_BLOCK] ?: 10).coerceIn(1, 60)
        StatsLogic.buildDashboardStats(
            today = today,
            dailyMap = dailyMap,
            totalYouTube = prefs[Keys.TOTAL_YOUTUBE_COUNT] ?: 0,
            totalInstagram = prefs[Keys.TOTAL_INSTAGRAM_COUNT] ?: 0,
            minutesSavedPerBlock = minutesSaved,
            recentEvents = recentEvents,
        )
    }

    val statsFlow: Flow<DashboardStats> = observeStats(flowOf(LocalDate.now()))

    fun observeYouTubeUsage(todayFlow: Flow<LocalDate>): Flow<YouTubeUsageState> = combine(
        context.reelsBanDataStore.data,
        todayFlow,
    ) { prefs, today ->
        val todayIso = today.toString()
        val storedDate = prefs[Keys.YOUTUBE_USAGE_DATE].orEmpty()
        val usedSeconds = if (storedDate == todayIso) {
            (prefs[Keys.YOUTUBE_USED_SECONDS] ?: 0).coerceAtLeast(0)
        } else {
            0
        }
        YouTubeUsageState(
            dateIso = todayIso,
            usedSeconds = usedSeconds,
            resetNonce = prefs[Keys.YOUTUBE_USAGE_RESET_NONCE] ?: 0,
        )
    }

    suspend fun setMasterEnabled(enabled: Boolean) {
        context.reelsBanDataStore.edit { it[Keys.IS_MASTER_ENABLED] = enabled }
    }

    suspend fun setBlockYouTubeShorts(enabled: Boolean) {
        context.reelsBanDataStore.edit { it[Keys.BLOCK_YOUTUBE_SHORTS] = enabled }
    }

    suspend fun setBlockInstagramReels(enabled: Boolean) {
        context.reelsBanDataStore.edit { it[Keys.BLOCK_INSTAGRAM_REELS] = enabled }
    }

    suspend fun setBlockBrowserShortsAndReels(enabled: Boolean) {
        context.reelsBanDataStore.edit { it[Keys.BLOCK_BROWSER_SHORTS_REELS] = enabled }
    }

    suspend fun setYouTubeDailyLimitEnabled(enabled: Boolean) {
        context.reelsBanDataStore.edit { it[Keys.YOUTUBE_DAILY_LIMIT_ENABLED] = enabled }
    }

    suspend fun setYouTubeDailyLimitMinutes(minutes: Int) {
        context.reelsBanDataStore.edit {
            it[Keys.YOUTUBE_DAILY_LIMIT_MINUTES] = minutes.coerceIn(5, 480)
        }
    }

    suspend fun saveTodayYouTubeUsageSeconds(dateIso: String, usedSeconds: Int) {
        context.reelsBanDataStore.edit { prefs ->
            prefs[Keys.YOUTUBE_USAGE_DATE] = dateIso
            prefs[Keys.YOUTUBE_USED_SECONDS] = usedSeconds.coerceAtLeast(0)
        }
    }

    suspend fun resetTodayYouTubeUsage(todayIso: String = LocalDate.now().toString()) {
        context.reelsBanDataStore.edit { prefs ->
            prefs[Keys.YOUTUBE_USAGE_DATE] = todayIso
            prefs[Keys.YOUTUBE_USED_SECONDS] = 0
            prefs[Keys.YOUTUBE_USAGE_RESET_NONCE] = (prefs[Keys.YOUTUBE_USAGE_RESET_NONCE] ?: 0) + 1
        }
    }

    suspend fun setActionMode(mode: BlockActionMode) {
        context.reelsBanDataStore.edit { it[Keys.ACTION_MODE] = mode.name }
    }

    suspend fun setShowToastFeedback(enabled: Boolean) {
        context.reelsBanDataStore.edit { it[Keys.SHOW_TOAST_FEEDBACK] = enabled }
    }

    suspend fun setMinutesSavedPerBlock(minutes: Int) {
        context.reelsBanDataStore.edit {
            it[Keys.MINUTES_SAVED_PER_BLOCK] = minutes.coerceIn(1, 60)
        }
    }

    suspend fun resetStats() {
        context.reelsBanDataStore.edit { prefs ->
            prefs.remove(Keys.TOTAL_YOUTUBE_COUNT)
            prefs.remove(Keys.TOTAL_INSTAGRAM_COUNT)
            prefs.remove(Keys.DAILY_STATS_ENCODED)
            prefs.remove(Keys.RECENT_EVENTS_ENCODED)
            prefs.remove(Keys.YOUTUBE_USAGE_DATE)
            prefs.remove(Keys.YOUTUBE_USED_SECONDS)
            prefs[Keys.YOUTUBE_USAGE_RESET_NONCE] = (prefs[Keys.YOUTUBE_USAGE_RESET_NONCE] ?: 0) + 1
        }
    }

    /**
     * Records one blocked Reels/Shorts entry and returns today's updated total block count.
     */
    suspend fun recordBlock(
        platform: BlockedPlatform,
        reason: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int {
        var todayTotal = 0
        val today = Instant.ofEpochMilli(nowMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        context.reelsBanDataStore.edit { prefs ->
            val dailyMap = StatsLogic.parseDailyMap(prefs[Keys.DAILY_STATS_ENCODED].orEmpty())
                .toMutableMap()
            val current = dailyMap[today] ?: (0 to 0)
            val updatedPair = when (platform) {
                BlockedPlatform.YOUTUBE_SHORTS -> (current.first + 1) to current.second
                BlockedPlatform.INSTAGRAM_REELS -> current.first to (current.second + 1)
            }
            dailyMap[today] = updatedPair
            todayTotal = updatedPair.first + updatedPair.second
            prefs[Keys.DAILY_STATS_ENCODED] = StatsLogic.encodeDailyMap(dailyMap)

            when (platform) {
                BlockedPlatform.YOUTUBE_SHORTS -> {
                    prefs[Keys.TOTAL_YOUTUBE_COUNT] = (prefs[Keys.TOTAL_YOUTUBE_COUNT] ?: 0) + 1
                }
                BlockedPlatform.INSTAGRAM_REELS -> {
                    prefs[Keys.TOTAL_INSTAGRAM_COUNT] = (prefs[Keys.TOTAL_INSTAGRAM_COUNT] ?: 0) + 1
                }
            }

            val existingEvents = StatsLogic.parseRecentEvents(prefs[Keys.RECENT_EVENTS_ENCODED].orEmpty())
            val newRecord = BlockEventRecord(
                timestampMillis = nowMillis,
                platform = platform,
                reason = reason,
            )
            prefs[Keys.RECENT_EVENTS_ENCODED] = StatsLogic.encodeRecentEvents(listOf(newRecord) + existingEvents)
        }

        return todayTotal
    }
}
