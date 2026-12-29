import { TabBlockCooldown } from "./core/cooldown.js";
import {
  DEFAULT_SETTINGS,
  DEFAULT_STATS_STATE,
  buildDashboardStats,
  normalizeSettings,
  normalizeStatsState,
  recordBlockEvent,
  toLocalDateIso,
} from "./core/statsLogic.js";
import { matchBlockedUrl } from "./core/urlMatcher.js";

const STORAGE_KEYS = Object.freeze({
  SETTINGS: "reelsban_settings",
  STATS: "reelsban_stats",
});

export function createBackgroundController(chromeApi, nowFn = () => Date.now()) {
  const cooldown = new TabBlockCooldown({
    redirectCooldownMillis: 700,
    statDedupeWindowMillis: 2500,
  });

  async function readState() {
    const raw = await chromeApi.storage.local.get([
      STORAGE_KEYS.SETTINGS,
      STORAGE_KEYS.STATS,
    ]);
    return {
      settings: normalizeSettings(raw?.[STORAGE_KEYS.SETTINGS] ?? DEFAULT_SETTINGS),
      statsState: normalizeStatsState(raw?.[STORAGE_KEYS.STATS] ?? DEFAULT_STATS_STATE),
    };
  }

  async function updateBadge(todayTotalCount, isMasterEnabled) {
    if (!chromeApi.action?.setBadgeText) return;
    if (!isMasterEnabled) {
      await chromeApi.action.setBadgeText({ text: "OFF" });
      if (chromeApi.action.setBadgeBackgroundColor) {
        await chromeApi.action.setBadgeBackgroundColor({ color: "#64748B" });
      }
      return;
    }
    const text = todayTotalCount > 0 ? String(todayTotalCount > 99 ? "99+" : todayTotalCount) : "";
    await chromeApi.action.setBadgeText({ text });
    if (chromeApi.action.setBadgeBackgroundColor) {
      await chromeApi.action.setBadgeBackgroundColor({ color: "#10B981" });
    }
  }

  async function handlePotentialNavigation(tabId, url) {
    if (typeof tabId !== "number" || tabId < 0 || !url) {
      return { blocked: false, recorded: false };
    }

    const { settings, statsState } = await readState();
    const match = matchBlockedUrl(url, settings);
    if (!match) {
      return { blocked: false, recorded: false };
    }

    const now = nowFn();
    const decision = cooldown.evaluate(tabId, match.platform, now);

    let recorded = false;
    let todayTotalCount = buildDashboardStats(
      statsState,
      settings,
      toLocalDateIso(now),
    ).todayTotalCount;

    if (decision.shouldRecordStat) {
      const updated = recordBlockEvent(statsState, match.platform, match.reason, now);
      await chromeApi.storage.local.set({ [STORAGE_KEYS.STATS]: updated.statsState });
      todayTotalCount = updated.todayTotalCount;
      recorded = true;
      await updateBadge(todayTotalCount, settings.isMasterEnabled);
    }

    if (decision.shouldRedirect && chromeApi.tabs?.update) {
      await chromeApi.tabs.update(tabId, { url: match.redirectUrl });
    }

    return {
      blocked: true,
      redirected: decision.shouldRedirect,
      recorded,
      platform: match.platform,
      redirectUrl: match.redirectUrl,
      todayTotalCount,
    };
  }

  async function handleMessage(message, sender) {
    const type = message?.type;
    if (type === "GET_STATE") {
      const { settings, statsState } = await readState();
      const stats = buildDashboardStats(statsState, settings);
      await updateBadge(stats.todayTotalCount, settings.isMasterEnabled);
      return { ok: true, settings, stats };
    }

    if (type === "UPDATE_SETTINGS") {
      const { settings, statsState } = await readState();
      const nextSettings = normalizeSettings({
        ...settings,
        ...(message.patch || {}),
      });
      await chromeApi.storage.local.set({ [STORAGE_KEYS.SETTINGS]: nextSettings });
      const stats = buildDashboardStats(statsState, nextSettings);
      await updateBadge(stats.todayTotalCount, nextSettings.isMasterEnabled);
      return { ok: true, settings: nextSettings, stats };
    }

    if (type === "RECORD_BLOCK") {
      const { settings, statsState } = await readState();
      const tabId = sender?.tab?.id ?? message?.tabId ?? -1;
      const platform = message?.platform;
      if (platform !== "YOUTUBE_SHORTS" && platform !== "INSTAGRAM_REELS") {
        return { ok: false, error: "INVALID_PLATFORM" };
      }

      const now = nowFn();
      const shouldRecord = tabId < 0 ? true : cooldown.canRecordStat(tabId, platform, now);
      if (!shouldRecord) {
        const stats = buildDashboardStats(statsState, settings);
        return {
          ok: true,
          recorded: false,
          todayTotalCount: stats.todayTotalCount,
          stats,
        };
      }

      const reason = String(
        message?.reason ||
          (platform === "YOUTUBE_SHORTS" ? "YouTube 쇼츠 페이지 감지" : "Instagram 릴스 페이지 감지"),
      );
      const updated = recordBlockEvent(statsState, platform, reason, now);
      await chromeApi.storage.local.set({ [STORAGE_KEYS.STATS]: updated.statsState });
      const stats = buildDashboardStats(updated.statsState, settings);
      await updateBadge(updated.todayTotalCount, settings.isMasterEnabled);
      return {
        ok: true,
        recorded: true,
        todayTotalCount: updated.todayTotalCount,
        stats,
      };
    }

    if (type === "RESET_STATS") {
      const { settings } = await readState();
      const emptyStats = normalizeStatsState(DEFAULT_STATS_STATE);
      await chromeApi.storage.local.set({ [STORAGE_KEYS.STATS]: emptyStats });
      cooldown.reset();
      await updateBadge(0, settings.isMasterEnabled);
      const stats = buildDashboardStats(emptyStats, settings);
      return { ok: true, settings, stats };
    }

    if (type === "CLEAR_RECENT") {
      const { settings, statsState } = await readState();
      const updatedStatsState = {
        ...statsState,
        recentEvents: [],
      };
      await chromeApi.storage.local.set({ [STORAGE_KEYS.STATS]: updatedStatsState });
      const stats = buildDashboardStats(updatedStatsState, settings);
      return { ok: true, settings, stats };
    }

    return { ok: false, error: "UNKNOWN_MESSAGE" };
  }

  async function initStorageDefaults() {
    const { settings, statsState } = await readState();
    await chromeApi.storage.local.set({
      [STORAGE_KEYS.SETTINGS]: settings,
      [STORAGE_KEYS.STATS]: statsState,
    });
    const stats = buildDashboardStats(statsState, settings);
    await updateBadge(stats.todayTotalCount, settings.isMasterEnabled);
  }

  function registerListeners() {
    chromeApi.runtime?.onInstalled?.addListener(() => {
      void initStorageDefaults();
    });

    chromeApi.runtime?.onStartup?.addListener(() => {
      void initStorageDefaults();
    });

    chromeApi.webNavigation?.onBeforeNavigate?.addListener((details) => {
      if (details.frameId !== 0) return;
      void handlePotentialNavigation(details.tabId, details.url);
    });

    chromeApi.webNavigation?.onHistoryStateUpdated?.addListener((details) => {
      if (details.frameId !== 0) return;
      void handlePotentialNavigation(details.tabId, details.url);
    });

    chromeApi.tabs?.onUpdated?.addListener((tabId, changeInfo) => {
      if (changeInfo?.url) {
        void handlePotentialNavigation(tabId, changeInfo.url);
      }
    });

    chromeApi.tabs?.onRemoved?.addListener((tabId) => {
      cooldown.resetTab(tabId);
    });

    chromeApi.runtime?.onMessage?.addListener((message, sender, sendResponse) => {
      handleMessage(message, sender)
        .then((response) => sendResponse(response))
        .catch((error) => sendResponse({ ok: false, error: String(error?.message || error) }));
      return true;
    });
  }

  return {
    STORAGE_KEYS,
    cooldown,
    readState,
    handlePotentialNavigation,
    handleMessage,
    initStorageDefaults,
    registerListeners,
  };
}

if (typeof chrome !== "undefined" && chrome?.runtime?.id) {
  const controller = createBackgroundController(chrome);
  controller.registerListeners();
  void controller.initStorageDefaults();
}
