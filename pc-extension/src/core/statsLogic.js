/**
 * Pure statistics, settings, retention, streak, and Korean duration formatting logic.
 */

export const MAX_DAILY_DAYS = 30;
export const MAX_RECENT_EVENTS = 20;

export const DEFAULT_SETTINGS = Object.freeze({
  isMasterEnabled: true,
  blockYouTubeShorts: true,
  blockInstagramReels: true,
  hideFeedUi: true,
  showToastFeedback: true,
  minutesSavedPerBlock: 10,
  youtubeDailyLimitEnabled: false,
  youtubeDailyLimitMinutes: 60,
});

export const DEFAULT_STATS_STATE = Object.freeze({
  totalYouTubeCount: 0,
  totalInstagramCount: 0,
  dailyMap: Object.freeze({}),
  recentEvents: Object.freeze([]),
  youtubeUsageDate: "",
  youtubeUsedSeconds: 0,
});

export function toLocalDateIso(dateInput = new Date()) {
  const date = dateInput instanceof Date ? dateInput : new Date(dateInput);
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function shiftDateIso(dateIso, deltaDays) {
  const [y, m, d] = dateIso.split("-").map(Number);
  const date = new Date(y, m - 1, d);
  date.setDate(date.getDate() + deltaDays);
  return toLocalDateIso(date);
}

export function normalizeSettings(raw) {
  const source = raw && typeof raw === "object" ? raw : {};
  const minutesRaw = Number(source.minutesSavedPerBlock);
  const minutesSavedPerBlock = Number.isFinite(minutesRaw)
    ? Math.min(60, Math.max(1, Math.round(minutesRaw)))
    : DEFAULT_SETTINGS.minutesSavedPerBlock;

  const limitMinutesRaw = Number(source.youtubeDailyLimitMinutes);
  const youtubeDailyLimitMinutes = Number.isFinite(limitMinutesRaw)
    ? Math.min(480, Math.max(5, Math.round(limitMinutesRaw)))
    : DEFAULT_SETTINGS.youtubeDailyLimitMinutes;

  return {
    isMasterEnabled:
      typeof source.isMasterEnabled === "boolean"
        ? source.isMasterEnabled
        : DEFAULT_SETTINGS.isMasterEnabled,
    blockYouTubeShorts:
      typeof source.blockYouTubeShorts === "boolean"
        ? source.blockYouTubeShorts
        : DEFAULT_SETTINGS.blockYouTubeShorts,
    blockInstagramReels:
      typeof source.blockInstagramReels === "boolean"
        ? source.blockInstagramReels
        : DEFAULT_SETTINGS.blockInstagramReels,
    hideFeedUi:
      typeof source.hideFeedUi === "boolean"
        ? source.hideFeedUi
        : DEFAULT_SETTINGS.hideFeedUi,
    showToastFeedback:
      typeof source.showToastFeedback === "boolean"
        ? source.showToastFeedback
        : DEFAULT_SETTINGS.showToastFeedback,
    minutesSavedPerBlock,
    youtubeDailyLimitEnabled:
      typeof source.youtubeDailyLimitEnabled === "boolean"
        ? source.youtubeDailyLimitEnabled
        : DEFAULT_SETTINGS.youtubeDailyLimitEnabled,
    youtubeDailyLimitMinutes,
  };
}

export function normalizeStatsState(raw) {
  const source = raw && typeof raw === "object" ? raw : {};
  const dailyMap = {};
  if (source.dailyMap && typeof source.dailyMap === "object") {
    for (const [dateKey, entry] of Object.entries(source.dailyMap)) {
      if (!/^\d{4}-\d{2}-\d{2}$/.test(dateKey) || !entry || typeof entry !== "object") {
        continue;
      }
      dailyMap[dateKey] = {
        youtube: Math.max(0, Math.floor(Number(entry.youtube) || 0)),
        instagram: Math.max(0, Math.floor(Number(entry.instagram) || 0)),
      };
    }
  }

  const recentEvents = Array.isArray(source.recentEvents)
    ? source.recentEvents
        .filter(
          (item) =>
            item &&
            typeof item === "object" &&
            (item.platform === "YOUTUBE_SHORTS" || item.platform === "INSTAGRAM_REELS") &&
            Number.isFinite(Number(item.timestampMillis)),
        )
        .slice(0, MAX_RECENT_EVENTS)
        .map((item) => ({
          timestampMillis: Number(item.timestampMillis),
          platform: item.platform,
          reason: String(item.reason || "").trim(),
        }))
    : [];

  const youtubeUsageDate =
    typeof source.youtubeUsageDate === "string" && /^\d{4}-\d{2}-\d{2}$/.test(source.youtubeUsageDate)
      ? source.youtubeUsageDate
      : "";
  const youtubeUsedSeconds = Math.max(0, Math.floor(Number(source.youtubeUsedSeconds) || 0));

  return {
    totalYouTubeCount: Math.max(0, Math.floor(Number(source.totalYouTubeCount) || 0)),
    totalInstagramCount: Math.max(0, Math.floor(Number(source.totalInstagramCount) || 0)),
    dailyMap,
    recentEvents,
    youtubeUsageDate,
    youtubeUsedSeconds,
  };
}

export function addYouTubeUsageSeconds(statsState, deltaSeconds, todayIso = toLocalDateIso()) {
  const current = normalizeStatsState(statsState);
  const safeDelta = Math.max(0, Math.floor(Number(deltaSeconds) || 0));
  const baseSeconds = current.youtubeUsageDate === todayIso ? current.youtubeUsedSeconds : 0;
  return {
    ...current,
    youtubeUsageDate: todayIso,
    youtubeUsedSeconds: baseSeconds + safeDelta,
  };
}

export function isYouTubeLimitReached(statsState, settings, todayIso = toLocalDateIso()) {
  const normalizedSettings = normalizeSettings(settings);
  if (!normalizedSettings.isMasterEnabled || !normalizedSettings.youtubeDailyLimitEnabled) {
    return false;
  }
  const normalizedStats = normalizeStatsState(statsState);
  const usedSeconds =
    normalizedStats.youtubeUsageDate === todayIso ? normalizedStats.youtubeUsedSeconds : 0;
  return usedSeconds >= normalizedSettings.youtubeDailyLimitMinutes * 60;
}

export function trimDailyMap(dailyMap, maxDays = MAX_DAILY_DAYS) {
  const sortedKeys = Object.keys(dailyMap).sort((a, b) => (a < b ? 1 : a > b ? -1 : 0));
  const trimmed = {};
  for (const key of sortedKeys.slice(0, Math.max(0, maxDays))) {
    trimmed[key] = dailyMap[key];
  }
  return trimmed;
}

export function recordBlockEvent(statsState, platform, reason, nowMillis = Date.now()) {
  const current = normalizeStatsState(statsState);
  const dateIso = toLocalDateIso(nowMillis);
  const day = current.dailyMap[dateIso] ?? { youtube: 0, instagram: 0 };

  const updatedDay =
    platform === "YOUTUBE_SHORTS"
      ? { youtube: day.youtube + 1, instagram: day.instagram }
      : { youtube: day.youtube, instagram: day.instagram + 1 };

  const nextDailyMap = trimDailyMap({
    ...current.dailyMap,
    [dateIso]: updatedDay,
  });

  const nextRecent = [
    {
      timestampMillis: nowMillis,
      platform,
      reason: String(reason || "").trim(),
    },
    ...current.recentEvents,
  ].slice(0, MAX_RECENT_EVENTS);

  const nextState = {
    totalYouTubeCount:
      platform === "YOUTUBE_SHORTS"
        ? current.totalYouTubeCount + 1
        : current.totalYouTubeCount,
    totalInstagramCount:
      platform === "INSTAGRAM_REELS"
        ? current.totalInstagramCount + 1
        : current.totalInstagramCount,
    dailyMap: nextDailyMap,
    recentEvents: nextRecent,
    youtubeUsageDate: current.youtubeUsageDate,
    youtubeUsedSeconds: current.youtubeUsedSeconds,
  };

  return {
    statsState: nextState,
    todayTotalCount: updatedDay.youtube + updatedDay.instagram,
  };
}

export function computeStreak(todayIso, dailyMap) {
  const todayEntry = dailyMap[todayIso];
  const todayTotal = (todayEntry?.youtube || 0) + (todayEntry?.instagram || 0);
  let cursor = todayTotal > 0 ? todayIso : shiftDateIso(todayIso, -1);
  let streak = 0;

  while (true) {
    const entry = dailyMap[cursor];
    const total = (entry?.youtube || 0) + (entry?.instagram || 0);
    if (total <= 0) break;
    streak += 1;
    cursor = shiftDateIso(cursor, -1);
  }
  return streak;
}

export function buildDashboardStats(statsState, settings, todayIso = toLocalDateIso()) {
  const normalized = normalizeStatsState(statsState);
  const safeMinutes = normalizeSettings(settings).minutesSavedPerBlock;
  const todayEntry = normalized.dailyMap[todayIso] ?? { youtube: 0, instagram: 0 };

  const last7Days = [];
  for (let offset = 6; offset >= 0; offset -= 1) {
    const dateIso = shiftDateIso(todayIso, -offset);
    const entry = normalized.dailyMap[dateIso] ?? { youtube: 0, instagram: 0 };
    last7Days.push({
      dateIso,
      youtubeCount: entry.youtube,
      instagramCount: entry.instagram,
      totalCount: entry.youtube + entry.instagram,
    });
  }

  const todayTotalCount = todayEntry.youtube + todayEntry.instagram;
  const totalCount = normalized.totalYouTubeCount + normalized.totalInstagramCount;
  const todayYouTubeUsedSeconds =
    normalized.youtubeUsageDate === todayIso ? normalized.youtubeUsedSeconds : 0;

  return {
    todayYouTubeCount: todayEntry.youtube,
    todayInstagramCount: todayEntry.instagram,
    todayTotalCount,
    totalYouTubeCount: normalized.totalYouTubeCount,
    totalInstagramCount: normalized.totalInstagramCount,
    totalCount,
    minutesSavedPerBlock: safeMinutes,
    todaySavedMinutes: todayTotalCount * safeMinutes,
    totalSavedMinutes: totalCount * safeMinutes,
    todayYouTubeUsedSeconds,
    activeDaysStreak: computeStreak(todayIso, normalized.dailyMap),
    last7Days,
    recentEvents: normalized.recentEvents,
  };
}

export function formatSavedDuration(minutes) {
  const safe = Math.max(0, Math.floor(Number(minutes) || 0));
  if (safe < 60) return `${safe}분`;
  const hours = Math.floor(safe / 60);
  const remain = safe % 60;
  return remain === 0 ? `${hours}시간` : `${hours}시간 ${remain}분`;
}
