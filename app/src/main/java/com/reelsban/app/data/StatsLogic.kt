package com.reelsban.app.data

import com.reelsban.app.model.BlockEventRecord
import com.reelsban.app.model.BlockedPlatform
import com.reelsban.app.model.DailyBlockStat
import com.reelsban.app.model.DashboardStats
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Pure Kotlin serialization and aggregation helpers for block statistics.
 */
object StatsLogic {

    private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun parseDailyMap(raw: String): Map<LocalDate, Pair<Int, Int>> {
        if (raw.isBlank()) return emptyMap()
        val result = mutableMapOf<LocalDate, Pair<Int, Int>>()
        for (entry in raw.split(';')) {
            val parts = entry.split(':')
            if (parts.size != 3) continue
            val date = runCatching { LocalDate.parse(parts[0].trim(), isoFormatter) }.getOrNull() ?: continue
            val yt = parts[1].trim().toIntOrNull()?.coerceAtLeast(0) ?: continue
            val ig = parts[2].trim().toIntOrNull()?.coerceAtLeast(0) ?: continue
            result[date] = yt to ig
        }
        return result
    }

    fun encodeDailyMap(
        map: Map<LocalDate, Pair<Int, Int>>,
        maxDays: Int = 30,
    ): String {
        if (map.isEmpty() || maxDays <= 0) return ""
        return map.entries
            .sortedByDescending { it.key }
            .take(maxDays)
            .joinToString(separator = ";") { (date, counts) ->
                val yt = counts.first.coerceAtLeast(0)
                val ig = counts.second.coerceAtLeast(0)
                "${date.format(isoFormatter)}:$yt:$ig"
            }
    }

    fun parseRecentEvents(raw: String): List<BlockEventRecord> {
        if (raw.isBlank()) return emptyList()
        val result = mutableListOf<BlockEventRecord>()
        for (line in raw.split('\n')) {
            if (line.isBlank()) continue
            val parts = line.split('|', limit = 3)
            if (parts.size != 3) continue
            val timestamp = parts[0].trim().toLongOrNull() ?: continue
            val platform = runCatching { BlockedPlatform.valueOf(parts[1].trim()) }.getOrNull() ?: continue
            val reason = parts[2].trim()
            result.add(
                BlockEventRecord(
                    timestampMillis = timestamp,
                    platform = platform,
                    reason = reason,
                ),
            )
        }
        return result
    }

    fun encodeRecentEvents(
        events: List<BlockEventRecord>,
        maxItems: Int = 20,
    ): String {
        if (events.isEmpty() || maxItems <= 0) return ""
        return events
            .take(maxItems)
            .joinToString(separator = "\n") { event ->
                val sanitizedReason = event.reason
                    .replace('|', '/')
                    .replace('\n', ' ')
                    .replace('\r', ' ')
                    .trim()
                "${event.timestampMillis}|${event.platform.name}|$sanitizedReason"
            }
    }

    fun computeStreak(
        today: LocalDate,
        dailyMap: Map<LocalDate, Pair<Int, Int>>,
    ): Int {
        val todayCounts = dailyMap[today]
        val todayTotal = (todayCounts?.first ?: 0) + (todayCounts?.second ?: 0)
        var cursor = if (todayTotal > 0) today else today.minusDays(1)
        var streak = 0
        while (true) {
            val counts = dailyMap[cursor] ?: break
            if (counts.first + counts.second <= 0) break
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun buildDashboardStats(
        today: LocalDate,
        dailyMap: Map<LocalDate, Pair<Int, Int>>,
        totalYouTube: Int,
        totalInstagram: Int,
        minutesSavedPerBlock: Int,
        recentEvents: List<BlockEventRecord>,
    ): DashboardStats {
        val todayPair = dailyMap[today] ?: (0 to 0)
        val last7Days = (6L downTo 0L).map { offset ->
            val date = today.minusDays(offset)
            val pair = dailyMap[date] ?: (0 to 0)
            DailyBlockStat(
                dateIso = date.format(isoFormatter),
                youtubeCount = pair.first.coerceAtLeast(0),
                instagramCount = pair.second.coerceAtLeast(0),
            )
        }
        return DashboardStats(
            todayYouTubeCount = todayPair.first.coerceAtLeast(0),
            todayInstagramCount = todayPair.second.coerceAtLeast(0),
            totalYouTubeCount = totalYouTube.coerceAtLeast(0),
            totalInstagramCount = totalInstagram.coerceAtLeast(0),
            minutesSavedPerBlock = minutesSavedPerBlock.coerceAtLeast(1),
            activeDaysStreak = computeStreak(today, dailyMap),
            last7Days = last7Days,
            recentEvents = recentEvents,
        )
    }

    fun formatSavedDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        if (safe < 60) return "${safe}분"
        val hours = safe / 60
        val remain = safe % 60
        return if (remain == 0) "${hours}시간" else "${hours}시간 ${remain}분"
    }
}
