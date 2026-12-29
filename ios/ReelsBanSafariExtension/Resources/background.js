/**
 * Safari Web Extension background worker with native App Group sync and local fallback.
 */
const NATIVE_APP_ID = "com.reelsban.ios";
const SETTINGS_KEY = "reelsban_settings";
const STATS_KEY = "reelsban_stats";
const DEDUPE_WINDOW_MS = 2500;

export const DEFAULT_SETTINGS = Object.freeze({
  isMasterEnabled: true,
  blockYouTubeShorts: true,
  blockInstagramReels: true,
  hideFeedUi: true,
  showToastFeedback: true,
  minutesSavedPerBlock: 10,
});

function getExtApi() {
  return globalThis.browser ?? globalThis.chrome ?? null;
}

function todayIso(nowMillis = Date.now()) {
  const date = new Date(nowMillis);
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

export class SafariCooldownGuard {
  constructor(windowMillis = DEDUPE_WINDOW_MS) {
    this.windowMillis = windowMillis;
    this.lastSeen = new Map();
  }

  canRecord(tabId, platform, nowMillis = Date.now()) {
    const key = `${tabId}:${platform}`;
    const prev = this.lastSeen.get(key);
    if (prev !== undefined && nowMillis - prev < this.windowMillis) {
      return false;
    }
    this.lastSeen.set(key, nowMillis);
    return true;
  }

  reset() {
    this.lastSeen.clear();
  }
}

const cooldownGuard = new SafariCooldownGuard();

async function storageGet(keys) {
  const api = getExtApi();
  const storage = api?.storage?.local;
  if (!storage?.get) return {};
  try {
    const res = storage.get(keys);
    if (res && typeof res.then === "function") return await res;
    return await new Promise((resolve) => storage.get(keys, resolve));
  } catch {
    return {};
  }
}

async function storageSet(items) {
  const api = getExtApi();
  const storage = api?.storage?.local;
  if (!storage?.set) return;
  try {
    const res = storage.set(items);
    if (res && typeof res.then === "function") {
      await res;
      return;
    }
    await new Promise((resolve) => storage.set(items, resolve));
  } catch {
    // Ignore storage failures
  }
}

export async function sendNativeSafe(message, apiOverride) {
  const api = apiOverride ?? getExtApi();
  if (!api?.runtime?.sendNativeMessage) return null;
  try {
    const result = api.runtime.sendNativeMessage(NATIVE_APP_ID, message);
    if (result && typeof result.then === "function") {
      return await result;
    }
    return await new Promise((resolve) => {
      try {
        api.runtime.sendNativeMessage(NATIVE_APP_ID, message, (resp) => resolve(resp ?? null));
      } catch {
        resolve(null);
      }
    });
  } catch {
    return null;
  }
}

async function recordLocalFallback(platform, reason, nowMillis = Date.now()) {
  const data = await storageGet([STATS_KEY]);
  const prev = data?.[STATS_KEY] && typeof data[STATS_KEY] === "object" ? data[STATS_KEY] : {};
  const dailyMap = prev.dailyMap && typeof prev.dailyMap === "object" ? { ...prev.dailyMap } : {};
  const dateKey = todayIso(nowMillis);
  const day = dailyMap[dateKey] ? { ...dailyMap[dateKey] } : { youtube: 0, instagram: 0 };

  let totalYT = Number(prev.totalYouTubeCount) || 0;
  let totalIG = Number(prev.totalInstagramCount) || 0;
  if (platform === "YOUTUBE_SHORTS") {
    day.youtube = (Number(day.youtube) || 0) + 1;
    totalYT += 1;
  } else {
    day.instagram = (Number(day.instagram) || 0) + 1;
    totalIG += 1;
  }
  dailyMap[dateKey] = day;

  const recentEvents = [
    { timestampMillis: nowMillis, platform, reason: String(reason || "") },
    ...(Array.isArray(prev.recentEvents) ? prev.recentEvents : []),
  ].slice(0, 20);

  const nextStats = {
    totalYouTubeCount: totalYT,
    totalInstagramCount: totalIG,
    dailyMap,
    recentEvents,
  };
  await storageSet({ [STATS_KEY]: nextStats });

  const todayTotalCount = (Number(day.youtube) || 0) + (Number(day.instagram) || 0);
  return {
    ok: true,
    source: "local",
    todayTotalCount,
    stats: {
      todayYouTubeCount: Number(day.youtube) || 0,
      todayInstagramCount: Number(day.instagram) || 0,
      todayTotalCount,
      totalCount: totalYT + totalIG,
    },
  };
}

export async function handleRuntimeMessage(
  message,
  sender = {},
  {
    api = getExtApi(),
    guard = cooldownGuard,
    nowMillis = Date.now(),
  } = {},
) {
  const type = String(message?.type || "").toUpperCase();
  const tabId = sender?.tab?.id ?? "popup";

  if (type === "GET_STATE") {
    const nativeResp = await sendNativeSafe({ type: "GET_STATE" }, api);
    if (nativeResp?.ok) {
      if (nativeResp.settings) {
        await storageSet({ [SETTINGS_KEY]: nativeResp.settings });
      }
      return { ...nativeResp, source: "native" };
    }
    const stored = await storageGet([SETTINGS_KEY, STATS_KEY]);
    const settings = { ...DEFAULT_SETTINGS, ...(stored?.[SETTINGS_KEY] || {}) };
    const rawStats = stored?.[STATS_KEY] || {};
    const day = rawStats.dailyMap?.[todayIso(nowMillis)] || { youtube: 0, instagram: 0 };
    return {
      ok: true,
      source: "local",
      settings,
      stats: {
        todayYouTubeCount: Number(day.youtube) || 0,
        todayInstagramCount: Number(day.instagram) || 0,
        todayTotalCount: (Number(day.youtube) || 0) + (Number(day.instagram) || 0),
        totalCount: (Number(rawStats.totalYouTubeCount) || 0) + (Number(rawStats.totalInstagramCount) || 0),
      },
    };
  }

  if (type === "RECORD_BLOCK") {
    const platform = message?.platform;
    if (platform !== "YOUTUBE_SHORTS" && platform !== "INSTAGRAM_REELS") {
      return { ok: false, error: "INVALID_PLATFORM" };
    }
    if (!guard.canRecord(tabId, platform, nowMillis)) {
      return { ok: true, deduped: true, todayTotalCount: null };
    }
    const reason = String(message?.reason || "[Safari] 숏폼 차단");
    const nativeResp = await sendNativeSafe({ type: "RECORD_BLOCK", platform, reason }, api);
    if (nativeResp?.ok) {
      return { ...nativeResp, source: "native" };
    }
    return await recordLocalFallback(platform, reason, nowMillis);
  }

  if (type === "UPDATE_SETTINGS") {
    const currentData = await storageGet([SETTINGS_KEY]);
    const merged = {
      ...DEFAULT_SETTINGS,
      ...(currentData?.[SETTINGS_KEY] || {}),
      ...(message?.settings || {}),
    };
    await storageSet({ [SETTINGS_KEY]: merged });
    const nativeResp = await sendNativeSafe({ type: "UPDATE_SETTINGS", settings: merged }, api);
    if (nativeResp?.ok) {
      return { ...nativeResp, source: "native" };
    }
    return { ok: true, source: "local", settings: merged };
  }

  if (type === "RESET_STATS") {
    await storageSet({
      [STATS_KEY]: { totalYouTubeCount: 0, totalInstagramCount: 0, dailyMap: {}, recentEvents: [] },
    });
    const nativeResp = await sendNativeSafe({ type: "RESET_STATS" }, api);
    if (nativeResp?.ok) return { ...nativeResp, source: "native" };
    return { ok: true, source: "local", stats: { todayYouTubeCount: 0, todayInstagramCount: 0, todayTotalCount: 0, totalCount: 0 } };
  }

  return { ok: false, error: "UNKNOWN_ACTION" };
}

const runtimeApi = getExtApi()?.runtime;
if (runtimeApi?.onMessage?.addListener) {
  runtimeApi.onMessage.addListener((message, sender, sendResponse) => {
    handleRuntimeMessage(message, sender).then(sendResponse).catch(() => sendResponse({ ok: false }));
    return true;
  });
}
