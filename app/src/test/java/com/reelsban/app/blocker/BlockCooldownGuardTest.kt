package com.reelsban.app.blocker

import com.reelsban.app.model.BlockedPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockCooldownGuardTest {

    @Test
    fun ignoresDuplicateEventsInsideActionCooldown() {
        val guard = BlockCooldownGuard(
            actionCooldownMillis = 850L,
            statDedupeWindowMillis = 2_800L,
            escalationWindowMillis = 3_200L,
        )

        val first = guard.evaluate(BlockedPlatform.YOUTUBE_SHORTS, nowMillis = 1_000L)
        assertEquals(BlockDirective.PERFORM_BACK, first.directive)
        assertTrue(first.shouldRecordStat)

        val duplicate = guard.evaluate(BlockedPlatform.YOUTUBE_SHORTS, nowMillis = 1_500L)
        assertEquals(BlockDirective.IGNORE, duplicate.directive)
        assertFalse(duplicate.shouldRecordStat)
    }

    @Test
    fun escalatesWithoutDoubleCountingInsideDedupeWindow() {
        val guard = BlockCooldownGuard(
            actionCooldownMillis = 850L,
            statDedupeWindowMillis = 2_800L,
            escalationWindowMillis = 3_200L,
        )

        val first = guard.evaluate(BlockedPlatform.INSTAGRAM_REELS, nowMillis = 1_000L)
        assertEquals(BlockDirective.PERFORM_BACK, first.directive)
        assertTrue(first.shouldRecordStat)

        val second = guard.evaluate(BlockedPlatform.INSTAGRAM_REELS, nowMillis = 2_000L)
        assertEquals(BlockDirective.PERFORM_FALLBACK_ESCAPE, second.directive)
        assertFalse(second.shouldRecordStat)
    }

    @Test
    fun resetsDirectiveAndStatRecordingAfterWindowsElapse() {
        val guard = BlockCooldownGuard(
            actionCooldownMillis = 850L,
            statDedupeWindowMillis = 2_800L,
            escalationWindowMillis = 3_200L,
        )

        guard.evaluate(BlockedPlatform.YOUTUBE_SHORTS, nowMillis = 1_000L)
        val afterCooldown = guard.evaluate(BlockedPlatform.YOUTUBE_SHORTS, nowMillis = 5_000L)
        assertEquals(BlockDirective.PERFORM_BACK, afterCooldown.directive)
        assertTrue(afterCooldown.shouldRecordStat)
    }

    @Test
    fun allowsImmediateActionAndCountWhenSwitchingPlatforms() {
        val guard = BlockCooldownGuard(
            actionCooldownMillis = 850L,
            statDedupeWindowMillis = 2_800L,
            escalationWindowMillis = 3_200L,
        )

        val first = guard.evaluate(BlockedPlatform.YOUTUBE_SHORTS, nowMillis = 1_000L)
        assertEquals(BlockDirective.PERFORM_BACK, first.directive)
        assertTrue(first.shouldRecordStat)

        val switched = guard.evaluate(BlockedPlatform.INSTAGRAM_REELS, nowMillis = 1_100L)
        assertEquals(BlockDirective.PERFORM_BACK, switched.directive)
        assertTrue(switched.shouldRecordStat)
    }

    @Test
    fun dualSplitScreenAlternatingPlatformsDoNotDoubleCount() {
        val guard = BlockCooldownGuard(
            actionCooldownMillis = 850L,
            statDedupeWindowMillis = 2_800L,
            escalationWindowMillis = 3_200L,
        )

        val ytFirst = guard.evaluate(BlockedPlatform.YOUTUBE_SHORTS, nowMillis = 1_000L)
        val igFirst = guard.evaluate(BlockedPlatform.INSTAGRAM_REELS, nowMillis = 1_050L)
        assertTrue(ytFirst.shouldRecordStat)
        assertTrue(igFirst.shouldRecordStat)

        val ytSecond = guard.evaluate(BlockedPlatform.YOUTUBE_SHORTS, nowMillis = 2_000L)
        val igSecond = guard.evaluate(BlockedPlatform.INSTAGRAM_REELS, nowMillis = 2_050L)
        assertEquals(BlockDirective.PERFORM_FALLBACK_ESCAPE, ytSecond.directive)
        assertEquals(BlockDirective.PERFORM_FALLBACK_ESCAPE, igSecond.directive)
        assertFalse(ytSecond.shouldRecordStat)
        assertFalse(igSecond.shouldRecordStat)
    }
}
