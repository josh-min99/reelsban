package com.reelsban.app.blocker

import com.reelsban.app.model.BlockedPlatform
import java.util.EnumMap

enum class BlockDirective {
    IGNORE,
    PERFORM_BACK,
    PERFORM_FALLBACK_ESCAPE,
}

data class CooldownDecision(
    val directive: BlockDirective,
    val shouldRecordStat: Boolean,
)

/**
 * Prevents repeated back presses from exiting the entire host app
 * and prevents double-counting a single Shorts/Reels entry in statistics.
 * Tracks each platform independently so dual split-screen apps cannot defeat deduping.
 */
class BlockCooldownGuard(
    private val actionCooldownMillis: Long = 850L,
    private val statDedupeWindowMillis: Long = 2_800L,
    private val escalationWindowMillis: Long = 3_200L,
) {
    private class PlatformState(
        var lastActionTimeMillis: Long = -1L,
        var lastStatTimeMillis: Long = -1L,
        var consecutiveAttempts: Int = 0,
    )

    private val states = EnumMap<BlockedPlatform, PlatformState>(BlockedPlatform::class.java)

    @Synchronized
    fun evaluate(platform: BlockedPlatform, nowMillis: Long): CooldownDecision {
        val state = states.getOrPut(platform) { PlatformState() }

        if (state.lastActionTimeMillis >= 0 && nowMillis - state.lastActionTimeMillis < actionCooldownMillis) {
            return CooldownDecision(
                directive = BlockDirective.IGNORE,
                shouldRecordStat = false,
            )
        }

        val isEscalatingSameEntry =
            state.lastActionTimeMillis >= 0 &&
                nowMillis - state.lastActionTimeMillis <= escalationWindowMillis

        state.consecutiveAttempts = if (isEscalatingSameEntry) state.consecutiveAttempts + 1 else 1

        val shouldRecordStat =
            state.lastStatTimeMillis < 0 ||
                nowMillis - state.lastStatTimeMillis >= statDedupeWindowMillis

        state.lastActionTimeMillis = nowMillis
        if (shouldRecordStat) {
            state.lastStatTimeMillis = nowMillis
        }

        val directive = if (state.consecutiveAttempts >= 2) {
            BlockDirective.PERFORM_FALLBACK_ESCAPE
        } else {
            BlockDirective.PERFORM_BACK
        }

        return CooldownDecision(
            directive = directive,
            shouldRecordStat = shouldRecordStat,
        )
    }

    @Synchronized
    fun reset() {
        states.clear()
    }
}
