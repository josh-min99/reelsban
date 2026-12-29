package com.reelsban.app

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reelsban.app.blocker.AccessibilityUtils
import com.reelsban.app.model.BlockActionMode
import com.reelsban.app.model.BlockSettings
import com.reelsban.app.model.BlockedPlatform
import com.reelsban.app.ui.BlockedOverlayActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReelsBanSystemIntegrationTest {

    private lateinit var app: ReelsBanApp
    private lateinit var originalSettings: BlockSettings

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext<ReelsBanApp>()
        originalSettings = app.repository.settingsFlow.first()
    }

    @After
    fun tearDown() = runBlocking {
        app.repository.setMasterEnabled(originalSettings.isMasterEnabled)
        app.repository.setBlockYouTubeShorts(originalSettings.blockYouTubeShorts)
        app.repository.setBlockInstagramReels(originalSettings.blockInstagramReels)
        app.repository.setBlockBrowserShortsAndReels(originalSettings.blockBrowserShortsAndReels)
        app.repository.setActionMode(originalSettings.actionMode)
        app.repository.setShowToastFeedback(originalSettings.showToastFeedback)
        app.repository.setMinutesSavedPerBlock(originalSettings.minutesSavedPerBlock)
    }

    @Test
    fun repositoryPersistsAllSettingsCorrectly() = runBlocking {
        app.repository.setBlockYouTubeShorts(false)
        app.repository.setBlockInstagramReels(true)
        app.repository.setBlockBrowserShortsAndReels(false)
        app.repository.setActionMode(BlockActionMode.BLOCK_SCREEN)
        app.repository.setMinutesSavedPerBlock(15)

        val updated = app.repository.settingsFlow.first()
        assertFalse(updated.blockYouTubeShorts)
        assertTrue(updated.blockInstagramReels)
        assertFalse(updated.blockBrowserShortsAndReels)
        assertEquals(BlockActionMode.BLOCK_SCREEN, updated.actionMode)
        assertEquals(15, updated.minutesSavedPerBlock)
    }

    @Test
    fun recordBlockAndResetStatsPreserveSettings() = runBlocking {
        app.repository.setMinutesSavedPerBlock(10)
        app.repository.resetStats()

        val countAfterYt = app.repository.recordBlock(BlockedPlatform.YOUTUBE_SHORTS, "system-test-yt")
        val countAfterIg = app.repository.recordBlock(BlockedPlatform.INSTAGRAM_REELS, "system-test-ig")
        assertEquals(1, countAfterYt)
        assertEquals(2, countAfterIg)

        val stats = app.repository.statsFlow.first()
        assertEquals(1, stats.todayYouTubeCount)
        assertEquals(1, stats.todayInstagramCount)
        assertEquals(2, stats.totalCount)
        assertEquals(20, stats.todaySavedMinutes)
        assertEquals(2, stats.recentEvents.size)

        app.repository.resetStats()
        val cleared = app.repository.statsFlow.first()
        assertEquals(0, cleared.totalCount)
        assertTrue(cleared.recentEvents.isEmpty())
        assertEquals(10, app.repository.settingsFlow.first().minutesSavedPerBlock)
    }

    @Test
    fun systemPermissionChecksAndOverlayActivityDoNotCrash() {
        // Verify OS queries run cleanly without SecurityException on target device.
        AccessibilityUtils.isAccessibilityServiceEnabled(app)
        AccessibilityUtils.isBatteryOptimizationIgnored(app)

        ActivityScenario.launch(BlockedOverlayActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
            }
        }

        val intent = android.content.Intent(app, BlockedOverlayActivity::class.java).apply {
            putExtra("extra_platform", BlockedPlatform.INSTAGRAM_REELS.name)
            putExtra("extra_reason", "s23-system-test")
        }
        ActivityScenario.launch<BlockedOverlayActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
            }
        }
    }
}
