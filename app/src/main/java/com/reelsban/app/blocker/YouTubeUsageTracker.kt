package com.reelsban.app.blocker

/**
 * Pure Kotlin state machine tracking daily YouTube foreground usage while the screen is on.
 * Clamps single deltas so clock jumps or deep-sleep pauses never inflate usage time.
 */
class YouTubeUsageTracker(
    private val maxSingleDeltaMillis: Long = 120_000L,
    private val fiveMinuteWarningThresholdMillis: Long = 300_000L,
) {
    data class UsageSnapshot(
        val dateIso: String,
        val usedMillis: Long,
        val deltaMillis: Long,
        val isActiveSession: Boolean,
        val remainingMillis: Long,
        val isLimitReached: Boolean,
        val shouldWarnFiveMinutesLeft: Boolean,
    )

    private var currentDateIso: String = ""
    private var usedMillis: Long = 0L
    private var sessionStartMillis: Long? = null
    private var warnedFiveMinDate: String = ""

    @Synchronized
    fun hydrate(
        persistedDateIso: String,
        persistedSeconds: Int,
        todayIso: String,
    ) {
        if (currentDateIso != todayIso) {
            currentDateIso = todayIso
            usedMillis = 0L
            sessionStartMillis = null
            warnedFiveMinDate = ""
        }
        if (persistedDateIso == todayIso) {
            val persistedMillis = persistedSeconds.coerceAtLeast(0).toLong() * 1_000L
            if (persistedMillis > usedMillis) {
                usedMillis = persistedMillis
            }
        }
    }

    @Synchronized
    fun resetForToday(todayIso: String) {
        currentDateIso = todayIso
        usedMillis = 0L
        sessionStartMillis = null
        warnedFiveMinDate = ""
    }

    @Synchronized
    fun sync(
        isYouTubeActive: Boolean,
        isScreenInteractive: Boolean,
        limitEnabled: Boolean,
        limitMinutes: Int,
        nowMillis: Long,
        todayIso: String,
    ): UsageSnapshot {
        if (currentDateIso != todayIso) {
            currentDateIso = todayIso
            usedMillis = 0L
            sessionStartMillis = null
            warnedFiveMinDate = ""
        }

        val deltaMillis = sessionStartMillis?.let { startedAt ->
            (nowMillis - startedAt).coerceIn(0L, maxSingleDeltaMillis)
        } ?: 0L
        if (deltaMillis > 0L) {
            usedMillis += deltaMillis
        }

        val shouldBeActive = isYouTubeActive && isScreenInteractive
        sessionStartMillis = if (shouldBeActive) nowMillis else null

        val safeLimitMinutes = limitMinutes.coerceIn(5, 480)
        val limitMillis = safeLimitMinutes.toLong() * 60_000L
        val remainingMillis = (limitMillis - usedMillis).coerceAtLeast(0L)
        val isLimitReached = limitEnabled && usedMillis >= limitMillis

        val shouldWarn = limitEnabled &&
            safeLimitMinutes > 5 &&
            shouldBeActive &&
            remainingMillis in 1L..fiveMinuteWarningThresholdMillis &&
            warnedFiveMinDate != todayIso
        if (shouldWarn) {
            warnedFiveMinDate = todayIso
        }

        return UsageSnapshot(
            dateIso = todayIso,
            usedMillis = usedMillis,
            deltaMillis = deltaMillis,
            isActiveSession = shouldBeActive,
            remainingMillis = remainingMillis,
            isLimitReached = isLimitReached,
            shouldWarnFiveMinutesLeft = shouldWarn,
        )
    }

    @Synchronized
    fun usedSeconds(
        nowMillis: Long,
        todayIso: String,
    ): Int {
        if (currentDateIso != todayIso) return 0
        val pendingDelta = sessionStartMillis?.let { startedAt ->
            (nowMillis - startedAt).coerceIn(0L, maxSingleDeltaMillis)
        } ?: 0L
        return ((usedMillis + pendingDelta) / 1_000L).toInt().coerceAtLeast(0)
    }
}
