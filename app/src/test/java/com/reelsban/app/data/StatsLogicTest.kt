package com.reelsban.app.data

import com.reelsban.app.model.BlockEventRecord
import com.reelsban.app.model.BlockedPlatform
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsLogicTest {

    @Test
    fun dailyMapRoundTripAnd30DayCap() {
        val base = LocalDate.of(2026, 12, 28)
        val map = (0L until 35L).associate { offset ->
            base.minusDays(offset) to (offset.toInt() to (offset.toInt() + 1))
        }

        val encoded = StatsLogic.encodeDailyMap(map)
        val parsed = StatsLogic.parseDailyMap(encoded)

        assertEquals(30, parsed.size)
        assertTrue(parsed.containsKey(base))
        assertTrue(parsed.containsKey(base.minusDays(29)))
        assertEquals(0 to 1, parsed[base])
        assertEquals(29 to 30, parsed[base.minusDays(29)])
    }

    @Test
    fun parseDailyMapIgnoresMalformedEntries() {
        val parsed = StatsLogic.parseDailyMap("bad-entry;2026-12-28:3:5;2026-99-99:1:1;2026-12-27:a:2")
        assertEquals(1, parsed.size)
        assertEquals(3 to 5, parsed[LocalDate.of(2026, 12, 28)])
    }

    @Test
    fun recentEventsRoundTripSanitizesAndCapsAt20() {
        val events = (1..25).map { idx ->
            BlockEventRecord(
                timestampMillis = 1_700_000_000_000L + idx,
                platform = if (idx % 2 == 0) BlockedPlatform.YOUTUBE_SHORTS else BlockedPlatform.INSTAGRAM_REELS,
                reason = "reason|$idx\nline",
            )
        }

        val encoded = StatsLogic.encodeRecentEvents(events)
        val parsed = StatsLogic.parseRecentEvents(encoded)

        assertEquals(20, parsed.size)
        assertEquals("reason/1 line", parsed.first().reason)
        assertEquals(BlockedPlatform.INSTAGRAM_REELS, parsed.first().platform)
        assertEquals("reason/20 line", parsed.last().reason)
    }

    @Test
    fun buildDashboardStatsFills7DaysAndComputesTotals() {
        val today = LocalDate.of(2026, 12, 28)
        val dailyMap = mapOf(
            today to (2 to 3),
            today.minusDays(1) to (1 to 0),
            today.minusDays(3) to (0 to 4),
        )

        val stats = StatsLogic.buildDashboardStats(
            today = today,
            dailyMap = dailyMap,
            totalYouTube = 12,
            totalInstagram = 18,
            minutesSavedPerBlock = 10,
            recentEvents = emptyList(),
        )

        assertEquals(7, stats.last7Days.size)
        assertEquals("2026-12-22", stats.last7Days.first().dateIso)
        assertEquals("2026-12-28", stats.last7Days.last().dateIso)
        assertEquals(2, stats.todayYouTubeCount)
        assertEquals(3, stats.todayInstagramCount)
        assertEquals(5, stats.todayTotalCount)
        assertEquals(50, stats.todaySavedMinutes)
        assertEquals(30, stats.totalCount)
        assertEquals(300, stats.totalSavedMinutes)
        assertEquals(2, stats.activeDaysStreak)
    }

    @Test
    fun computeStreakHandlesTodayAndYesterdayCases() {
        val today = LocalDate.of(2026, 12, 28)

        val activeToday = mapOf(
            today to (1 to 0),
            today.minusDays(1) to (0 to 2),
            today.minusDays(2) to (3 to 0),
        )
        assertEquals(3, StatsLogic.computeStreak(today, activeToday))

        val preservedFromYesterday = mapOf(
            today.minusDays(1) to (1 to 0),
            today.minusDays(2) to (2 to 1),
        )
        assertEquals(2, StatsLogic.computeStreak(today, preservedFromYesterday))

        val broken = mapOf(
            today.minusDays(2) to (1 to 1),
        )
        assertEquals(0, StatsLogic.computeStreak(today, broken))
    }

    @Test
    fun formatSavedDurationFormatsKoreanCorrectly() {
        assertEquals("0분", StatsLogic.formatSavedDuration(0))
        assertEquals("10분", StatsLogic.formatSavedDuration(10))
        assertEquals("1시간", StatsLogic.formatSavedDuration(60))
        assertEquals("1시간 25분", StatsLogic.formatSavedDuration(85))
        assertEquals("2시간", StatsLogic.formatSavedDuration(120))
    }
}
