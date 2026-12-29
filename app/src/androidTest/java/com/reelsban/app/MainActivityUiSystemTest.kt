package com.reelsban.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reelsban.app.model.BlockActionMode
import com.reelsban.app.model.BlockSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityUiSystemTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private lateinit var app: ReelsBanApp
    private lateinit var originalSettings: BlockSettings

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext<ReelsBanApp>()
        originalSettings = app.repository.settingsFlow.first()
        app.repository.setBlockBrowserShortsAndReels(true)
        app.repository.setActionMode(BlockActionMode.INSTANT_BACK)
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
    fun dashboardSectionsRenderAndControlsPersist() {
        composeTestRule.onNodeWithText("릴스금지").assertIsDisplayed()
        composeTestRule.onNodeWithText("오늘의 방어").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("switch_browser"))
        composeTestRule.onNodeWithText("차단 대상").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_browser").assertIsOn().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("switch_browser").assertIsOff()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("최근 7일 차단 추이"))
        composeTestRule.onNodeWithText("최근 7일 차단 추이").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("action_mode_BLOCK_SCREEN"))
        composeTestRule.onNodeWithText("차단 동작 및 설정").assertIsDisplayed()
        composeTestRule.onNodeWithTag("action_mode_BLOCK_SCREEN").performClick()
        composeTestRule.waitForIdle()

        runBlocking {
            val saved = withTimeout(3_000) {
                app.repository.settingsFlow.first {
                    !it.blockBrowserShortsAndReels && it.actionMode == BlockActionMode.BLOCK_SCREEN
                }
            }
            org.junit.Assert.assertFalse(saved.blockBrowserShortsAndReels)
            org.junit.Assert.assertEquals(BlockActionMode.BLOCK_SCREEN, saved.actionMode)
        }

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("button_reset_stats"))
        composeTestRule.onNodeWithTag("button_reset_stats").performClick()
        composeTestRule.onNodeWithText("통계를 초기화할까요?").assertIsDisplayed()
        composeTestRule.onNodeWithText("취소").performClick()
        composeTestRule.onNodeWithText("통계를 초기화할까요?").assertDoesNotExist()
    }
}
