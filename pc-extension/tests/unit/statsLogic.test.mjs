import assert from "node:assert/strict";
import test from "node:test";
import {
  DEFAULT_SETTINGS,
  DEFAULT_STATS_STATE,
  MAX_DAILY_DAYS,
  MAX_RECENT_EVENTS,
  addYouTubeUsageSeconds,
  buildDashboardStats,
  computeStreak,
  formatSavedDuration,
  isYouTubeLimitReached,
  recordBlockEvent,
  shiftDateIso,
} from "../../src/core/statsLogic.js";

test("records blocks, trims daily history to 30 days, and caps recent events at 20", () => {
  let state = DEFAULT_STATS_STATE;
  const baseDate = new Date(2026, 11, 28, 12, 0, 0).getTime();

  for (let i = 0; i < 35; i += 1) {
    const ts = baseDate - i * 86_400_000;
    const platform = i % 2 === 0 ? "YOUTUBE_SHORTS" : "INSTAGRAM_REELS";
    state = recordBlockEvent(state, platform, `reason-${i}`, ts).statsState;
  }

  assert.equal(Object.keys(state.dailyMap).length, MAX_DAILY_DAYS);
  assert.equal(state.recentEvents.length, MAX_RECENT_EVENTS);
  assert.equal(state.totalYouTubeCount, 18);
  assert.equal(state.totalInstagramCount, 17);
  assert.equal(state.recentEvents[0].reason, "reason-34");
});

test("builds zero-filled 7-day chart and computes totals and saved duration", () => {
  const todayIso = "2026-12-28";
  const state = {
    totalYouTubeCount: 5,
    totalInstagramCount: 4,
    dailyMap: {
      [todayIso]: { youtube: 2, instagram: 1 },
      [shiftDateIso(todayIso, -1)]: { youtube: 1, instagram: 0 },
      [shiftDateIso(todayIso, -4)]: { youtube: 0, instagram: 2 },
    },
    recentEvents: [],
  };

  const dashboard = buildDashboardStats(
    state,
    { ...DEFAULT_SETTINGS, minutesSavedPerBlock: 15 },
    todayIso,
  );

  assert.equal(dashboard.last7Days.length, 7);
  assert.equal(dashboard.last7Days[0].dateIso, "2026-12-22");
  assert.equal(dashboard.last7Days[6].dateIso, "2026-12-28");
  assert.equal(dashboard.todayTotalCount, 3);
  assert.equal(dashboard.todaySavedMinutes, 45);
  assert.equal(dashboard.totalCount, 9);
  assert.equal(dashboard.totalSavedMinutes, 135);
  assert.equal(dashboard.activeDaysStreak, 2);
});

test("computes streaks across active today, preserved yesterday, and broken cases", () => {
  const today = "2026-12-28";
  assert.equal(
    computeStreak(today, {
      "2026-12-28": { youtube: 1, instagram: 0 },
      "2026-12-27": { youtube: 0, instagram: 2 },
      "2026-12-26": { youtube: 1, instagram: 1 },
    }),
    3,
  );
  assert.equal(
    computeStreak(today, {
      "2026-12-27": { youtube: 1, instagram: 0 },
      "2026-12-26": { youtube: 0, instagram: 3 },
    }),
    2,
  );
  assert.equal(
    computeStreak(today, {
      "2026-12-25": { youtube: 2, instagram: 2 },
    }),
    0,
  );
});

test("formats Korean saved durations properly", () => {
  assert.equal(formatSavedDuration(0), "0분");
  assert.equal(formatSavedDuration(45), "45분");
  assert.equal(formatSavedDuration(60), "1시간");
  assert.equal(formatSavedDuration(135), "2시간 15분");
});

test("handles midnight rollover cleanly", () => {
  const day1 = new Date(2026, 11, 27, 23, 59, 0).getTime();
  const day2 = new Date(2026, 11, 28, 0, 1, 0).getTime();
  let state = DEFAULT_STATS_STATE;
  state = recordBlockEvent(state, "YOUTUBE_SHORTS", "late", day1).statsState;
  state = recordBlockEvent(state, "INSTAGRAM_REELS", "early", day2).statsState;

  const stats = buildDashboardStats(state, DEFAULT_SETTINGS, "2026-12-28");
  assert.equal(stats.todayTotalCount, 1);
  assert.equal(stats.todayInstagramCount, 1);
  assert.equal(stats.totalCount, 2);
  assert.equal(stats.activeDaysStreak, 2);
});

test("tracks YouTube watch time, rolls over at midnight, and detects limit reached", () => {
  let state = DEFAULT_STATS_STATE;
  state = addYouTubeUsageSeconds(state, 300, "2026-12-30");
  state = addYouTubeUsageSeconds(state, 600, "2026-12-30");
  assert.equal(state.youtubeUsedSeconds, 900);

  const settingsOn15Min = {
    ...DEFAULT_SETTINGS,
    youtubeDailyLimitEnabled: true,
    youtubeDailyLimitMinutes: 15,
  };
  assert.equal(isYouTubeLimitReached(state, settingsOn15Min, "2026-12-30"), true);
  assert.equal(isYouTubeLimitReached(state, { ...settingsOn15Min, youtubeDailyLimitEnabled: false }, "2026-12-30"), false);

  // Midnight rollover resets usedSeconds
  assert.equal(isYouTubeLimitReached(state, settingsOn15Min, "2026-12-31"), false);
  const rolled = addYouTubeUsageSeconds(state, 10, "2026-12-31");
  assert.equal(rolled.youtubeUsedSeconds, 10);
  const statsNext = buildDashboardStats(rolled, settingsOn15Min, "2026-12-31");
  assert.equal(statsNext.todayYouTubeUsedSeconds, 10);
});
