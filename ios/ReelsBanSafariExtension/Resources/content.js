/**
 * Safari Web Extension content script (iOS & macOS, mobile & desktop).
 * Uses `browser` when available with `chrome` fallback.
 */
(() => {
  "use strict";

  const extApi = globalThis.browser ?? globalThis.chrome;
  const SETTINGS_KEY = "reelsban_settings";
  const TOAST_SESSION_KEY = "__reelsban_pending_toast__";

  const DEFAULT_SETTINGS = {
    isMasterEnabled: true,
    blockYouTubeShorts: true,
    blockInstagramReels: true,
    hideFeedUi: true,
    showToastFeedback: true,
    minutesSavedPerBlock: 10,
  };

  const YOUTUBE_HOSTS = new Set(["youtube.com", "www.youtube.com", "m.youtube.com"]);
  const INSTAGRAM_HOSTS = new Set(["instagram.com", "www.instagram.com", "m.instagram.com"]);
  const SHORTS_LABEL_REGEX = /^(shorts|쇼츠|ショート|短视频)$/i;
  const REELS_LABEL_REGEX = /^(reels|릴스|リール|reels tab|릴스 탭)$/i;

  let currentSettings = { ...DEFAULT_SETTINGS };
  let lastCheckedUrl = "";
  let tagScheduled = false;

  function safeParseUrl(rawUrl) {
    if (typeof rawUrl !== "string") return null;
    try {
      const parsed = new URL(rawUrl.trim());
      if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return null;
      return parsed;
    } catch {
      return null;
    }
  }

  function isInstagramSafeContext(rawUrl) {
    const parsed = safeParseUrl(rawUrl);
    if (!parsed) return false;
    const host = parsed.hostname.toLowerCase();
    const path = parsed.pathname.toLowerCase();
    return (
      INSTAGRAM_HOSTS.has(host) &&
      (path === "/direct" ||
        path.startsWith("/direct/") ||
        path === "/stories" ||
        path.startsWith("/stories/"))
    );
  }

  function parseTargetUrl(rawUrl) {
    const parsed = safeParseUrl(rawUrl);
    if (!parsed) return null;
    const host = parsed.hostname.toLowerCase();
    const path = parsed.pathname.toLowerCase();

    if (YOUTUBE_HOSTS.has(host) && (path === "/shorts" || path.startsWith("/shorts/"))) {
      return {
        platform: "YOUTUBE_SHORTS",
        featureName: "쇼츠",
        redirectUrl: `${parsed.protocol}//${host}/`,
        reason: "[Safari] YouTube 쇼츠 페이지 감지",
      };
    }

    if (
      INSTAGRAM_HOSTS.has(host) &&
      (path === "/reels" ||
        path.startsWith("/reels/") ||
        path === "/reel" ||
        path.startsWith("/reel/"))
    ) {
      return {
        platform: "INSTAGRAM_REELS",
        featureName: "릴스",
        redirectUrl: `${parsed.protocol}//${host}/`,
        reason: "[Safari] Instagram 릴스 페이지 감지",
      };
    }

    return null;
  }

  function applyRootAttributes() {
    const root = document.documentElement;
    if (!root) return;
    const host = (window.location.hostname || "").toLowerCase();
    const hideYt =
      YOUTUBE_HOSTS.has(host) &&
      currentSettings.isMasterEnabled &&
      currentSettings.blockYouTubeShorts &&
      currentSettings.hideFeedUi;
    const hideIg =
      INSTAGRAM_HOSTS.has(host) &&
      currentSettings.isMasterEnabled &&
      currentSettings.blockInstagramReels &&
      currentSettings.hideFeedUi;
    const isSafeIg = INSTAGRAM_HOSTS.has(host) && isInstagramSafeContext(window.location.href);

    if (hideYt) root.setAttribute("data-reelsban-yt", "on");
    else root.removeAttribute("data-reelsban-yt");

    if (hideIg) root.setAttribute("data-reelsban-ig", "on");
    else root.removeAttribute("data-reelsban-ig");

    if (isSafeIg) root.setAttribute("data-reelsban-ig-safe", "on");
    else root.removeAttribute("data-reelsban-ig-safe");

    if (!hideYt && !hideIg) {
      document.querySelectorAll?.('[data-reelsban-hidden="true"]')?.forEach((el) => {
        el.removeAttribute("data-reelsban-hidden");
      });
    }
  }

  function tagDynamicShortElements() {
    tagScheduled = false;
    if (!currentSettings.isMasterEnabled || !currentSettings.hideFeedUi) return;

    const host = (window.location.hostname || "").toLowerCase();

    if (YOUTUBE_HOSTS.has(host) && currentSettings.blockYouTubeShorts) {
      document
        .querySelectorAll?.(
          "ytm-pivot-bar-item-renderer, ytm-reel-shelf-renderer, ytd-reel-shelf-renderer, ytd-rich-shelf-renderer",
        )
        ?.forEach((el) => {
          if (el.getAttribute("data-reelsban-hidden") === "true") return;
          const tag = (el.tagName || "").toLowerCase();
          if (tag === "ytm-pivot-bar-item-renderer") {
            const label = ((el.getAttribute?.("aria-label") || el.textContent || "").trim());
            if (SHORTS_LABEL_REGEX.test(label) || el.querySelector?.('a[href*="/shorts"]')) {
              el.setAttribute("data-reelsban-hidden", "true");
            }
            return;
          }
          if (tag === "ytm-reel-shelf-renderer" || tag === "ytd-reel-shelf-renderer") {
            el.setAttribute("data-reelsban-hidden", "true");
            return;
          }
          const heading = el.querySelector?.("#title")?.textContent?.trim() || "";
          if (
            el.hasAttribute?.("is-shorts") ||
            el.querySelector?.('a[href*="/shorts/"]') ||
            SHORTS_LABEL_REGEX.test(heading)
          ) {
            el.setAttribute("data-reelsban-hidden", "true");
          }
        });
    }

    if (
      INSTAGRAM_HOSTS.has(host) &&
      currentSettings.blockInstagramReels &&
      !isInstagramSafeContext(window.location.href)
    ) {
      document
        .querySelectorAll?.('a[href="/reels/"], a[href="/reels"], a[href^="/reels/"], a[aria-label], button[aria-label]')
        ?.forEach((el) => {
          if (el.getAttribute("data-reelsban-hidden") === "true") return;
          if (el.closest?.('[role="dialog"]')) return;
          const href = (el.getAttribute?.("href") || "").toLowerCase();
          const aria = (el.getAttribute?.("aria-label") || "").trim();
          const isMatch =
            href === "/reels" ||
            href === "/reels/" ||
            href.startsWith("/reels/") ||
            REELS_LABEL_REGEX.test(aria);
          if (!isMatch) return;
          const container = el.closest?.("div");
          if (container && container.querySelectorAll?.("a").length === 1 && !container.closest?.('[role="dialog"]')) {
            container.setAttribute("data-reelsban-hidden", "true");
          } else {
            el.setAttribute("data-reelsban-hidden", "true");
          }
        });
    }
  }

  function scheduleTagScan() {
    if (tagScheduled) return;
    tagScheduled = true;
    const raf =
      typeof window.requestAnimationFrame === "function"
        ? window.requestAnimationFrame.bind(window)
        : (cb) => window.setTimeout(cb, 16);
    raf(tagDynamicShortElements);
  }

  function showToast(text) {
    if (!currentSettings.showToastFeedback || !document.body) return;
    document.querySelector?.(".reelsban-toast")?.remove?.();
    const toast = document.createElement("div");
    toast.className = "reelsban-toast";
    const dot = document.createElement("span");
    dot.className = "reelsban-toast-dot";
    const label = document.createElement("span");
    label.textContent = text;
    toast.appendChild(dot);
    toast.appendChild(label);
    document.body.appendChild(toast);

    const raf =
      typeof window.requestAnimationFrame === "function"
        ? window.requestAnimationFrame.bind(window)
        : (cb) => window.setTimeout(cb, 16);
    raf(() => toast.classList.add("is-visible"));
    window.setTimeout(() => {
      toast.classList.remove("is-visible");
      window.setTimeout(() => toast.remove?.(), 240);
    }, 2600);
  }

  function flushPendingToast() {
    try {
      const raw = window.sessionStorage?.getItem(TOAST_SESSION_KEY);
      if (!raw) return;
      window.sessionStorage.removeItem(TOAST_SESSION_KEY);
      const payload = JSON.parse(raw);
      if (Date.now() - (payload.ts || 0) > 10000) return;
      const msg = payload.todayTotalCount
        ? `${payload.featureName} 차단됨 · 오늘 ${payload.todayTotalCount}번째 방어`
        : `${payload.featureName} 차단됨`;
      if (document.body) showToast(msg);
      else window.addEventListener("DOMContentLoaded", () => showToast(msg), { once: true });
    } catch {
      // Ignore restricted sessionStorage
    }
  }

  function saveToastPayload(featureName, todayTotalCount) {
    if (!currentSettings.showToastFeedback) return;
    try {
      window.sessionStorage?.setItem(
        TOAST_SESSION_KEY,
        JSON.stringify({
          featureName,
          todayTotalCount: todayTotalCount || null,
          ts: Date.now(),
        }),
      );
    } catch {
      // Ignore restricted sessionStorage
    }
  }

  function notifyBackgroundAndRedirect(match, href) {
    saveToastPayload(match.featureName, null);
    let redirected = false;
    const redirectNow = () => {
      if (redirected) return;
      redirected = true;
      window.location.replace(match.redirectUrl);
    };

    try {
      const msg = {
        type: "RECORD_BLOCK",
        platform: match.platform,
        url: href,
        reason: match.reason,
      };
      if (extApi?.runtime?.sendMessage) {
        const maybePromise = extApi.runtime.sendMessage(msg, (response) => {
          if (response?.todayTotalCount) {
            saveToastPayload(match.featureName, response.todayTotalCount);
          }
          redirectNow();
        });
        if (maybePromise && typeof maybePromise.then === "function") {
          maybePromise
            .then((response) => {
              if (response?.todayTotalCount) {
                saveToastPayload(match.featureName, response.todayTotalCount);
              }
              redirectNow();
            })
            .catch(redirectNow);
        }
        window.setTimeout(redirectNow, 80);
      } else {
        redirectNow();
      }
    } catch {
      redirectNow();
    }
  }

  function checkCurrentUrl(force = false) {
    const href = window.location.href;
    if (!force && href === lastCheckedUrl) return false;
    lastCheckedUrl = href;

    applyRootAttributes();
    if (!currentSettings.isMasterEnabled) return false;

    const match = parseTargetUrl(href);
    if (!match) {
      flushPendingToast();
      scheduleTagScan();
      return false;
    }
    if (match.platform === "YOUTUBE_SHORTS" && !currentSettings.blockYouTubeShorts) return false;
    if (match.platform === "INSTAGRAM_REELS" && !currentSettings.blockInstagramReels) return false;

    notifyBackgroundAndRedirect(match, href);
    return true;
  }

  function hookHistoryNavigation() {
    const hist = window.history;
    if (!hist) return;
    for (const method of ["pushState", "replaceState"]) {
      const original = hist[method];
      if (typeof original !== "function") continue;
      hist[method] = function safariHistoryWrapper(...args) {
        const result = original.apply(this, args);
        checkCurrentUrl(true);
        return result;
      };
    }
  }

  function loadSettings() {
    try {
      const storage = extApi?.storage?.local;
      if (!storage?.get) return;
      const onLoaded = (result) => {
        if (result?.[SETTINGS_KEY] && typeof result[SETTINGS_KEY] === "object") {
          currentSettings = { ...DEFAULT_SETTINGS, ...result[SETTINGS_KEY] };
        }
        lastCheckedUrl = "";
        applyRootAttributes();
        checkCurrentUrl(true);
        scheduleTagScan();
      };
      const maybePromise = storage.get([SETTINGS_KEY], onLoaded);
      if (maybePromise && typeof maybePromise.then === "function") {
        maybePromise.then(onLoaded).catch(() => {});
      }

      extApi?.storage?.onChanged?.addListener?.((changes, areaName) => {
        if (areaName !== "local" || !changes[SETTINGS_KEY]) return;
        currentSettings = { ...DEFAULT_SETTINGS, ...(changes[SETTINGS_KEY].newValue || {}) };
        lastCheckedUrl = "";
        applyRootAttributes();
        checkCurrentUrl(true);
        scheduleTagScan();
      });
    } catch {
      // Ignore missing extension APIs in isolated tests
    }
  }

  function start() {
    applyRootAttributes();
    checkCurrentUrl(true);
    hookHistoryNavigation();
    loadSettings();

    const onUrlChange = () => checkCurrentUrl(true);
    window.addEventListener("popstate", onUrlChange);
    window.addEventListener("hashchange", onUrlChange);
    window.addEventListener("yt-navigate-start", onUrlChange);
    window.addEventListener("yt-navigate-finish", () => {
      checkCurrentUrl(true);
      scheduleTagScan();
    });

    if (document.documentElement && typeof MutationObserver !== "undefined") {
      const observer = new MutationObserver(() => {
        if (window.location.href !== lastCheckedUrl) checkCurrentUrl(true);
        else scheduleTagScan();
      });
      observer.observe(document.documentElement, { childList: true, subtree: true });
    }
  }

  start();
})();
