package com.reelsban.app.blocker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeUsageTrackerTest {

    @Test
    fun accumulatesActiveWatchTimeAndPausesWhenInactiveOrScreenOff() {
        val tracker = YouTubeUsageTracker()

        val start = tracker.sync(
            isYouTubeActive = true,
            isScreenInteractive = true,
            limitEnabled = true,
            limitMinutes = 30,
            nowMillis = 1_000L,
            todayIso = "2026-12-31",
        )
        assertEquals(0L, start.usedMillis)
        assertTrue(start.isActiveSession)

        val tick = tracker.sync(
            isYouTubeActive = true,
            isScreenInteractive = true,
            limitEnabled = true,
            limitMinutes = 30,
            nowMillis = 61_000L,
            todayIso = "2026-12-31",
        )
        assertEquals(60_000L, tick.usedMillis)
        assertEquals(60, tracker.usedSeconds(61_000L, "2026-12-31"))

        val leave = tracker.sync(
            isYouTubeActive = false,
            isScreenInteractive = true,
            limitEnabled = true,
            limitMinutes = 30,
            nowMillis = 91_000L,
            todayIso = "2026-12-31",
        )
        assertEquals(90_000L, leave.usedMillis)
        assertFalse(leave.isActiveSession)

        // Away time must NOT accumulate
        val returnLater = tracker.sync(
            isYouTubeActive = true,
            isScreenInteractive = false,
            limitEnabled = true,
            limitMinutes = 30,
            nowMillis = 600_000L,
            todayIso = "2026-12-31",
        )
        assertEquals(90_000L, returnLater.usedMillis)
        assertFalse(returnLater.isActiveSession)
    }

    @Test
    fun clampsClockJumpDeltaAndResetsAtMidnightOrManualReset() {
        val tracker = YouTubeUsageTracker(maxSingleDeltaMillis = 120_000L)
        tracker.sync(true, true, true, 60, nowMillis = 0L, todayIso = "2026-12-31")

        // Simulated 2-hour clock jump should clamp to 120s
        val jumped = tracker.sync(true, true, true, 60, nowMillis = 7_200_000L, todayIso = "2026-12-31")
        assertEquals(120_000L, jumped.usedMillis)

        // Midnight rollover resets to 0
        val nextDay = tracker.sync(true, true, true, 60, nowMillis = 7_230_000L, todayIso = "2027-01-01")
        assertEquals(0L, nextDay.usedMillis)

        // Manual reset clears accumulated usage
        val afterMin = tracker.sync(true, true, true, 60, nowMillis = 7_290_000L, todayIso = "2027-01-01")
        assertEquals(60_000L, afterMin.usedMillis)
        tracker.resetForToday("2027-01-01")
        assertEquals(0, tracker.usedSeconds(7_300_000L, "2027-01-01"))
    }

    @Test
    fun emitsFiveMinuteWarningOnceAndTriggersLimitReached() {
        val tracker = YouTubeUsageTracker()
        tracker.hydrate("2026-12-31", persistedSeconds = 26 * 60, todayIso = "2026-12-31")

        val warn = tracker.sync(
            isYouTubeActive = true,
            isScreenInteractive = true,
            limitEnabled = true,
            limitMinutes = 30,
            nowMillis = 1_000L,
            todayIso = "2026-12-31",
        )
        assertTrue(warn.shouldWarnFiveMinutesLeft)
        assertFalse(warn.isLimitReached)

        // Second tick while still under 5 minutes remaining must not warn again
        val noRepeat = tracker.sync(
            isYouTubeActive = true,
            isScreenInteractive = true,
            limitEnabled = true,
            limitMinutes = 30,
            nowMillis = 61_000L,
            todayIso = "2026-12-31",
        )
        assertFalse(noRepeat.shouldWarnFiveMinutesLeft)
        assertFalse(noRepeat.isLimitReached)

        // Reaching 30 minutes triggers limitReached
        tracker.hydrate("2026-12-31", persistedSeconds = 30 * 60, todayIso = "2026-12-31")
        val reached = tracker.sync(
            isYouTubeActive = true,
            isScreenInteractive = true,
            limitEnabled = true,
            limitMinutes = 30,
            nowMillis = 62_000L,
            todayIso = "2026-12-31",
        )
        assertTrue(reached.isLimitReached)
        assertEquals(0L, reached.remainingMillis)

        // Disabled limit does not trigger limitReached
        val disabled = tracker.sync(
            isYouTubeActive = true,
            isScreenInteractive = true,
            limitEnabled = false,
            limitMinutes = 30,
            nowMillis = 63_000L,
            todayIso = "2026-12-31",
        )
        assertFalse(disabled.isLimitReached)
    }

    @Test
    fun detectsYouTubeBrowserUrlsAccurately() {
        assertTrue(ShortsDetector.isYouTubeBrowserUrl("https://m.youtube.com/watch?v=abc123"))
        assertTrue(ShortsDetector.isYouTubeBrowserUrl("www.youtube.com/"))
        assertTrue(ShortsDetector.isYouTubeBrowserUrl("https://youtube.com/shorts/xyz"))
        assertFalse(ShortsDetector.isYouTubeBrowserUrl("https://notyoutube.com/watch?v=1"))
        assertFalse(ShortsDetector.isYouTubeBrowserUrl("https://www.instagram.com/direct/inbox/"))
    }
}
